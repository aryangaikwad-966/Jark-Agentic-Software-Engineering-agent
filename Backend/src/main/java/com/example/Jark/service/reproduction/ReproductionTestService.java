package com.example.Jark.service.reproduction;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.FileSystemUtils;

import com.example.Jark.dto.investigation.AgentTraceResponse;
import com.example.Jark.entity.AgentTrace;
import com.example.Jark.entity.Finding;
import com.example.Jark.entity.Hypothesis;
import com.example.Jark.entity.Investigation;
import com.example.Jark.entity.Remediation;
import com.example.Jark.entity.ReproductionTest;
import com.example.Jark.evidence.model.EvidenceItem;
import com.example.Jark.evidence.service.EvidenceEngine;
import com.example.Jark.repository.AgentTraceRepository;
import com.example.Jark.repository.HypothesisRepository;
import com.example.Jark.repository.ReproductionTestRepository;
import com.example.Jark.service.ExecutionSandboxService;
import com.example.Jark.service.InvestigationEventService;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Generates, executes and classifies reproduction tests for investigated defects.
 *
 * <p>Flow: the LLM proposes a JUnit 5 test from the reported problem, repository
 * source, confirmed evidence and hypotheses → the source is strictly validated →
 * it is written into a <em>scratch copy</em> of the workspace (the original
 * repository is never touched) → Maven runs it inside the Docker sandbox → the
 * output is classified into DEFECT_REPRODUCED / DEFECT_NOT_REPRODUCED /
 * TEST_INVALID / TEST_EXECUTION_BLOCKED / INSUFFICIENT_EVIDENCE.
 *
 * <p>A failing test is never treated as proof of the defect: only assertion
 * failures attributable to the generated test count as reproduction. After an
 * approved remediation, the same stored test source is re-executed (AFTER_FIX).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReproductionTestService {

    private static final String GENERATION_SYSTEM = """
            You are a senior Java test engineer. Write ONE focused JUnit 5 reproduction
            test that demonstrates whether the reported defect actually exists.

            Rules:
            - Use JUnit 5 (org.junit.jupiter.api.Test) and AssertJ or JUnit assertions.
            - Prefer @SpringBootTest only when the defect genuinely requires the Spring
              context; otherwise use plain unit tests with Mockito.
            - The test must encode the EXPECTED (correct) behavior. If the defect exists,
              the test must FAIL with an assertion error.
            - Do not test unrelated behavior. Do not mock the class under test.
            - Output ONLY a JSON object, no markdown fences, with fields:
              {"testFilePath": "src/test/java/.../XxxReproTest.java",
               "testPackage": "com.example...",
               "testClassName": "XxxReproTest",
               "expectedBehavior": "one sentence describing correct behavior",
               "testSource": "full Java source code"}
            """;

    private static final Set<String> SKIPPED_DIRS = Set.of(
            ".git", "target", "node_modules", "build", ".idea", ".gradle", "out");

    private final ChatClient chatClient;
    private final ReproductionTestRepository reproductionTestRepository;
    private final HypothesisRepository hypothesisRepository;
    private final ExecutionSandboxService sandboxService;
    private final EvidenceEngine evidenceEngine;
    private final AgentTraceRepository agentTraceRepository;
    private final InvestigationEventService investigationEventService;
    private final ObjectMapper objectMapper;

    /**
     * Generates and executes a reproduction test for a confirmed finding.
     * Always returns a persisted {@link ReproductionTest} describing the outcome.
     */
    @Transactional
    public ReproductionTest generateAndExecute(Investigation investigation, Finding finding,
                                               String userRequest) {
        ReproductionTest record = baseRecord(investigation, finding, ReproductionTest.PHASE_BEFORE_FIX);

        CodeRepositoryLite repo = repoLite(investigation);
        if (repo.localPath() == null || repo.localPath().isBlank()) {
            return finish(record, ReproductionTest.OUTCOME_INSUFFICIENT,
                    "Repository has no local workspace — cannot execute tests.", null, null);
        }
        Path workspace = Paths.get(repo.localPath()).toAbsolutePath().normalize();
        if (!Files.isDirectory(workspace)) {
            return finish(record, ReproductionTest.OUTCOME_INSUFFICIENT,
                    "Repository workspace does not exist: " + workspace, null, null);
        }
        if (!sandboxService.isDockerAvailable()) {
            return finish(record, ReproductionTest.OUTCOME_BLOCKED,
                    "Docker is not available — reproduction tests require the sandbox.", null, null);
        }

        // 1. Generate the test via the LLM.
        GeneratedTestSpec spec;
        try {
            spec = generateTestSource(investigation, finding, userRequest, workspace);
        } catch (Exception e) {
            log.warn("Reproduction test generation failed for investigation {}: {}",
                    investigation.getId(), e.getMessage());
            return finish(record, ReproductionTest.OUTCOME_INSUFFICIENT,
                    "Test generation failed: " + e.getMessage(), null, null);
        }
        if (spec == null) {
            return finish(record, ReproductionTest.OUTCOME_INSUFFICIENT,
                    "Model did not produce a usable test specification.", null, null);
        }

        String validationError = GeneratedTestValidator.validate(spec);
        record.setTestFilePath(spec.testFilePath());
        record.setTestPackage(spec.testPackage());
        record.setTestClassName(spec.testClassName());
        record.setExpectedBehavior(spec.expectedBehavior());
        record.setTestSource(spec.testSource());
        if (validationError != null) {
            return finish(record, ReproductionTest.OUTCOME_INVALID,
                    "Generated test rejected by validation: " + validationError, null, null);
        }

        // 2. Execute in a scratch copy — the original workspace stays untouched.
        return executeInSandbox(record, workspace, spec, finding);
    }

    /**
     * Re-executes every BEFORE_FIX reproduction test against the post-remediation
     * workspace. Returns the new AFTER_FIX records.
     */
    @Transactional
    public List<ReproductionTest> rerunAfterRemediation(Remediation remediation) {
        Investigation investigation = remediation.getPlan() != null
                ? remediation.getPlan().getInvestigation() : null;
        if (investigation == null || remediation.getWorkspacePath() == null) {
            return List.of();
        }
        Path workspace = Paths.get(remediation.getWorkspacePath()).toAbsolutePath().normalize();
        if (!Files.isDirectory(workspace) || !sandboxService.isDockerAvailable()) {
            return List.of();
        }

        return reproductionTestRepository
                .findByInvestigationIdAndPhaseOrderByCreatedAtAsc(
                        investigation.getId(), ReproductionTest.PHASE_BEFORE_FIX).stream()
                .filter(t -> t.getTestSource() != null && t.getTestFilePath() != null)
                .map(original -> {
                    ReproductionTest rerun = baseRecord(
                            investigation, original.getFinding(), ReproductionTest.PHASE_AFTER_FIX);
                    rerun.setTestFilePath(original.getTestFilePath());
                    rerun.setTestPackage(original.getTestPackage());
                    rerun.setTestClassName(original.getTestClassName());
                    rerun.setExpectedBehavior(original.getExpectedBehavior());
                    rerun.setTestSource(original.getTestSource());
                    rerun.setHypothesis(original.getHypothesis());
                    return executeInSandbox(rerun, workspace,
                            new GeneratedTestSpec(original.getTestFilePath(), original.getTestPackage(),
                                    original.getTestClassName(), original.getExpectedBehavior(),
                                    original.getTestSource()),
                            original.getFinding());
                })
                .toList();
    }

    // ------------------------------------------------------------------
    // Generation
    // ------------------------------------------------------------------

    private GeneratedTestSpec generateTestSource(Investigation investigation, Finding finding,
                                                 String userRequest, Path workspace) throws Exception {
        StringBuilder prompt = new StringBuilder();
        prompt.append("REPORTED PROBLEM: ").append(userRequest).append("\n\n");
        prompt.append("FINDING: ").append(finding.getDescription()).append("\n");
        prompt.append("- file: ").append(finding.getFilePath())
                .append(" class: ").append(finding.getClassName())
                .append(" method: ").append(finding.getMethodName())
                .append(" type: ").append(finding.getIssueType()).append("\n");
        if (finding.getSuggestedRemediation() != null) {
            prompt.append("- suggested remediation: ").append(finding.getSuggestedRemediation()).append("\n");
        }

        // Relevant source file content (bounded).
        String source = readSourceFile(workspace, finding.getFilePath());
        if (source != null) {
            prompt.append("\nSOURCE FILE ").append(finding.getFilePath()).append(":\n")
                    .append(source, 0, Math.min(source.length(), 12000)).append("\n");
        }

        // Confirmed hypotheses for this investigation.
        List<Hypothesis> hypotheses = hypothesisRepository
                .findByInvestigationIdOrderByCreatedAtAsc(investigation.getId());
        if (!hypotheses.isEmpty()) {
            prompt.append("\nHYPOTHESES (status in parentheses):\n");
            hypotheses.stream().limit(5).forEach(h -> prompt.append("- [")
                    .append(h.getStatus()).append("] ")
                    .append(String.valueOf(h.getDiagnosis()).substring(0,
                            Math.min(600, String.valueOf(h.getDiagnosis()).length())))
                    .append("\n"));
        }

        String response = chatClient.prompt()
                .messages(new SystemMessage(GENERATION_SYSTEM), new UserMessage(prompt.toString()))
                .call()
                .content();

        if (response == null || response.isBlank()) {
            return null;
        }
        return objectMapper.readValue(stripCodeFences(response), GeneratedTestSpec.class);
    }

    private String readSourceFile(Path workspace, String filePath) {
        if (filePath == null || filePath.isBlank() || filePath.contains("..")) {
            return null;
        }
        try {
            Path resolved = workspace.resolve(filePath).normalize();
            if (!resolved.startsWith(workspace) || !Files.isRegularFile(resolved)) {
                return null;
            }
            String content = Files.readString(resolved);
            return content.length() > 20000 ? content.substring(0, 20000) : content;
        } catch (IOException e) {
            return null;
        }
    }

    private String stripCodeFences(String response) {
        String trimmed = response.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            int lastFence = trimmed.lastIndexOf("```");
            if (firstNewline > 0 && lastFence > firstNewline) {
                trimmed = trimmed.substring(firstNewline + 1, lastFence).trim();
            }
        }
        int start = trimmed.indexOf('{');
        int end = trimmed.lastIndexOf('}');
        if (start >= 0 && end > start) {
            trimmed = trimmed.substring(start, end + 1);
        }
        return trimmed;
    }

    // ------------------------------------------------------------------
    // Execution
    // ------------------------------------------------------------------

    private ReproductionTest executeInSandbox(ReproductionTest record, Path workspace,
                                              GeneratedTestSpec spec, Finding finding) {
        Path scratch = null;
        String containerId = null;
        try {
            scratch = copyWorkspace(workspace);
            writeTestFile(scratch, spec);

            String testClass = simpleClassName(spec.testClassName(), spec.testFilePath());
            record.setTestClassName(testClass);

            containerId = sandboxService.spinUpContainer(scratch.toString(),
                    "jark-repro-" + (record.getId() == null ? "new" : record.getId()));

            ExecutionSandboxService.CommandResult result = sandboxService.executeCommandWithResult(
                    containerId, "sh", "-c",
                    "mvn -B -Dtest=" + testClass + " test");

            ReproductionOutcomeClassifier.Classification classification =
                    ReproductionOutcomeClassifier.classify(result.exitCode(), result.output(), testClass);

            record.setExitCode(result.exitCode());
            record.setCommandOutput(truncate(result.output(), 60000));
            record.setExecutedAt(LocalDateTime.now());
            record.setOutcome(classification.outcome());
            record.setFailureAnalysis(classification.analysis());
            ReproductionTest saved = reproductionTestRepository.save(record);
            persistTrace(saved, "REPRODUCTION_TEST",
                    "Reproduction test " + classification.outcome(),
                    Map.of("testClass", testClass, "phase", saved.getPhase()),
                    Map.of("outcome", classification.outcome(), "exitCode", result.exitCode()));
            attachEvidence(saved, finding, classification);
            return saved;
        } catch (Exception e) {
            log.error("Reproduction test execution failed: {}", e.getMessage(), e);
            record.setOutcome(ReproductionTest.OUTCOME_BLOCKED);
            record.setFailureAnalysis("Execution infrastructure error: " + e.getMessage());
            record.setExecutedAt(LocalDateTime.now());
            persistTrace(record, "FAILURE", "Reproduction test execution error",
                    null, Map.of("error", String.valueOf(e.getMessage())));
            return reproductionTestRepository.save(record);
        } finally {
            if (containerId != null) {
                try {
                    sandboxService.destroyContainer(containerId);
                } catch (Exception e) {
                    log.warn("Failed to destroy repro container {}: {}", containerId, e.getMessage());
                }
            }
            if (scratch != null) {
                FileSystemUtils.deleteRecursively(scratch.toFile());
            }
        }
    }

    private void writeTestFile(Path scratch, GeneratedTestSpec spec) throws IOException {
        String normalized = spec.testFilePath().replace('\\', '/');
        Path target = scratch.resolve(normalized).normalize();
        if (!target.startsWith(scratch) || !normalized.startsWith("src/test/java/")) {
            throw new IllegalStateException("Refusing to write test outside src/test/java: "
                    + spec.testFilePath());
        }
        Files.createDirectories(target.getParent());
        Files.writeString(target, spec.testSource());
    }

    private Path copyWorkspace(Path workspace) throws IOException {
        Path scratch = Files.createTempDirectory("jark-repro-");
        try (Stream<Path> paths = Files.walk(workspace)) {
            for (Path source : paths.toList()) {
                Path relative = workspace.relativize(source);
                if (relative.getNameCount() == 0) {
                    continue;
                }
                String first = relative.getName(0).toString();
                if (SKIPPED_DIRS.contains(first)) {
                    continue;
                }
                Path target = scratch.resolve(relative);
                if (Files.isDirectory(source)) {
                    Files.createDirectories(target);
                } else {
                    Files.createDirectories(target.getParent());
                    Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
        return scratch;
    }

    private String simpleClassName(String className, String filePath) {
        if (className != null && !className.isBlank()) {
            return className.substring(className.lastIndexOf('.') + 1);
        }
        String file = filePath == null ? "ReproTest" : filePath;
        String name = file.substring(file.lastIndexOf('/') + 1);
        return name.endsWith(".java") ? name.substring(0, name.length() - 5) : name;
    }

    // ------------------------------------------------------------------
    // Persistence helpers
    // ------------------------------------------------------------------

    private ReproductionTest baseRecord(Investigation investigation, Finding finding, String phase) {
        ReproductionTest record = new ReproductionTest();
        record.setInvestigation(investigation);
        record.setFinding(finding);
        record.setPhase(phase);
        return record;
    }

    private ReproductionTest finish(ReproductionTest record, String outcome,
                                    String analysis, Integer exitCode, String output) {
        record.setOutcome(outcome);
        record.setFailureAnalysis(analysis);
        record.setExitCode(exitCode);
        record.setCommandOutput(output);
        record.setExecutedAt(LocalDateTime.now());
        return reproductionTestRepository.save(record);
    }

    private void attachEvidence(ReproductionTest record, Finding finding,
                                ReproductionOutcomeClassifier.Classification classification) {
        if (finding == null) {
            return;
        }
        try {
            evidenceEngine.attachEvidence(finding, new EvidenceItem(
                    "REPRODUCTION_TEST",
                    "ReproductionTestService." + record.getPhase(),
                    "Reproduction test " + (record.getTestClassName() == null
                            ? "" : record.getTestClassName())
                            + " outcome: " + record.getOutcome()
                            + " — " + classification.analysis(),
                    Map.of("reproductionTestId", record.getId() == null ? 0 : record.getId(),
                            "outcome", record.getOutcome(),
                            "phase", record.getPhase()),
                    1.0));
        } catch (Exception e) {
            log.warn("Failed to attach reproduction evidence to finding {}: {}",
                    finding.getId(), e.getMessage());
        }
    }

    private void persistTrace(ReproductionTest record, String stepType, String description,
                              Map<String, Object> input, Map<String, Object> output) {
        try {
            AgentTrace trace = new AgentTrace();
            trace.setInvestigation(record.getInvestigation());
            trace.setStepType(stepType);
            trace.setStepDescription(description);
            trace.setInputData(input != null ? objectMapper.writeValueAsString(input) : null);
            trace.setOutputData(output != null ? objectMapper.writeValueAsString(output) : null);
            AgentTrace persisted = agentTraceRepository.save(trace);
            investigationEventService.publishTrace(
                    record.getInvestigation().getRepository().getId(),
                    AgentTraceResponse.from(persisted));
        } catch (Exception e) {
            log.warn("Failed to persist reproduction trace: {}", e.getMessage());
        }
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max) + "\n...[truncated]";
    }

    private record CodeRepositoryLite(String localPath) {
    }

    private CodeRepositoryLite repoLite(Investigation investigation) {
        var repo = investigation.getRepository();
        return new CodeRepositoryLite(repo != null ? repo.getLocalPath() : null);
    }
}
