package com.example.Jark.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.Jark.entity.HypothesisEvidence;

public interface HypothesisEvidenceRepository extends JpaRepository<HypothesisEvidence, Long> {

    List<HypothesisEvidence> findByHypothesisIdOrderByCreatedAtAsc(Long hypothesisId);

    List<HypothesisEvidence> findByHypothesis_Investigation_IdOrderByCreatedAtAsc(Long investigationId);
}
