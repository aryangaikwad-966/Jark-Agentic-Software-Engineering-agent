package com.example.Jark.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.Jark.entity.Hypothesis;

public interface HypothesisRepository extends JpaRepository<Hypothesis, Long> {

    List<Hypothesis> findByInvestigationIdOrderByCreatedAtAsc(Long investigationId);
}
