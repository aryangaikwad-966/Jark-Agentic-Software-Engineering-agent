package com.example.Jark.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.Jark.entity.ModelExecution;

public interface ModelExecutionRepository extends JpaRepository<ModelExecution, Long> {

    List<ModelExecution> findByInvestigationIdOrderByCreatedAtAsc(Long investigationId);
}
