package com.hsbc.hbap.obssop.pib.postlogon.api.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateErrorResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Guards write endpoints with the server-side write API key.
 *
 * <p>Protected paths: {@code /api/create/**} (any method), {@code POST /api/scenarios/provision}
 * and {@code PUT|DELETE /api/tables/**}. The two table GET endpoints, the diagnostics GET
 * endpoint and all pre-existing read endpoints stay open. Fail-closed semantics: when the
 * configured key is empty no write request is accepted (503). When configured, missing or
 * mismatched headers receive 401. The comparison uses {@link MessageDigest#isEqual(byte[], byte[])}
 * for constant-time evaluation. Neither the key nor any derivative is logged, stored as a
 * request attribute, or echoed in responses.
 */
public class ApiKeyFilter extends OncePerRequestFilter {

    public static final String API_KEY_HEADER = "X-PIB-Api-Key";
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private static final String CREATE_PREFIX = "/api/create/";
    private static final String SCENARIOS_PREFIX = "/api/scenarios/";
    private static final String TABLES_PREFIX = "/api/tables/";
    private static final String DIAGNOSTICS_PREFIX = "/api/diagnostics/";
    private static final String PROVISION_PATH = "/api/scenarios/provision";

    private final byte[] expectedKeyBytes;

    public ApiKeyFilter(@Value("${pib.write.api-key:}") String expectedApiKey) {
        this.expectedKeyBytes = (expectedApiKey == null ? "" : expectedApiKey)
                .getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Returns true when the request targets one of the six create endpoints, accounting
     * for any servlet context path prefix. Kept for backwards compatibility with the
     * existing create-API tests and callers.
     */
    public static boolean isCreatePath(HttpServletRequest request) {
        return pathWithinApplication(request).startsWith(CREATE_PREFIX);
    }

    /**
     * Returns true for every write endpoint that requires {@code X-PIB-Api-Key}.
     * GET requests are deliberately never matched here.
     */
    public static boolean isWritePath(HttpServletRequest request) {
        String path = pathWithinApplication(request);
        if (path.startsWith(CREATE_PREFIX)) {
            return true;
        }
        String method = methodOf(request);
        if (PROVISION_PATH.equals(path)) {
            return "POST".equals(method);
        }
        return path.startsWith(TABLES_PREFIX) && ("PUT".equals(method) || "DELETE".equals(method));
    }

    /**
     * Returns true for the API families whose error bodies use {@link CreateErrorResponse}
     * (or its provision extension) rather than the logon {@code ErrorResponse} shape.
     * Shared with {@code GlobalExceptionHandler}.
     */
    public static boolean isWriteApiPath(HttpServletRequest request) {
        String path = pathWithinApplication(request);
        return path.startsWith(CREATE_PREFIX)
                || path.startsWith(SCENARIOS_PREFIX)
                || path.startsWith(TABLES_PREFIX)
                || path.startsWith(DIAGNOSTICS_PREFIX);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !isWritePath(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (expectedKeyBytes.length == 0) {
            writeJson(response, HttpStatus.SERVICE_UNAVAILABLE.value(), "WRITE_API_DISABLED",
                    "Write APIs are not enabled on this server (PIB_WRITE_API_KEY is not configured)");
            return;
        }
        String provided = request.getHeader(API_KEY_HEADER);
        byte[] providedBytes = provided == null ? new byte[0] : provided.getBytes(StandardCharsets.UTF_8);
        if (provided == null || !MessageDigest.isEqual(expectedKeyBytes, providedBytes)) {
            writeJson(response, HttpStatus.UNAUTHORIZED.value(), "UNAUTHORIZED",
                    "Invalid or missing API key");
            return;
        }
        filterChain.doFilter(request, response);
    }

    /** Strips the servlet context path so deployed reverse-proxy prefixes are handled. */
    private static String pathWithinApplication(HttpServletRequest request) {
        if (request == null) {
            return "";
        }
        String uri = request.getRequestURI();
        if (uri == null) {
            return "";
        }
        String contextPath = request.getContextPath();
        return contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)
                ? uri.substring(contextPath.length())
                : uri;
    }

    private static String methodOf(HttpServletRequest request) {
        String method = request == null ? null : request.getMethod();
        return method == null ? "" : method.toUpperCase(Locale.ROOT);
    }

    private void writeJson(HttpServletResponse response, int status, String code, String message)
            throws IOException {
        CreateErrorResponse body = new CreateErrorResponse(code, message, null, null, null);
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(Objects.requireNonNull(OBJECT_MAPPER.writeValueAsString(body)));
        response.getWriter().flush();
    }
}
