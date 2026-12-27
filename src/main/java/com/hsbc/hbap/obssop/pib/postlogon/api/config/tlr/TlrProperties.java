package com.hsbc.hbap.obssop.pib.postlogon.api.config.tlr;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** Local TLR-style logging configuration; Splunk publishing is disabled unless both URL and Token are set. */
@Component
@ConfigurationProperties(prefix = "hbsc.tlr")
public class TlrProperties {

    private boolean enabled = true;
    private boolean maskEnabled = true;
    private int ttlSeconds = 300;
    private int bufferCapacity = 1000;
    private List<String> excludedPaths = List.of("/actuator/**", "/health", "/.well-known/**");
    private Splunk splunk = new Splunk();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isMaskEnabled() {
        return maskEnabled;
    }

    public void setMaskEnabled(boolean maskEnabled) {
        this.maskEnabled = maskEnabled;
    }

    public int getTtlSeconds() {
        return ttlSeconds;
    }

    public void setTtlSeconds(int ttlSeconds) {
        this.ttlSeconds = Math.max(1, ttlSeconds);
    }

    public int getBufferCapacity() {
        return bufferCapacity;
    }

    public void setBufferCapacity(int bufferCapacity) {
        this.bufferCapacity = Math.max(1, bufferCapacity);
    }

    public List<String> getExcludedPaths() {
        return excludedPaths;
    }

    public void setExcludedPaths(List<String> excludedPaths) {
        this.excludedPaths = excludedPaths == null ? List.of() : List.copyOf(excludedPaths);
    }

    public Splunk getSplunk() {
        return splunk;
    }

    public void setSplunk(Splunk splunk) {
        this.splunk = splunk == null ? new Splunk() : splunk;
    }

    /** Splunk publisher settings; demo only emits local logs and never sends data externally. */
    public static class Splunk {

        private String url = "";
        private String token = "";
        private int queueCapacity = 512;

        public String getUrl() {
            return url;
        }

        public void setUrl(String url) {
            this.url = url == null ? "" : url;
        }

        public String getToken() {
            return token;
        }

        public void setToken(String token) {
            this.token = token == null ? "" : token;
        }

        public int getQueueCapacity() {
            return queueCapacity;
        }

        public void setQueueCapacity(int queueCapacity) {
            this.queueCapacity = Math.max(1, queueCapacity);
        }

        public boolean isConfigured() {
            return !url.isBlank() && !token.isBlank();
        }
    }
}
