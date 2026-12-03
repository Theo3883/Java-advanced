package org.vros.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.vros.contracts.optimization.OptimizationProgressEvent;
import org.vros.optimization.api.OptimizationJob;
import org.vros.optimization.api.OptimizationProgressNotifier;

@Configuration
public class ApplicationConfig {

    /**
     * Fallback notifier for non-web slices and tests. The STOMP broadcaster in the API module is
     * marked {@code @Primary}, so the WebSocket implementation wins when it is present.
     */
    @Bean
    public OptimizationProgressNotifier noOpOptimizationProgressNotifier() {
        return new OptimizationProgressNotifier() {
            @Override
            public void notifyProgress(OptimizationProgressEvent event) {
                // no-op
            }

            @Override
            public void notifyTerminal(OptimizationJob job) {
                // no-op
            }
        };
    }
}
