package com.contactmanager.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
public class StartupLogging {

    private static final Logger log = LoggerFactory.getLogger(StartupLogging.class);

    private final Environment environment;

    public StartupLogging(Environment environment) {
        this.environment = environment;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void logApplicationStartup() {
        String applicationName = environment.getProperty("spring.application.name", "application");
        String activeProfiles = String.join(",", environment.getActiveProfiles());
        if (activeProfiles.isEmpty()) {
            activeProfiles = String.join(",", environment.getDefaultProfiles());
        }
        String port = environment.getProperty("local.server.port",
                environment.getProperty("server.port", "8080"));
        log.info("Started {} on port {} with profile(s) {}", applicationName, port, activeProfiles);
    }
}
