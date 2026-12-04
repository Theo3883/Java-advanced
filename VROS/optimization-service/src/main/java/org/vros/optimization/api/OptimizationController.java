package org.vros.optimization.api;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.vros.optimization.domain.OptimizationJobStatus;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping(path = "/api/v1/optimization", produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
public class OptimizationController {

    private final OptimizationService optimizationService;

    @PostMapping(value = "/jobs", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<OptimizationJobResponse> submit(@Valid @RequestBody SubmitOptimizationRequest request) {
        var job = optimizationService.submit(request.getScenarioId());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{jobId}").buildAndExpand(job.getId()).toUri();
        return ResponseEntity.accepted().location(location)
                .body(OptimizationMapper.toResponse(job));
    }

    @GetMapping("/jobs/{jobId}")
    @PreAuthorize("hasAnyRole('ADMIN','DRIVER')")
    public OptimizationJobResponse getJob(@PathVariable UUID jobId) {
        return OptimizationMapper.toResponse(optimizationService.getJob(jobId));
    }

    @GetMapping("/jobs/{jobId}/solution")
    @PreAuthorize("hasAnyRole('ADMIN','DRIVER')")
    public OptimizationSolutionResponse getSolution(@PathVariable UUID jobId) {
        return optimizationService.getSolution(jobId);
    }

    @GetMapping("/jobs")
    @PreAuthorize("hasAnyRole('ADMIN','DRIVER')")
    public List<OptimizationJobResponse> list(
            @RequestParam(required = false) Long scenarioId,
            @RequestParam(required = false) OptimizationJobStatus status) {
        return optimizationService.list(scenarioId, status).stream()
                .map(OptimizationMapper::toResponse)
                .toList();
    }
}
