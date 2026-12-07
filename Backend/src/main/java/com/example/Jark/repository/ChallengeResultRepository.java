package com.example.Jark.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.Jark.entity.ChallengeResult;

public interface ChallengeResultRepository extends JpaRepository<ChallengeResult, Long> {

    List<ChallengeResult> findByHypothesisIdOrderByCreatedAtAsc(Long hypothesisId);

    List<ChallengeResult> findByHypothesis_Investigation_IdOrderByCreatedAtAsc(Long investigationId);
}
