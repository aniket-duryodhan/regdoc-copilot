package com.aniket.regdoc;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class RegDocCopilotApplication {

    public static void main(String[] args) {
        SpringApplication.run(RegDocCopilotApplication.class, args);
    }
}
