package org.vros.scenario.api;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.vros.contracts.optimization.OptimizationProblem;

@RestController
@RequestMapping("/internal/scenarios")
@RequiredArgsConstructor
public class ScenarioInternalController {

    private final ScenarioService scenarioService;

    @GetMapping("/{id}/problem")
    public OptimizationProblem problem(@PathVariable Long id) {
        return scenarioService.buildProblem(id);
    }
}
