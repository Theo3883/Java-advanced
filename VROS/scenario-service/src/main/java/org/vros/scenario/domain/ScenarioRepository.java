package org.vros.scenario.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ScenarioRepository extends JpaRepository<ScenarioEntity, Long> {
    List<ScenarioEntity> findByNameContainingIgnoreCase(String keyword);
}
