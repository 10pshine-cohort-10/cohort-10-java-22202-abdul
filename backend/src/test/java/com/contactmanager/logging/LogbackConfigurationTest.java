package com.contactmanager.logging;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.joran.JoranConfigurator;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.rolling.RollingFileAppender;
import ch.qos.logback.core.rolling.SizeAndTimeBasedRollingPolicy;
import org.junit.jupiter.api.Test;

import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class LogbackConfigurationTest {

    @Test
    void configuresInfoRootAndRollingFileAppender() throws Exception {
        Path logDir = Files.createTempDirectory("cms-log-test");
        String previousLogPath = System.getProperty("LOG_PATH");
        System.setProperty("LOG_PATH", logDir.toString());

        LoggerContext context = new LoggerContext();
        context.start();
        try {
            URL config = getClass().getClassLoader().getResource("logback-spring.xml");
            assertThat(config).isNotNull();

            JoranConfigurator configurator = new JoranConfigurator();
            configurator.setContext(context);
            configurator.doConfigure(config);

            Logger root = context.getLogger(Logger.ROOT_LOGGER_NAME);
            assertThat(root.getLevel()).isEqualTo(Level.INFO);
            assertThat(root.getAppender("CONSOLE")).isNotNull();

            RollingFileAppender<ILoggingEvent> fileAppender =
                    (RollingFileAppender<ILoggingEvent>) root.getAppender("ROLLING_FILE");
            assertThat(fileAppender).isNotNull();
            assertThat(fileAppender.isStarted()).isTrue();
            assertThat(Path.of(fileAppender.getFile()))
                    .isEqualTo(logDir.resolve("contact-management.log"));
            assertThat(fileAppender.getRollingPolicy())
                    .isInstanceOf(SizeAndTimeBasedRollingPolicy.class);

            assertThat(root.isInfoEnabled()).isTrue();
            assertThat(context.getLogger("org.hibernate.engine.jdbc.spi.SqlExceptionHelper").getLevel())
                    .isEqualTo(Level.OFF);
        } finally {
            context.stop();
            if (previousLogPath == null) {
                System.clearProperty("LOG_PATH");
            } else {
                System.setProperty("LOG_PATH", previousLogPath);
            }
        }

        assertThat(logDir.resolve("contact-management.log")).exists();
    }
}
