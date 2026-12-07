package com.example.Jark.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * One cross-model falsification result: an independent reviewer model's
 * structured verdict on a hypothesis.
 */
@Entity
@Table(name = "challenge_results", indexes = {
        @Index(name = "idx_challenge_hypothesis", columnList = "hypothesis_id")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChallengeResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hypothesis_id", nullable = false)
    private Hypothesis hypothesis;

    @Column(name = "reviewer_model_id", nullable = false, length = 100)
    private String reviewerModelId;

    @Column(name = "reviewer_model_name", nullable = false, length = 200)
    private String reviewerModelName;

    /** Falsification round number (1-based). */
    @Column(name = "round", nullable = false)
    private int round;

    /** Verdict: SUPPORTED, CHALLENGED, REJECTED, INSUFFICIENT_EVIDENCE, NEEDS_MORE_INVESTIGATION. */
    @Column(name = "verdict", nullable = false, length = 40)
    private String verdict;

    /** Full structured ChallengeVerdict payload. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "response", columnDefinition = "JSON")
    private Map<String, Object> response;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
