package com.airrs;

import java.nio.file.Path;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;

import com.airrs.config.DemoDataReset;

/**
 * Starts the Spring Boot application that serves the AIRRS web interface.
 */
@SpringBootApplication
public class AirrsApplication {

    public static void main(String[] args) {
        DemoDataReset.resetIfRequested(args, dataFilePath(args));
        SpringApplication application = new SpringApplication(AirrsApplication.class);
        application.setLogStartupInfo(false);
        application.addListeners((ApplicationListener<ApplicationReadyEvent>) event ->
                System.getLogger(AirrsApplication.class.getName())
                        .log(System.Logger.Level.INFO, "Started AirrsApplication"));
        application.run(args);
    }

    private static Path dataFilePath(String[] args) {
        String configuredPath = null;
        for (String argument : args) {
            if (argument.startsWith("--airrs.data.file=")) {
                configuredPath = argument.substring("--airrs.data.file=".length());
                break;
            }
        }
        if (configuredPath == null || configuredPath.isBlank()) {
            configuredPath = System.getProperty("airrs.data.file");
        }
        if (configuredPath == null || configuredPath.isBlank()) {
            configuredPath = System.getenv("AIRRS_DATA_FILE");
        }
        if (configuredPath == null || configuredPath.isBlank()) {
            return Path.of(System.getProperty("user.home"), "airrs-data", "airrs-data.json");
        }
        return Path.of(configuredPath.replace("${user.home}", System.getProperty("user.home")));
    }
}
