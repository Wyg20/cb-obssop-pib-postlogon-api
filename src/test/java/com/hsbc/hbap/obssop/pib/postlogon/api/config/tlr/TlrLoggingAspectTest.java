package com.hsbc.hbap.obssop.pib.postlogon.api.config.tlr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class TlrLoggingAspectTest {

    @Test
    void sensitiveFieldsAreMasked() {
        TlrProperties properties = new TlrProperties();
        SensitiveDataMasker masker = new SensitiveDataMasker(properties);
        assertEquals("E********1", masker.maskPermEid("E100000001"));
        assertEquals("****0001", masker.maskRequestId("req-1000-0001"));
        String maskedJson = masker.maskJson("{\"permEid\":\"E100000001\",\"token\":\"secret\"}");
        assertFalse(maskedJson.contains("E100000001"));
        assertFalse(maskedJson.contains("secret"));

        properties.setMaskEnabled(false);
        assertEquals("E100000001", masker.maskPermEid("E100000001"));
    }

    @Test
    void bufferIsBoundedAndTtlAware() {
        TlrProperties properties = new TlrProperties();
        properties.setBufferCapacity(3);
        properties.setTtlSeconds(60);
        TlrLogBuffer buffer = new TlrLogBuffer(properties);
        buffer.add("line-1");
        buffer.add("line-2");
        buffer.add("line-3");
        buffer.add("line-4");
        assertEquals(3, buffer.snapshot().size());
        assertEquals("line-2", buffer.snapshot().getFirst());
    }

    @Test
    void splunkPublisherOnlyEnabledWhenBothUrlAndTokenAreSet() {
        TlrProperties properties = new TlrProperties();
        TlrSplunkPublisher publisher = new TlrSplunkPublisher(properties);
        assertFalse(publisher.isEnabled());
        publisher.publish("ignored");
        assertEquals(0L, publisher.queuedCount());

        properties.getSplunk().setUrl("http://localhost:8088/services/collector");
        assertFalse(publisher.isEnabled());
        properties.getSplunk().setToken("demo-token");
        assertTrue(publisher.isEnabled());
        publisher.publish("TLR_EVENT {\"status\":200}");
        publisher.shutdown();
    }

    @Test
    void filterExcludesActuatorAndWellKnownPaths() {
        TlrProperties properties = new TlrProperties();
        TlrLoggerFilter filter = new TlrLoggerFilter(properties, new SensitiveDataMasker(properties),
                new TlrLogBuffer(properties), new TlrSplunkPublisher(properties));
        assertTrue(filter.shouldNotFilter(request("/actuator/health")));
        assertTrue(filter.shouldNotFilter(request("/health")));
        assertTrue(filter.shouldNotFilter(request("/.well-known/acme-challenge")));
        assertFalse(filter.shouldNotFilter(request("/v1/customer-logon")));
        properties.setEnabled(false);
        assertTrue(filter.shouldNotFilter(request("/v1/customer-logon")));
    }

    private MockHttpServletRequest request(String path) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
        request.setRequestURI(path);
        return request;
    }
}
