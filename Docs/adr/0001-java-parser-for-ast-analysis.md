# ADR 0001: JavaParser for AST Analysis

Status: Accepted
Date: 2026-12

## Context

Jark needs deterministic structural truth about Java/Spring repositories: classes, methods,
annotations, modifiers, type hierarchies, and call structure. Regex-based parsing is brittle
across formatting, generics, and nested types.

## Decision

Use JavaParser (via `AstAnalysisService` / `RepositoryIndexService`) as the single source of
structural truth. AST answers "what exists and how is it shaped"; it is never asked semantic
questions.

## Consequences

- Deterministic, testable structural queries (`AstTools`: findClass, findMethod,
  findAnnotation, findMethodAnnotation).
- Java-only scope is explicit; multi-language support is excluded by design.
- Parse failures surface as evidence-quality issues rather than silent wrong answers.
