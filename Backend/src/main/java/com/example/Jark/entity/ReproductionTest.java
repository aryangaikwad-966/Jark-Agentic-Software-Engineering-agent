package com.example.Jark.entity;

import java.time.LocalDateTime;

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
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * A generated reproduction test and its execution outcome.
 *
 * <p>The test source is produced by the LLM from the reported problem,
 * repository source, confirmed evidence and hypotheses — then executed inside
 * the Docker sandbox against a scratch copy of the workspace. The original
 * repository is never modified. {@code outcome} is one of:
 * DEFECT_REPRODUCED, DEFECT_NOT_REPRODUCED, TEST_INVALID,
 * TEST_EXECUTION_BLOCKED, INSUFFICIENT_EVIDENCE.
 */
@Entity
@Table(name = "reproduction_tests")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReproductionTest {

    public static final String PHASE_BEFORE_FIX = "BEFORE_FIX";
    public static final String PHASE_AFTER_FIX = "AFTER_FIX";

    public static final String OUTCOME_REPRODUCED = "DEFECT_REPRODUCED";
    public static final String OUTCOME_NOT_REPRODUCED = "DEFECT_NOT_REPRODUCED";
    public static final String OUTCOME_INVALID = "TEST_INVALID";
    public static final String OUTCOME_BLOCKED = "TEST_EXECUTION_BLOCKED";
    public static final String OUTCOME_INSUFFICIENT = "INSUFFICIENT_EVIDENCE";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "investigation_id", nullable = false)
    private Investigation investigation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "finding_id")
    private Finding finding;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hypothesis_id")
    private Hypothesis hypothesis;

    @Column(name = "phase", nullable = false, length = 20)
    private String phase = PHASE_BEFORE_FIX;

    @Column(name = "test_file_path", length = 500)
    private String testFilePath;

    @Column(name = "test_package", length = 255)
    private String testPackage;

    @Column(name = "test_class_name", length = 255)
    private String testClassName;

    @Column(name = "expected_behavior", columnDefinition = "TEXT")
    private String expectedBehavior;

    @Column(name = "test_source", columnDefinition = "MEDIUMTEXT")
    private String testSource;

    @Column(name = "outcome", length = 40)
    private String outcome;

    @Column(name = "failure_analysis", columnDefinition = "TEXT")
    private String failureAnalysis;

    @Column(name = "command_output", columnDefinition = "MEDIUMTEXT")
    private String commandOutput;

    @Column(name = "exit_code")
    private Integer exitCode;

    @Column(name = "executed_at")
    private LocalDateTime executedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
