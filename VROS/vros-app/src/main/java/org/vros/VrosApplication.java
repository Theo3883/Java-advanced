package org.vros;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication(exclude = org.springdoc.core.configuration.SpringDocHateoasConfiguration.class)
@EnableCaching
@EnableAsync
@ConfigurationPropertiesScan
public class VrosApplication {

    public static void main(String[] args) {
        SpringApplication.run(VrosApplication.class, args);
    }

}
