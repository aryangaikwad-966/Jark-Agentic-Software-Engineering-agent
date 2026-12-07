package com.example.Jark.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * One bounded execution of a configured LLM against an investigation.
 * Records provenance and outcome; failed executions are persisted too.
 */
@Entity
@Table(name = "model_executions")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ModelExecution {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "investigation_id", nullable = false)
    private Investigation investigation;

    @Column(name = "model_id", nullable = false, length = 100)
    private String modelId;

    @Column(name = "provider", nullable = false, length = 50)
    private String provider;

    @Column(name = "model_name", nullable = false, length = 200)
    private String modelName;

    /** Purpose of the call: {@code diagnosis} or {@code review}. */
    @Column(name = "purpose", nullable = false, length = 30)
    private String purpose;

    @Column(name = "success", nullable = false)
    private boolean success;

    @Column(name = "latency_ms")
    private Long latencyMs;

    @Column(name = "attempts", nullable = false)
    private int attempts;

    @Column(name = "error", columnDefinition = "TEXT")
    private String error;

    @Column(name = "output", columnDefinition = "MEDIUMTEXT")
    private String output;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
