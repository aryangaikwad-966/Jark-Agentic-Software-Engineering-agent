package com.example.Jark.agent.llm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import com.example.Jark.agent.llm.LlmProperties.ModelSpec;
import com.example.Jark.agent.service.InvestigationToolExecutor;
import com.example.Jark.entity.ChallengeResult;
import com.example.Jark.entity.CodeRepository;
import com.example.Jark.entity.Hypothesis;
import com.example.Jark.entity.Investigation;
import com.example.Jark.entity.ModelExecution;
import com.example.Jark.repository.AgentTraceRepository;
import com.example.Jark.repository.ChallengeResultRepository;
import com.example.Jark.repository.HypothesisEvidenceRepository;
import com.example.Jark.repository.HypothesisRepository;
import com.example.Jark.repository.ModelExecutionRepository;
import com.example.Jark.service.InvestigationEventService;
import com.example.Jark.service.rag.RagService;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Verifies the multi-LLM stage: independent diagnoses, deduplication,
 * cross-model falsification, reviewer rejection of wrong diagnoses, and
 * honest handling of model failures.
 */
class MultiModelInvestigationServiceTest {

    private LlmProperties properties;
    private ModelRegistry registry;
    private ModelExecutionService executionService;
    private HypothesisRepository hypothesisRepository;
    private HypothesisEvidenceRepository hypothesisEvidenceRepository;
    private ChallengeResultRepository challengeResultRepository;
    private ModelExecutionRepository modelExecutionRepository;
    private MultiModelInvestigationService service;
    private Investigation investigation;

