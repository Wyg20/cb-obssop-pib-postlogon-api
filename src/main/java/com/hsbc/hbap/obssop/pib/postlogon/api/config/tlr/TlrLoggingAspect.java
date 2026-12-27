package com.hsbc.hbap.obssop.pib.postlogon.api.config.tlr;

import java.util.Arrays;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Controller-level TLR diagnostic aspect; never alters the controller result or exception. */
@Aspect
@Component
public class TlrLoggingAspect {

    private static final Logger LOGGER = LoggerFactory.getLogger(TlrLoggingAspect.class);

    private final TlrProperties properties;
    private final SensitiveDataMasker masker;

    public TlrLoggingAspect(TlrProperties properties, SensitiveDataMasker masker) {
        this.properties = properties;
        this.masker = masker;
    }

    @Around("within(@org.springframework.web.bind.annotation.RestController *)")
    public Object logController(ProceedingJoinPoint joinPoint) throws Throwable {
        if (!properties.isEnabled()) {
            return joinPoint.proceed();
        }
        long start = System.nanoTime();
        String argsSummary = Arrays.stream(joinPoint.getArgs())
                .map(arg -> masker.maskJson(String.valueOf(arg)))
                .collect(Collectors.joining("|"));
        try {
            return joinPoint.proceed();
        } finally {
            LOGGER.debug("TLR_CONTROLLER method={} durationMs={} args={}",
                    joinPoint.getSignature().toShortString(),
                    TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start),
                    argsSummary.length() > 512 ? argsSummary.substring(0, 512) : argsSummary);
        }
    }
}
