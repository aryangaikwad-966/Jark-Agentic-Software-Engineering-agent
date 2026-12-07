# ADR 0003: Hybrid RAG Instead of GraphRAG

Status: Accepted
Date: 2026-12

## Context

Semantic context (docs, comments, conventions, historical findings) must be retrievable, but
GraphRAG-style community detection adds cost and complexity without clear benefit at this scale.

## Decision

Use hybrid retrieval — vector + lexical + metadata/symbol + dependency-aware signals with
reranking and context assembly (`com.example.Jark.service.rag`) — evaluated by
`RetrievalEvaluationService` (Recall@K, Precision@K, MRR, NDCG@K) and ablation studies.

## Consequences

- Retrieval quality is measurable against deterministic ground-truth chunk IDs.
- No graph-community layer to maintain; dependency awareness comes from JGraphT signals.
- Retrieval is a supporting capability, not the investigation's source of truth.
