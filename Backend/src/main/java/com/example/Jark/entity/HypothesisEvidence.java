package com.example.Jark.entity;

import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A concrete piece of repository evidence collected specifically to evaluate a
 * {@link Hypothesis} during cross-model falsification. Unlike model-reported
 * claims inside a diagnosis, these rows are produced by deterministic
 * read-only tool execution and therefore carry provenance.
 */
@Entity
@Table(name = "hypothesis_evidence", indexes = {
        @jakarta.persistence.Index(name = "idx_hypothesis_evidence_hypothesis",
                columnList = "hypothesis_id")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class HypothesisEvidence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hypothesis_id", nullable = false)
    private Hypothesis hypothesis;

    /** Falsification round in which the evidence was gathered (0 = initial). */
    @Column(name = "challenge_round", nullable = false)
    private int challengeRound;

    /** TOOL_CALL, AST_NODE, FILE_CONTENT, ... mirrors EvidenceItem.evidenceType. */
    @Column(name = "evidence_type", nullable = false, length = 50)
    private String evidenceType;

    @Column(name = "source", length = 100)
    private String source;

    @Column(name = "file_path", length = 500)
    private String filePath;

    @Column(name = "line_range", length = 50)
    private String lineRange;

    @Column(name = "content", columnDefinition = "TEXT")
    private String content;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metadata", columnDefinition = "JSON")
    private String metadata;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
