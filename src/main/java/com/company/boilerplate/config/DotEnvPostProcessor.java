package com.company.boilerplate.config;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/** Loads .env file from the working directory into the Spring environment at lowest priority. */
public class DotEnvPostProcessor implements EnvironmentPostProcessor {

    private static final String SOURCE_NAME = "dotenv";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        Path envFile = Paths.get(".env");
        if (!Files.exists(envFile)) {
            return;
        }
        Map<String, Object> props = parse(envFile);
        if (!props.isEmpty()) {
            // addLast = lowest priority: system env and application.yml override .env
            environment.getPropertySources().addLast(new MapPropertySource(SOURCE_NAME, props));
        }
    }

    @SuppressWarnings("checkstyle:MagicNumber")
    private Map<String, Object> parse(Path file) {
        Map<String, Object> props = new LinkedHashMap<>();
        try (BufferedReader reader = Files.newBufferedReader(file)) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.strip();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                int idx = line.indexOf('=');
                if (idx <= 0) {
                    continue;
                }
                String key = line.substring(0, idx).strip();
                String value = stripQuotes(line.substring(idx + 1).strip());
                props.put(key, value);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read .env file: " + file.toAbsolutePath(), e);
        }
        return props;
    }

    @SuppressWarnings("checkstyle:MagicNumber")
    private String stripQuotes(String value) {
        if (value.length() >= 2 && isQuoted(value)) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    @SuppressWarnings("checkstyle:MagicNumber")
    private boolean isQuoted(String value) {
        char first = value.charAt(0);
        char last = value.charAt(value.length() - 1);
        return (first == '"' && last == '"') || (first == '\'' && last == '\'');
    }
}
