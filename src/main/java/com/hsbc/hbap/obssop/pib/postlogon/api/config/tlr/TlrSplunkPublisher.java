package com.hsbc.hbap.obssop.pib.postlogon.api.config.tlr;

import jakarta.annotation.PreDestroy;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Conditional local equivalent of Splunk publishing.
 * Publishing is attempted ONLY when both URL and Token are configured; full queue uses DiscardPolicy.
 * Demo mode writes to the local log and never transmits data externally.
 */
@Component
public class TlrSplunkPublisher {

    private static final Logger LOGGER = LoggerFactory.getLogger(TlrSplunkPublisher.class);

    private final TlrProperties properties;
    private final ExecutorService executor;

    public TlrSplunkPublisher(TlrProperties properties) {
        this.properties = properties;
        this.executor = new ThreadPoolExecutor(1, 1, 60L, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(properties.getSplunk().getQueueCapacity()),
                runnable -> {
                    Thread thread = new Thread(runnable, "tlr-splunk-local-");
                    thread.setDaemon(true);
                    return thread;
                },
                new ThreadPoolExecutor.DiscardPolicy());
    }

    public boolean isEnabled() {
        return properties.isEnabled() && properties.getSplunk().isConfigured();
    }

    public void publish(String maskedEventLine) {
        if (!isEnabled()) {
            return;
        }
        executor.execute(() -> LOGGER.info("TLR_SPLUNK_LOCAL_SINK {}", maskedEventLine));
    }

    public long queuedCount() {
        if (executor instanceof ThreadPoolExecutor pool) {
            return pool.getQueue().size();
        }
        return 0L;
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
    }
}
