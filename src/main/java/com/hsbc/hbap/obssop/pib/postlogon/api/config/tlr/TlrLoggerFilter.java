package com.hsbc.hbap.obssop.pib.postlogon.api.config.tlr;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;

/** Servlet filter recording masked method/path/status/duration/headers/query/body for TLR. */
public class TlrLoggerFilter extends OncePerRequestFilter {

    private static final Logger LOGGER = LoggerFactory.getLogger(TlrLoggerFilter.class);
    private static final int MAX_BODY_PREVIEW = 2048;

    private final TlrProperties properties;
    private final SensitiveDataMasker masker;
    private final TlrLogBuffer buffer;
    private final TlrSplunkPublisher publisher;

    public TlrLoggerFilter(TlrProperties properties, SensitiveDataMasker masker,
                           TlrLogBuffer buffer, TlrSplunkPublisher publisher) {
        this.properties = properties;
        this.masker = masker;
        this.buffer = buffer;
        this.publisher = publisher;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!properties.isEnabled()) {
            return true;
        }
        String path = request.getRequestURI();
        if (path == null) {
            return false;
        }
        for (String excluded : properties.getExcludedPaths()) {
            String pattern = excluded.trim();
            if (pattern.endsWith("/**") && path.startsWith(pattern.substring(0, pattern.length() - 3))) {
                return true;
            }
            if (path.equals(pattern)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        ContentCachingRequestWrapper wrappedRequest = new ContentCachingRequestWrapper(request);
        ContentCachingResponseWrapper wrappedResponse = new ContentCachingResponseWrapper(response);
        long startNanos = System.nanoTime();
        Throwable failure = null;
        try {
            filterChain.doFilter(wrappedRequest, wrappedResponse);
        } catch (ServletException | IOException ex) {
            failure = ex;
            throw ex;
        } finally {
            long durationMs = java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
            String line = buildEventLine(wrappedRequest, wrappedResponse, durationMs, failure);
            buffer.add(line);
            LOGGER.info("TLR_EVENT {}", line);
            publisher.publish(line);
            wrappedResponse.copyBodyToResponse();
        }
    }

    private String buildEventLine(ContentCachingRequestWrapper request, ContentCachingResponseWrapper response,
                                  long durationMs, Throwable failure) {
        Map<String, String> selectedHeaders = new LinkedHashMap<>();
        Enumeration<String> names = request.getHeaderNames();
        while (names != null && names.hasMoreElements()) {
            String name = names.nextElement();
            String lower = name.toLowerCase(Locale.ROOT);
            if ("x-pib-api-key".equals(lower)) {
                continue;
            }
            if (lower.startsWith("x-hsbc-") || lower.equals("x-channel")
                    || lower.startsWith("chnl-") || lower.equals("sami3")
                    || lower.equals("consumer-id") || lower.equals("request-correlation-id")) {
                String value = request.getHeader(name);
                selectedHeaders.put(name, lower.contains("correlation") || lower.contains("device")
                        ? masker.maskRequestId(value) : value);
            }
        }
        String requestBody = masker.maskJson(
                new String(request.getContentAsByteArray(), StandardCharsets.UTF_8));
        String responseBody = masker.maskJson(
                new String(response.getContentAsByteArray(), StandardCharsets.UTF_8));
        return String.format(Locale.ROOT,
                "{\"method\":\"%s\",\"path\":\"%s\",\"status\":%d,\"durationMs\":%d,"
                        + "\"headers\":%s,\"query\":\"%s\",\"requestBody\":\"%s\","
                        + "\"responseBody\":\"%s\",\"brc\":\"%s\",\"error\":\"%s\"}",
                request.getMethod(), request.getRequestURI(), response.getStatus(), durationMs,
                selectedHeaders, masker.maskJson(request.getQueryString() == null ? "" : request.getQueryString()),
                preview(requestBody), preview(responseBody),
                request.getAttribute("pib.brc") == null ? "" : request.getAttribute("pib.brc"),
                failure == null ? "" : failure.getClass().getSimpleName());
    }

    private String preview(String value) {
        if (value == null) {
            return "";
        }
        String escaped = value.replace("\\", "\\\\").replace("\"", "\\\"");
        return escaped.length() > MAX_BODY_PREVIEW ? escaped.substring(0, MAX_BODY_PREVIEW) : escaped;
    }
}
