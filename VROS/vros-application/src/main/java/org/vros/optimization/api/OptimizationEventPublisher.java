package org.vros.optimization.api;

import org.vros.contracts.optimization.OptimizationRequestEvent;

public interface OptimizationEventPublisher {

    void publishRequest(OptimizationRequestEvent event);
}
