package com.example.Jark.agent.service;

import org.springframework.stereotype.Component;

import com.example.Jark.agent.tools.AstTools;
import com.example.Jark.agent.tools.GraphTools;
import com.example.Jark.agent.tools.RagTools;
import com.example.Jark.agent.tools.RepositoryTools;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Dispatches read-only investigation tool calls to the AST, graph, RAG, and
 * repository tool beans. Shared by the single-agent loop and the multi-LLM
 * falsification stage so both exercise identical capabilities.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InvestigationToolExecutor {

    private final AstTools astTools;
    private final GraphTools graphTools;
    private final RagTools ragTools;
    private final RepositoryTools repositoryTools;
    private final ObjectMapper objectMapper;

    /**
     * Executes a named tool with JSON parameters and returns the serialized
     * result. Throws {@link IllegalArgumentException} for unknown tools and
     * {@link IllegalStateException} wrapping execution failures.
     */
    public String execute(Long repositoryId, String toolName, String toolParametersJson) {
        try {
            JsonNode parameters = toolParametersJson == null || toolParametersJson.isBlank()
                    ? objectMapper.createObjectNode()
                    : objectMapper.readTree(toolParametersJson);
            Object result = switch (toolName) {
                case "findClass" -> astTools.findClass().apply(new AstTools.FindClassRequest(
                        repositoryId, text(parameters, "className")));
                case "findMethod" -> astTools.findMethod().apply(new AstTools.FindMethodRequest(
                        repositoryId, text(parameters, "methodName")));
                case "findAnnotation" -> astTools.findAnnotation().apply(new AstTools.FindAnnotationRequest(
                        repositoryId, text(parameters, "annotationName")));
                case "findMethodAnnotation" -> astTools.findMethodAnnotation().apply(
                        new AstTools.FindMethodAnnotationRequest(repositoryId, text(parameters, "annotationName")));
                case "findDependencies" -> graphTools.findDependencies().apply(new GraphTools.FindDependenciesRequest(
                        repositoryId, text(parameters, "classFqn")));
                case "findDependents" -> graphTools.findDependents().apply(new GraphTools.FindDependentsRequest(
                        repositoryId, text(parameters, "classFqn")));
                case "findCallers" -> graphTools.findCallers().apply(new GraphTools.FindCallersRequest(
                        repositoryId, text(parameters, "methodId")));
                case "findCallees" -> graphTools.findCallees().apply(new GraphTools.FindCalleesRequest(
                        repositoryId, text(parameters, "methodId")));
                case "searchSemanticContext" -> ragTools.searchSemanticContext().apply(
                        new RagTools.SearchSemanticContextRequest(repositoryId, text(parameters, "query"),
                                nullableText(parameters, "targetClass"), nullableText(parameters, "targetMethod"), null, 5));
                case "readFile" -> repositoryTools.readFile().apply(new RepositoryTools.ReadFileRequest(
                        repositoryId, text(parameters, "filePath")));
                case "listFiles" -> repositoryTools.listFiles().apply(new RepositoryTools.ListFilesRequest(
                        repositoryId, nullableText(parameters, "directoryPath")));
                default -> throw new IllegalArgumentException("Unsupported investigation tool: " + toolName);
            };
            return objectMapper.writeValueAsString(result);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Tool execution failed: " + e.getMessage(), e);
        }
    }

    private String text(JsonNode parameters, String field) {
        String value = nullableText(parameters, field);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing required tool parameter: " + field);
        }
        return value;
    }

    private String nullableText(JsonNode parameters, String field) {
        JsonNode value = parameters.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }
}
