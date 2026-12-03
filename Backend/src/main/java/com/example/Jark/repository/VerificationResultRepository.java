package com.example.Jark.repository;

import com.example.Jark.entity.VerificationResult;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface VerificationResultRepository extends JpaRepository<VerificationResult, Long> {
    
    Optional<VerificationResult> findTopByExecutionIdOrderByCreatedAtDesc(Long executionId);

    Optional<VerificationResult> findTopByRemediationIdOrderByCreatedAtDesc(Long remediationId);

    /**
     * Latest verification produced for any remediation of the given plan,
     * covering rows that predate the remediation_id link (V16).
     */
    @Query("SELECT v FROM VerificationResult v WHERE v.execution.plan.id = :planId ORDER BY v.createdAt DESC")
    List<VerificationResult> findLatestByPlanId(@Param("planId") Long planId, Pageable pageable);
}
