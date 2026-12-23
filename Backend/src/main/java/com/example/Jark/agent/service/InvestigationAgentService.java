package com.example.Jark.agent.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.Jark.agent.dto.InvestigationDecision;
import com.example.Jark.agent.dto.RequestClassification;
import com.example.Jark.agent.llm.MultiModelInvestigationService;
import com.example.Jark.entity.AgentTrace;
import com.example.Jark.entity.CodeRepository;
import com.example.Jark.entity.Finding;
import com.example.Jark.entity.Hypothesis;
import com.example.Jark.entity.Investigation;
import com.example.Jark.repository.AgentTraceRepository;
import com.example.Jark.repository.CodeRepositoryRepository;
import com.example.Jark.repository.InvestigationRepository;
import com.example.Jark.validator.FindingValidator;
import com.example.Jark.evidence.model.EvidenceItem;
import com.example.Jark.evidence.model.LineRange;
import com.example.Jark.evidence.model.StructuredFinding;
import com.example.Jark.evidence.service.EvidenceEngine;
import com.example.Jark.dto.investigation.AgentTraceResponse;
import com.example.Jark.service.InvestigationEventService;
import com.example.Jark.service.reproduction.ReproductionTestService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Core investigation agent that implements the Request → Hypothesis → Tool → Observation → Evidence → Decision → Finding loop.
 * Uses ONE primary Spring AI agent (not multi-agent swarm).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InvestigationAgentService {

    private final ChatClient chatClient;
    private final RequestClassificationService classificationService;
    private final InvestigationToolExecutor toolExecutor;
    private final InvestigationRepository investigationRepository;
    private final AgentTraceRepository agentTraceRepository;
    private final CodeRepositoryRepository codeRepositoryRepository;
    private final EvidenceEngine evidenceEngine;
    private final ObjectMapper objectMapper;
    private final com.example.Jark.service.MetricsService metricsService;
    private final InvestigationEventService investigationEventService;
    private final MultiModelInvestigationService multiModelInvestigationService;
    private final ReproductionTestService reproductionTestService;
    private final HypothesisFindingService hypothesisFindingService;
    private final FindingValidator findingValidator;

    /**
     * Orchestrates the complete investigation workflow.
     */
    @Transactional
    public Investigation orchestrateInvestigation(Long repositoryId, String userRequest) {
        log.info("Starting investigation for repository {} with request: {}", repositoryId, userRequest);
        metricsService.recordInvestigationEvent("started");

        long startTime = System.currentTimeMillis();

        // Step 1: Classify the request
        RequestClassification classification = classificationService.classifyRequest(userRequest);
        
        // Step 2: Reject OUT_OF_SCOPE requests immediately
        if (classification == RequestClassification.OUT_OF_SCOPE) {
            Investigation investigation = createInvestigation(repositoryId, userRequest, "REJECTED_OUT_OF_SCOPE");
            investigationEventService.publishStatus(repositoryId, investigation.getId(), investigation.getStatus());
            persistTrace(investigation, "CLASSIFICATION", "Request rejected as out of scope", 
                    Map.of("request", userRequest), Map.of("classification", classification.toString()));
            return investigation;
        }
        
        // Step 3: Create investigation record
        Investigation investigation = createInvestigation(repositoryId, userRequest, "IN_PROGRESS");
        investigationEventService.publishStatus(repositoryId, investigation.getId(), investigation.getStatus());
        persistTrace(investigation, "CLASSIFICATION", "Request classified", 
                    Map.of("request", userRequest), Map.of("classification", classification.toString()));
        
        // Step 4: Run investigation loop
        java.util.List<com.example.Jark.evidence.model.EvidenceItem> collectedEvidence = new java.util.ArrayList<>();
        InvestigationDecision finalDecision = runInvestigationLoop(investigation, userRequest, classification, collectedEvidence);

        // Step 4b: Multi-LLM diagnosis + cross-model falsification stage.
        // Independent models propose hypotheses; reviewer models challenge them.
        // Results are persisted with full provenance and streamed as traces.
        List<Hypothesis> hypotheses = List.of();
        try {
            hypotheses = multiModelInvestigationService.runStage(investigation, userRequest, collectedEvidence);
        } catch (Exception e) {
            log.error("Multi-model stage failed for investigation {}", investigation.getId(), e);
            persistTrace(investigation, "FAILURE", "Multi-model stage error",
                    null, Map.of("error", String.valueOf(e.getMessage())));
        }

        // Step 5: Finding generation. The agent loop contributes its own finding
        // when it reached MAKE_FINDING; independently, hypotheses that survived
        // cross-model falsification (SUPPORTED) are converted into findings —
        // but only after deterministic repository verification below.
        List<Finding> findings = new ArrayList<>();
        if (finalDecision.sufficientEvidence()) {
            persistTrace(investigation, "FINDING", "Investigation agent produced a finding",
                    Map.of("finding", finalDecision.preliminaryFinding()), null);

            Finding agentFinding = recordFindingFromDecision(investigation, finalDecision, collectedEvidence, classification);
            if (agentFinding != null) {
                findings.add(agentFinding);
            }
        }
        findings.addAll(hypothesisFindingService.recordFindings(investigation, hypotheses, collectedEvidence, classification));

        // Step 6: Evidence validation (Evidence Agent). Every recorded finding is
        // checked against actual repository artifacts; only CONFIRMED findings may
        // proceed to plan generation. Unsupported hypotheses can never become
        // confirmed findings — REJECTED stays rejected.
        List<Finding> validatedFindings = findings.isEmpty() ? List.of()
                : findingValidator.validateInvestigationFindings(investigation.getId());
        List<Finding> confirmedFindings = validatedFindings.stream()
                .filter(finding -> FindingValidator.CONFIRMED.equals(finding.getValidationStatus()))
                .toList();

        // Step 7: Update investigation status based on validated outcome
        if (!confirmedFindings.isEmpty()) {
            investigation.setStatus("COMPLETED");
            investigation.setCompletedAt(LocalDateTime.now());
            for (Finding confirmed : confirmedFindings) {
                persistTrace(investigation, "FINDING", "Finding validated: " + confirmed.getValidationStatus(),
                        Map.of("findingId", confirmed.getId(), "issueType", String.valueOf(confirmed.getIssueType())), null);

                // Reproduction-test stage: generate and execute a targeted JUnit
                // test against a scratch copy of the workspace to validate the defect.
                try {
                    reproductionTestService.generateAndExecute(investigation, confirmed, userRequest);
                } catch (Exception e) {
                    log.error("Reproduction-test stage failed for finding {}", confirmed.getId(), e);
                    persistTrace(investigation, "FAILURE", "Reproduction-test stage error",
                            null, Map.of("error", String.valueOf(e.getMessage())));
                }
            }
        } else {
            investigation.setStatus("FAILED_INSUFFICIENT_EVIDENCE");
            investigation.setCompletedAt(LocalDateTime.now());
            persistTrace(investigation, "FAILURE",
                    findings.isEmpty() ? "Investigation failed due to insufficient evidence"
                            : "All candidate findings failed evidence validation",
                    null, null);
        }
        
        investigationRepository.save(investigation);
        investigationEventService.publishStatus(repositoryId, investigation.getId(), investigation.getStatus());
        log.info("Investigation {} completed with status: {}", investigation.getId(), investigation.getStatus());

        long duration = System.currentTimeMillis() - startTime;
        metricsService.recordInvestigationDuration(investigation.getStatus(), duration);
        metricsService.recordInvestigationEvent("completed");

        return investigation;
    }

    /**
     * Runs the investigation loop: Request → Hypothesis → Tool → Observation → Evidence → Decision → Finding
     */
    private InvestigationDecision runInvestigationLoop(Investigation investigation, String userRequest, 
                                                   RequestClassification classification,
                                                   java.util.List<EvidenceItem> collectedEvidence) {
        int maxIterations = 10; // Prevent infinite loops
        InvestigationDecision currentDecision = null;
        String lastObservation = null;

        for (int iteration = 0; iteration < maxIterations; iteration++) {
            log.info("Investigation iteration {} for investigation {}", iteration + 1, investigation.getId());

            // Get next decision from agent
            currentDecision = getNextDecision(investigation, userRequest, classification, currentDecision, lastObservation);
            
            persistTrace(investigation, "DECISION", "Agent decision", 
                    Map.of("iteration", iteration), 
                    Map.of("action", currentDecision.action(), "reason", currentDecision.reason()));
            
            // Handle different decision actions
            switch (currentDecision.action()) {
                case CALL_TOOL:
                    String toolResult = executeTool(investigation.getRepository().getId(), currentDecision);
                    lastObservation = currentDecision.toolName() + " -> " + toolResult;
                    persistTrace(investigation, "TOOL_CALL", "Tool execution", 
                            Map.of("tool", currentDecision.toolName(), "params", currentDecision.toolParameters()),
                            Map.of("result", toolResult));

                    EvidenceItem evidenceItem = buildEvidenceFromTool(currentDecision.toolName(), currentDecision.toolParameters(), toolResult);
                    if (evidenceItem != null && collectedEvidence != null) {
                        collectedEvidence.add(evidenceItem);
                    }
                    break;
                    
                case MAKE_FINDING:
                    // Agent has sufficient evidence to make a finding
                    log.info("Agent decided to make finding: {}", currentDecision.preliminaryFinding());
                    return currentDecision;
                    
                case REQUEST_INFO:
                    // Agent needs more information from user
                    log.info("Agent requested additional information: {}", currentDecision.reason());
                    investigation.setStatus("AWAITING_USER_INPUT");
                    investigationRepository.save(investigation);
                    return currentDecision;
                    
                case STOP:
                    // Agent decided to stop without a finding
                    log.info("Agent decided to stop investigation: {}", currentDecision.reason());
                    return currentDecision;
                default:
                    throw new IllegalStateException("Unexpected decision action: " + currentDecision.action());
            }
        }
        
        // Max iterations reached without finding
        log.warn("Investigation reached max iterations without finding");
        return new InvestigationDecision(
                InvestigationDecision.DecisionAction.STOP,
                null,
                null,
                "Maximum iterations reached without sufficient evidence",
                0.0,
                false,
                null
        );
    }

    /**
     * Gets the next decision from the LLM based on current context.
     */
    private InvestigationDecision getNextDecision(Investigation investigation, String userRequest,
                                                  RequestClassification classification, InvestigationDecision previousDecision,
                                                  String lastObservation) {
        long startTime = System.currentTimeMillis();
        String model = "configured";
        try {
            String prompt = buildInvestigationPrompt(investigation, userRequest, classification, previousDecision, lastObservation);
            
            // messages() bypasses PromptTemplate: prompts legitimately contain
            // JSON braces that would break template parsing.
            String response = chatClient.prompt()
                    .messages(new SystemMessage("""
                        You are an investigation agent for Jark, a Java/Spring repository intelligence system.
                        
                        Your goal is to investigate the user's request using available tools and make evidence-based decisions.
                        
                        Available tools:
                        - findClass(repositoryId, className): Find a class by name
                        - findMethod(repositoryId, methodName): Find methods by name
                        - findAnnotation(repositoryId, annotationName): Find classes with specific annotation
                        - findDependencies(repositoryId, classFqn): Find class dependencies
                        - findDependents(repositoryId, classFqn): Find classes that depend on this class
                        - searchSemanticContext(repositoryId, query): Search for semantic context
                        - readFile(repositoryId, filePath): Read a file from the repository
                        - listFiles(repositoryId, directoryPath): List files in a directory
                        
                        Output your decision as JSON with this structure:
                        {
                            "action": "CALL_TOOL" | "MAKE_FINDING" | "REQUEST_INFO" | "STOP",
                            "toolName": "tool name (if CALL_TOOL)",
                            "toolParameters": "parameters as JSON string (if CALL_TOOL)",
                            "reason": "explanation of your decision",
                            "confidence": 0.0 to 1.0,
                            "sufficientEvidence": true/false,
                            "preliminaryFinding": "finding description (if sufficientEvidence is true)"
                        }
                        
                        You MUST NOT make a finding without sufficient evidence from tools.
                        You MUST NOT expose hidden chain-of-thought in your output.
                        When you choose MAKE_FINDING you MUST set "sufficientEvidence": true and
                        provide "preliminaryFinding" describing the concrete defect: what is wrong,
                        where it is, and why it matters. Do not use MAKE_FINDING to merely report
                        that you located a class or method.
                        If you can identify the concrete fix, append it to preliminaryFinding as
                        "Suggested fix: ..." using the exact annotation or code syntax
                        (for example: Suggested fix: add @PreAuthorize("hasRole('ADMIN')")
                        to the deleteUser method).
                        """), new UserMessage(prompt))
                    .call()
                    .content()
                    .trim();

            InvestigationDecision decision = objectMapper.treeToValue(
                    normalizeDecisionJson(objectMapper.readTree(extractJsonObject(response))),
                    InvestigationDecision.class);

            long duration = System.currentTimeMillis() - startTime;
            metricsService.recordLlmCall(model, "success");
            metricsService.recordLlmLatency(model, duration);
            // Spring AI's ChatClient abstraction does not expose provider usage consistently.
            // Keep this explicitly labelled as an estimate rather than reporting fabricated usage.
            metricsService.recordLlmTokenUsage(model, "input_estimated", estimateTokens(prompt));
            metricsService.recordLlmTokenUsage(model, "output_estimated", estimateTokens(response));
            
            return decision;
            
        } catch (Exception e) {
            long duration = System.currentTimeMillis() - startTime;
            metricsService.recordLlmCall(model, "error");
            metricsService.recordLlmLatency(model, duration);
            log.error("Failed to get next decision from agent", e);
            return new InvestigationDecision(
                    InvestigationDecision.DecisionAction.STOP,
                    null,
                    null,
                    "Failed to get decision: " + e.getMessage(),
                    0.0,
                    false,
                    null
            );
        }
    }

    private int estimateTokens(String content) {
        if (content == null || content.isBlank()) {
            return 0;
        }
        return (content.length() + 3) / 4;
    }

    /**
     * Extracts the first JSON object from an LLM response, tolerating markdown
     * code fences and surrounding prose that smaller local models often emit.
     */
    private static String extractJsonObject(String response) {
        String trimmed = response == null ? "" : response.trim();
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
            return trimmed.substring(start, end + 1);
        }
        return trimmed;
    }

    /**
     * Normalizes common LLM output deviations before binding to
     * {@link InvestigationDecision}: toolParameters emitted as a JSON object is
     * re-serialized to a string, and the action enum is upper-cased.
     */
    private static JsonNode normalizeDecisionJson(JsonNode node) {
        if (!(node instanceof ObjectNode obj)) {
            return node;
        }
        JsonNode params = obj.get("toolParameters");
        if (params != null && params.isObject()) {
            obj.put("toolParameters", params.toString());
        }
        JsonNode action = obj.get("action");
        if (action != null && action.isTextual()) {
            obj.put("action", action.asText().trim().toUpperCase());
        }
        // Smaller local models often emit MAKE_FINDING while omitting the
        // sufficiency fields. The action itself asserts sufficiency, so default
        // them rather than silently discarding the finding.
        if ("MAKE_FINDING".equals(obj.path("action").asText())) {
            if (!obj.hasNonNull("sufficientEvidence")) {
                obj.put("sufficientEvidence", true);
            }
            if (!obj.hasNonNull("preliminaryFinding")) {
                obj.put("preliminaryFinding", obj.path("reason").asText("Issue detected"));
            }
        }
        return obj;
    }

    /**
     * Executes a tool call based on the agent's decision.
     * Simplified version for initial implementation.
     */
    private String executeTool(Long repositoryId, InvestigationDecision decision) {
        long startTime = System.currentTimeMillis();
        String toolName = decision.toolName();
        try {
            log.info("Executing tool: {}", toolName);
            String serializedResult = toolExecutor.execute(repositoryId, toolName, decision.toolParameters());

            long duration = System.currentTimeMillis() - startTime;
            metricsService.recordToolExecution(toolName, "success");
            metricsService.recordToolLatency(toolName, duration);

            return serializedResult;

        } catch (Exception e) {
            log.error("Failed to execute tool: {}", decision.toolName(), e);
            long duration = System.currentTimeMillis() - startTime;
            metricsService.recordToolExecution(toolName, "error");
            metricsService.recordToolLatency(toolName, duration);
            return "Error executing tool: " + e.getMessage();
        }
    }

    /**
     * Builds the investigation prompt for the agent.
     */
    private String buildInvestigationPrompt(Investigation investigation, String userRequest,
                                          RequestClassification classification, InvestigationDecision previousDecision,
                                          String lastObservation) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("User Request: ").append(userRequest).append("\n");
        prompt.append("Classification: ").append(classification).append("\n");
        prompt.append("Repository ID: ").append(investigation.getRepository().getId()).append("\n");

        if (previousDecision != null) {
            prompt.append("Previous Decision: ").append(previousDecision.action())
                   .append(" - ").append(previousDecision.reason()).append("\n");
        }

        if (lastObservation != null) {
            String observation = lastObservation.length() > 6000
                    ? lastObservation.substring(0, 6000) + "...[truncated]"
                    : lastObservation;
            prompt.append("Last Tool Observation: ").append(observation).append("\n");
        }

        prompt.append("\nDetermine your next action. Should you call a tool to gather more evidence, ");
        prompt.append("or do you have sufficient evidence to make a finding?");
        prompt.append("\nUse the tool observations above to guide your next step; do not repeat a tool call ");
        prompt.append("that already returned a result unless you need different parameters.");

        return prompt.toString();
    }

    /**
     * Creates a new investigation record.
     */
    private Investigation createInvestigation(Long repositoryId, String userRequest, String status) {
        Investigation investigation = new Investigation();
        // Load the repository from database
        CodeRepository repository = codeRepositoryRepository.findById(repositoryId)
                .orElseThrow(() -> new IllegalArgumentException("Repository not found: " + repositoryId));
        investigation.setRepository(repository);
        investigation.setTitle(userRequest.substring(0, Math.min(255, userRequest.length())));
        investigation.setDescription(userRequest);
        investigation.setStatus(status);
        investigation.setStartedAt(LocalDateTime.now());
        return investigationRepository.save(investigation);
    }

    /**
     * Persists an agent trace for observability.
     */
    private void persistTrace(Investigation investigation, String stepType, String stepDescription, 
                             Map<String, Object> inputData, Map<String, Object> outputData) {
        try {
            AgentTrace trace = new AgentTrace();
            trace.setInvestigation(investigation);
            trace.setStepType(stepType);
            trace.setStepDescription(stepDescription);
            trace.setInputData(inputData != null ? objectMapper.writeValueAsString(inputData) : null);
            trace.setOutputData(outputData != null ? objectMapper.writeValueAsString(outputData) : null);
            AgentTrace persisted = agentTraceRepository.save(trace);
            investigationEventService.publishTrace(
                    investigation.getRepository().getId(), AgentTraceResponse.from(persisted));
        } catch (Exception e) {
            log.error("Failed to persist agent trace", e);
        }
    }

    /**
     * Constructs a deterministic EvidenceItem from an executed agent tool call.
     * Evidence types and metadata keys match the vocabulary understood by
     * {@link com.example.Jark.entity.Evidence#isValid()} and
     * {@link com.example.Jark.validator.FindingValidator} so recorded findings
     * can actually be confirmed.
     */
    private EvidenceItem buildEvidenceFromTool(String toolName, String params, String result) {
        if (toolName == null) {
            return null;
        }
        try {
            JsonNode paramsNode = params == null || params.isBlank() ? null : objectMapper.readTree(params);
            JsonNode responseNode = result == null || result.isBlank() ? null : objectMapper.readTree(result);
            JsonNode payload = responseNode != null && responseNode.has("result") && responseNode.get("result").isObject()
                    ? responseNode.get("result")
                    : responseNode;
            Map<String, Object> meta = new java.util.HashMap<>();
            if (params != null) {
                meta.put("parameters", params);
            }

            switch (toolName) {
                case "findClass": {
                    JsonNode cls = firstClass(payload);
                    if (cls == null) {
                        return null;
                    }
                    putClassMeta(meta, cls);
                    return new EvidenceItem("CLASS_NODE", "AstTools.findClass", result, meta, 1.0);
                }
                case "findMethod": {
                    String methodName = textParam(paramsNode, "methodName");
                    JsonNode cls = findClassWithMethod(payload, methodName);
                    if (cls == null) {
                        return null;
                    }
                    putClassMeta(meta, cls);
                    meta.put("methodName", methodName != null ? methodName : firstMethodName(cls));
                    return new EvidenceItem("METHOD_NODE", "AstTools.findMethod", result, meta, 1.0);
                }
                case "findAnnotation":
                case "findMethodAnnotation": {
                    JsonNode cls = firstClass(payload);
                    if (cls == null) {
                        return null;
                    }
                    putClassMeta(meta, cls);
                    meta.put("annotationName", textParam(paramsNode, "annotationName"));
                    if ("findMethodAnnotation".equals(toolName)) {
                        meta.put("methodName", firstMethodName(cls));
                    }
                    return new EvidenceItem("ANNOTATION", "AstTools." + toolName, result, meta, 1.0);
                }
                case "findDependencies":
                case "findDependents":
                case "findCallers":
                case "findCallees":
                    return new EvidenceItem("DEPENDENCY", "GraphTools." + toolName, result, meta, 1.0);
                case "searchSemanticContext":
                    return new EvidenceItem("SEMANTIC_CHUNK", "RagTools.searchSemanticContext", result, meta, 0.9);
                case "readFile": {
                    String filePath = responseNode != null && responseNode.has("filePath")
                            ? responseNode.get("filePath").asText()
                            : textParam(paramsNode, "filePath");
                    if (filePath == null) {
                        return null;
                    }
                    meta.put("filePath", filePath);
                    return new EvidenceItem("FILE_CONTENT", "RepositoryTools.readFile", result, meta, 1.0);
                }
                default:
                    return null;
            }
        } catch (Exception e) {
            log.warn("Failed to build structured evidence for tool {}: {}", toolName, e.getMessage());
            return null;
        }
    }

    private JsonNode firstClass(JsonNode payload) {
        if (payload == null || !payload.has("classes") || !payload.get("classes").isArray()
                || payload.get("classes").isEmpty()) {
            return null;
        }
        return payload.get("classes").get(0);
    }

    private JsonNode findClassWithMethod(JsonNode payload, String methodName) {
        JsonNode classes = payload != null ? payload.get("classes") : null;
        if (classes == null || !classes.isArray()) {
            return null;
        }
        for (JsonNode cls : classes) {
            JsonNode methods = cls.get("methods");
            if (methods == null || !methods.isArray()) {
                continue;
            }
            for (JsonNode method : methods) {
                if (methodName == null || methodName.equals(method.path("name").asText())) {
                    return cls;
                }
            }
        }
        return classes.isEmpty() ? null : classes.get(0);
    }

    private void putClassMeta(Map<String, Object> meta, JsonNode cls) {
        putIfText(meta, "className", cls.get("className"));
        putIfText(meta, "simpleName", cls.get("className"));
        putIfText(meta, "filePath", cls.get("filePath"));
        JsonNode start = cls.get("startLine");
        JsonNode end = cls.get("endLine");
        if (start != null && start.isNumber() && end != null && end.isNumber()) {
            meta.put("startLine", start.intValue());
            meta.put("endLine", end.intValue());
        }
    }

    private String firstMethodName(JsonNode cls) {
        JsonNode methods = cls != null ? cls.get("methods") : null;
        if (methods != null && methods.isArray() && !methods.isEmpty()) {
            return methods.get(0).path("name").asText(null);
        }
        return null;
    }

    private String textParam(JsonNode params, String field) {
        JsonNode value = params != null ? params.get(field) : null;
        return value != null && value.isTextual() ? value.asText() : null;
    }

    private void putIfText(Map<String, Object> meta, String key, JsonNode node) {
        if (node != null && node.isTextual() && !node.asText().isBlank()) {
            meta.put(key, node.asText());
        }
    }

    /**
     * Constructs and records a structured Finding linked with formal evidence.
     */
    private Finding recordFindingFromDecision(Investigation investigation, InvestigationDecision decision,
                                           java.util.List<EvidenceItem> evidenceItems, RequestClassification classification) {
        try {
            Long repoId = investigation.getRepository() != null ? investigation.getRepository().getId() : 1L;
            String findingText = decision.preliminaryFinding() != null ? decision.preliminaryFinding() : "Issue detected";
            
            String targetClass = "UnknownClass";
            String targetMethod = null;
            String filePath = "src/main/java/Unknown.java";
            LineRange lineRange = LineRange.of(1, 1);
            String issueType = com.example.Jark.evidence.model.IssueTypes.fromText(findingText);

            // Extract verifiable metadata if present in collected evidence items
            for (EvidenceItem item : evidenceItems) {
                if (item.metadata() != null) {
                    if (item.metadata().get("fullyQualifiedName") != null) {
                        targetClass = item.metadata().get("fullyQualifiedName").toString();
                    } else if (item.metadata().get("simpleName") != null) {
                        targetClass = item.metadata().get("simpleName").toString();
                    } else if (item.metadata().get("className") != null) {
                        targetClass = item.metadata().get("className").toString();
                    }
                    if (item.metadata().get("methodName") != null) {
                        targetMethod = item.metadata().get("methodName").toString();
                    }
                    if (item.metadata().get("filePath") != null) {
                        filePath = item.metadata().get("filePath").toString();
                    }
                    if (item.metadata().get("startLine") instanceof Number start && item.metadata().get("endLine") instanceof Number end) {
                        lineRange = LineRange.of(start.intValue(), Math.max(start.intValue(), end.intValue()));
                    }
                }
            }

            // Fallback: if no tool reported a method, check whether the finding
            // text names a method that appeared in tool results.
            if (targetMethod == null) {
                targetMethod = findMentionedMethod(findingText, evidenceItems);
            }

            java.util.List<EvidenceItem> refs = new java.util.ArrayList<>(evidenceItems);
            if (refs.isEmpty()) {
                refs.add(new EvidenceItem("INFERRED", "AgentInference", findingText, 
                        Map.of("confidence", decision.confidence()), decision.confidence()));
            }

            String source = "HYBRID";
            if (!refs.isEmpty() && refs.get(0).evidenceType() != null) {
                String type = refs.get(0).evidenceType();
                if (type.contains("AST")) source = "AST";
                else if (type.contains("GRAPH")) source = "GRAPH";
                else if (type.contains("RAG")) source = "RAG";
            }

            StructuredFinding structuredFinding = StructuredFinding.builder()
                    .repositoryId(repoId)
                    .filePath(filePath)
                    .lineRange(lineRange)
                    .targetClass(targetClass)
                    .targetMethod(targetMethod)
                    .issueType(issueType)
                    .severity("HIGH")
                    .title(findingText.length() > 80 ? findingText.substring(0, 77) + "..." : findingText)
                    .description(findingText)
                    .evidenceReferences(refs)
                    .evidenceSource(source)
                    .validationStatus("PENDING_VALIDATION")
                    .build();

            return evidenceEngine.recordFinding(investigation, structuredFinding);
        } catch (Exception e) {
            log.error("Failed to record structured finding for investigation {}", investigation.getId(), e);
            return null;
        }
    }

    /**
     * Scans tool-result payloads for method names (JSON {@code "name":"..."}
     * entries) and returns the first one explicitly mentioned in the finding
     * text. Used when no evidence item carried structured method metadata.
     */
    private String findMentionedMethod(String findingText, java.util.List<EvidenceItem> evidenceItems) {
        if (findingText == null || evidenceItems == null) {
            return null;
        }
        String lowerText = findingText.toLowerCase();
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("\\\"name\\\"\\s*:\\s*\\\"([A-Za-z_]\\w*)\\\"")
                .matcher("");
        for (EvidenceItem item : evidenceItems) {
            if (item.content() == null) {
                continue;
            }
            matcher.reset(item.content());
            while (matcher.find()) {
                String name = matcher.group(1);
                if (name.length() > 2 && lowerText.contains(name.toLowerCase())) {
                    return name;
                }
            }
        }
        return null;
    }
}
