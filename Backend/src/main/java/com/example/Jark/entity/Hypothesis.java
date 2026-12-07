package com.example.Jark.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * A normalized root-cause hypothesis. Multiple models may propose the same
 * underlying cause; they share one {@code hypothesisKey} while each model's
 * original reasoning is preserved in {@code proposals} and challenge results.
 */
@Entity
@Table(name = "hypotheses", indexes = {
        @Index(name = "idx_hypotheses_investigation", columnList = "investigation_id")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Hypothesis {

    public static final String STATUS_PROPOSED = "PROPOSED";
    public static final String STATUS_CHALLENGED = "CHALLENGED";
    public static final String STATUS_SUPPORTED = "SUPPORTED";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_INSUFFICIENT_EVIDENCE = "INSUFFICIENT_EVIDENCE";
    public static final String STATUS_NEEDS_MORE_INVESTIGATION = "NEEDS_MORE_INVESTIGATION";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "investigation_id", nullable = false)
    private Investigation investigation;

    /** Normalized deduplication key shared by equivalent hypotheses. */
    @Column(name = "hypothesis_key", nullable = false, length = 500)
    private String hypothesisKey;

    /** Model id of the first proposer (primary provenance). */
    @Column(name = "origin_model_id", nullable = false, length = 100)
    private String originModelId;

    @Column(name = "origin_model_name", nullable = false, length = 200)
    private String originModelName;

    /** The primary diagnosis payload (JSON of ModelDiagnosis). */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "diagnosis", columnDefinition = "JSON")
    private Map<String, Object> diagnosis;

    /** All proposing models: list of {modelId, modelName, diagnosis} entries. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "proposals", columnDefinition = "JSON")
    private java.util.List<Map<String, Object>> proposals;

    @Column(name = "status", nullable = false, length = 40)
    private String status = STATUS_PROPOSED;

    @Column(name = "confidence")
    private Double confidence;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