    @BeforeEach
    void setUp() {
        properties = new LlmProperties();
        hypothesisRepository = mock(HypothesisRepository.class);
        hypothesisEvidenceRepository = mock(HypothesisEvidenceRepository.class);
        challengeResultRepository = mock(ChallengeResultRepository.class);
        modelExecutionRepository = mock(ModelExecutionRepository.class);
        AgentTraceRepository traceRepository = mock(AgentTraceRepository.class);
        when(traceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        InvestigationEventService eventService = mock(InvestigationEventService.class);
        RagService ragService = mock(RagService.class);
        InvestigationToolExecutor toolExecutor = mock(InvestigationToolExecutor.class);

        when(hypothesisRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(challengeResultRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(modelExecutionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(traceRepository.save(any())).thenAnswer(inv -> {
            Object arg = inv.getArgument(0);
            if (arg instanceof com.example.Jark.entity.AgentTrace t) {
                t.setId(1L);
            }
            return arg;
        });
        when(toolExecutor.execute(any(), any(), any())).thenReturn("{}");

        registry = new ModelRegistry(properties, List.of());
        executionService = new ModelExecutionService(registry);
        service = new MultiModelInvestigationService(
                registry, executionService, toolExecutor,
                hypothesisRepository, hypothesisEvidenceRepository,
                challengeResultRepository, modelExecutionRepository,
                traceRepository, eventService, ragService, new ObjectMapper());

        CodeRepository repo = new CodeRepository();
        repo.setId(7L);
        repo.setName("demo");
        repo.setUrl("https://example.com/demo.git");
        repo.setBranch("main");
        investigation = new Investigation();
        investigation.setId(42L);
        investigation.setRepository(repo);
        investigation.setDescription("deleteUser has no authorization check");
    }

    private ModelSpec spec(String id, String... roles) {
        ModelSpec s = new ModelSpec();
        s.setId(id);
        s.setProvider("stub");
        s.setModel(id + "-model");
        s.setRoles(List.of(roles));
        s.setTimeoutMs(5_000);
        return s;
    }

    private void useFactory(java.util.function.Function<ModelSpec, String> responder) {
        ChatClientFactory factory = new ChatClientFactory() {
            @Override
            public boolean supports(ModelSpec s) {
                return "stub".equals(s.getProvider());
            }

            @Override
            public ChatClient create(ModelSpec s) {
                ChatModel model = new ChatModel() {
                    @Override
                    public ChatResponse call(Prompt prompt) {
                        return new ChatResponse(List.of(
                                new Generation(responder.apply(s))));
                    }

                    @Override
                    public org.springframework.ai.chat.prompt.ChatOptions getDefaultOptions() {
                        return null;
                    }
                };
                return ChatClient.builder(model).build();
            }
        };
        registry = new ModelRegistry(properties, List.of(factory));
        executionService = new ModelExecutionService(registry);
        AgentTraceRepository traceRepository = mock(AgentTraceRepository.class);
        when(traceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        service = new MultiModelInvestigationService(
                registry, executionService, mock(InvestigationToolExecutor.class),
                hypothesisRepository, hypothesisEvidenceRepository,
                challengeResultRepository, modelExecutionRepository,
                traceRepository, mock(InvestigationEventService.class),
                mock(RagService.class), new ObjectMapper());
        when(hypothesisRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(challengeResultRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(modelExecutionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private static String diagnosisJson(String id, String rootCause, String file) {
        return """
                {"diagnoses":[{
                  "hypothesisId":"%s",
                  "rootCause":"%s",
                  "explanation":"test explanation",
                  "filesAndSymbols":["%s"],
                  "requiredEvidence":["annotation presence"],
                  "availableEvidence":[],
                  "missingEvidence":[],
                  "reproductionStrategy":null,
                  "remediationDirection":"add annotation",
                  "confidence":0.95,
                  "assumptions":[],
                  "risks":[]
                }]}""".formatted(id, rootCause, file);
    }

    @Test
    void disabledStageReturnsNoHypotheses() {
        properties.setMultiModelEnabled(false);
        properties.setModels(List.of(spec("a", "diagnosis")));
        registry = new ModelRegistry(properties, List.of());
        executionService = new ModelExecutionService(registry);
        service = new MultiModelInvestigationService(registry, executionService,
                mock(InvestigationToolExecutor.class), hypothesisRepository,
                hypothesisEvidenceRepository, challengeResultRepository, modelExecutionRepository,
                mock(AgentTraceRepository.class), mock(InvestigationEventService.class),
                mock(RagService.class), new ObjectMapper());

        assertTrue(service.runStage(investigation, "req", List.of()).isEmpty());
    }

    @Test
    void independentModelsProduceMergedAndDistinctHypotheses() {
        ModelSpec a = spec("model-a", "diagnosis");
        ModelSpec b = spec("model-b", "diagnosis");
        properties.setModels(List.of(a, b));

        // model-b proposes two hypotheses; model-a proposes one overlapping cause
        AtomicInteger bCalls = new AtomicInteger();
        useFactory(s -> {
            if ("model-b".equals(s.getId()) && bCalls.getAndIncrement() == 0) {
                return """
                        {"diagnoses":[
                          {"hypothesisId":"h1","rootCause":"Missing method security on deleteUser",
                           "explanation":"e","filesAndSymbols":["UserController.java"],
                           "requiredEvidence":[],"availableEvidence":[],"missingEvidence":[],
                           "reproductionStrategy":null,"remediationDirection":"x",
                           "confidence":0.9,"assumptions":[],"risks":[]},
                          {"hypothesisId":"h2","rootCause":"SecurityConfig permits all delete mappings",
                           "explanation":"e","filesAndSymbols":["SecurityConfig.java"],
                           "requiredEvidence":[],"availableEvidence":[],"missingEvidence":[],
                           "reproductionStrategy":null,"remediationDirection":"x",
                           "confidence":0.7,"assumptions":[],"risks":[]}
                        ]}""";
            }
            if ("model-a".equals(s.getId())) {
                return diagnosisJson("h1", "Missing @PreAuthorize on deleteUser",
                        "UserController.java");
            }
            return "{\"verdict\":\"SUPPORTED\",\"supportingArguments\":[],\"contradictingEvidence\":[],"
                    + "\"unsupportedAssumptions\":[],\"missingEvidence\":[],\"requestedTools\":[],"
                    + "\"requestedTests\":[],\"alternativeExplanations\":[],\"confidence\":0.8}";
        });

        List<Hypothesis> result = service.runStage(investigation, "req", List.of());
        assertFalse(result.isEmpty());
        assertTrue(result.size() >= 2, "expected at least two distinct hypotheses");
    }

    @Test
    void reviewerCanRejectConfidentButWrongDiagnosis() {
        ModelSpec diagnoser = spec("diagnoser", "diagnosis");
        ModelSpec reviewer = spec("reviewer", "review");
        properties.setModels(List.of(diagnoser, reviewer));
        properties.getBudgets().setMaxChallengeRounds(1);

        useFactory(s -> {
            if ("diagnoser".equals(s.getId())) {
                // High-confidence but WRONG diagnosis
                return diagnosisJson("h1", "NullPointerException in UserService causes delete failure",
                        "UserService.java");
            }
            // reviewer model rejects it based on contradicting evidence
            return """
                    {"hypothesisId":"h1","verdict":"REJECTED",
                     "supportingArguments":[],
                     "contradictingEvidence":["UserController.deleteUser has no @PreAuthorize annotation"],
                     "unsupportedAssumptions":["NPE claim has no stack trace evidence"],
                     "missingEvidence":[],"requestedTools":[],"requestedTests":[],
                     "alternativeExplanations":["Missing method-level authorization"],
                     "confidence":0.9}""";
        });

        List<Hypothesis> result = service.runStage(investigation, "req", List.of());
        assertEquals(1, result.size());
        assertEquals(Hypothesis.STATUS_REJECTED, result.get(0).getStatus(),
                "reviewer must be able to reject a confident wrong diagnosis");
    }

    @Test
    void supportedHypothesisSurvivesFalsification() {
        ModelSpec diagnoser = spec("diagnoser", "diagnosis");
        ModelSpec reviewer = spec("reviewer", "review");
        properties.setModels(List.of(diagnoser, reviewer));
        properties.getBudgets().setMaxChallengeRounds(1);

        useFactory(s -> {
            if ("diagnoser".equals(s.getId())) {
                return diagnosisJson("h1", "Missing @PreAuthorize on deleteUser",
                        "UserController.java");
            }
            return """
                    {"hypothesisId":"h1","verdict":"SUPPORTED",
                     "supportingArguments":["annotation absent in AST evidence"],
                     "contradictingEvidence":[],"unsupportedAssumptions":[],
                     "missingEvidence":[],"requestedTools":[],"requestedTests":[],
                     "alternativeExplanations":[],"confidence":0.85}""";
        });

        List<Hypothesis> result = service.runStage(investigation, "req", List.of());
        assertEquals(Hypothesis.STATUS_SUPPORTED, result.get(0).getStatus());
    }

    @Test
    void failedModelDoesNotBecomeADiagnosis() {
        ModelSpec good = spec("good", "diagnosis", "review");
        ModelSpec bad = spec("bad", "diagnosis");
        properties.setModels(List.of(good, bad));
        properties.getBudgets().setMaxChallengeRounds(1);

        AtomicInteger badCalls = new AtomicInteger();
        useFactory(s -> {
            if ("bad".equals(s.getId())) {
                badCalls.incrementAndGet();
                throw new RuntimeException("provider unreachable");
            }
            // 'good' acts as diagnoser first, then as its own reviewer is excluded;
            // with only one review-capable model equal to origin, no review runs.
            return diagnosisJson("h1", "Missing @PreAuthorize on deleteUser",
                    "UserController.java");
        });

        List<Hypothesis> result = service.runStage(investigation, "req", List.of());
        assertEquals(1, result.size());
        assertEquals("good", result.get(0).getOriginModelId());
        assertTrue(badCalls.get() > 0, "bad model was attempted");
        // The failed execution must be recorded as a failure, not a diagnosis.
        Mockito.verify(modelExecutionRepository, Mockito.atLeastOnce()).save(
                Mockito.argThat(e -> e instanceof ModelExecution me && !me.isSuccess()));
    }

    @Test
    void modelCallBudgetIsEnforced() {
        properties.getBudgets().setMaxModelCalls(1);
        properties.setModels(List.of(
                spec("m1", "diagnosis"), spec("m2", "diagnosis")));

        useFactory(s -> diagnosisJson("h1", "Some root cause " + s.getId(), "File.java"));

        List<Hypothesis> result = service.runStage(investigation, "req", List.of());
        // Only one model call allowed: at most one diagnosis produced.
        long executions = result.stream().map(Hypothesis::getProposals)
                .mapToLong(List::size).sum();
        assertTrue(executions <= 1, "budget must cap total model executions");
    }
}
