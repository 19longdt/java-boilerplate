package com.company.boilerplate.config;

import java.util.HashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;

import co.elastic.apm.attach.ElasticApmAttacher;

/**
 * Attaches the Elastic APM Java agent at startup via self-attach mode.
 *
 * <p>Reads config from {@code elastic.apm.*} in {@code application.yml} so Spring resolves
 * placeholders and profile-specific overrides apply. Only activates when {@code
 * elastic.apm.enabled=true} (ADR-0402).
 */
@Configuration
@ConfigurationProperties(prefix = "elastic.apm")
@ConditionalOnProperty(value = "elastic.apm.enabled", havingValue = "true")
public class ObservabilityConfig {

    private static final Logger LOG = LoggerFactory.getLogger(ObservabilityConfig.class);

    private String serverUrl;
    private String serviceName;
    private String environment;
    private String applicationPackages;
    private String logLevel;
    private String captureBody;
    private String spanFramesMinDuration;
    private String spanMinDuration;

    /** Attaches the Elastic APM agent after the application context is fully started. */
    @EventListener(ApplicationReadyEvent.class)
    public void attachApmAgent() {
        Map<String, String> props = new HashMap<>();
        props.put("server_url", serverUrl);
        props.put("service_name", serviceName);
        props.put("environment", environment);
        props.put("application_packages", applicationPackages);
        props.put("log_level", logLevel);
        props.put("capture_body", captureBody);
        props.put("span_frames_min_duration", spanFramesMinDuration);
        props.put("span_min_duration", spanMinDuration);
        ElasticApmAttacher.attach(props);
        LOG.info("Elastic APM agent attached (service={}, env={})", serviceName, environment);
    }

    /**
     * Sets the APM server URL.
     *
     * @param serverUrl APM server URL
     */
    public void setServerUrl(String serverUrl) {
        this.serverUrl = serverUrl;
    }

    /**
     * Sets the service name reported to APM.
     *
     * @param serviceName service name
     */
    public void setServiceName(String serviceName) {
        this.serviceName = serviceName;
    }

    /**
     * Sets the deployment environment (local, dev, prod).
     *
     * @param environment environment name
     */
    public void setEnvironment(String environment) {
        this.environment = environment;
    }

    /**
     * Sets the application packages for stack-trace filtering.
     *
     * @param applicationPackages comma-separated base packages
     */
    public void setApplicationPackages(String applicationPackages) {
        this.applicationPackages = applicationPackages;
    }

    /**
     * Sets the APM agent log level.
     *
     * @param logLevel log level (INFO, DEBUG, etc.)
     */
    public void setLogLevel(String logLevel) {
        this.logLevel = logLevel;
    }

    /**
     * Sets the body capture policy.
     *
     * @param captureBody OFF, ALL, ERRORS, or TRANSACTIONS
     */
    public void setCaptureBody(String captureBody) {
        this.captureBody = captureBody;
    }

    /**
     * Sets the minimum duration for span frame capture.
     *
     * @param spanFramesMinDuration duration string (e.g. 5ms)
     */
    public void setSpanFramesMinDuration(String spanFramesMinDuration) {
        this.spanFramesMinDuration = spanFramesMinDuration;
    }

    /**
     * Sets the minimum span duration to report.
     *
     * @param spanMinDuration duration string (e.g. 1ms)
     */
    public void setSpanMinDuration(String spanMinDuration) {
        this.spanMinDuration = spanMinDuration;
    }
}
