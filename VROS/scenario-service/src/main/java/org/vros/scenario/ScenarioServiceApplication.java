package org.vros.scenario;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = {"org.vros.platform", "org.vros.scenario"})
public class ScenarioServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(ScenarioServiceApplication.class, args);
    }
}
