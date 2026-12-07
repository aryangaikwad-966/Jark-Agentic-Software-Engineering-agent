package com.example.Jark.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.Jark.entity.ReproductionTest;

public interface ReproductionTestRepository extends JpaRepository<ReproductionTest, Long> {

    List<ReproductionTest> findByInvestigationIdOrderByCreatedAtAsc(Long investigationId);

    List<ReproductionTest> findByInvestigationIdAndPhaseOrderByCreatedAtAsc(Long investigationId, String phase);
}
