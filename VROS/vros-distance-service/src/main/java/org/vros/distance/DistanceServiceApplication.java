package org.vros.distance;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class DistanceServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(DistanceServiceApplication.class, args);
    }
}
