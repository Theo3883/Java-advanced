package org.vros.optimization;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = {"org.vros.platform", "org.vros.optimization"})
public class OptimizationServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(OptimizationServiceApplication.class, args);
    }
}
