package com.hsbc.hbap.obssop.pib.postlogon.api.config.tlr;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/** Registers the TLR logger filter only when hbsc.tlr.enabled=true. */
@Configuration
@ConditionalOnProperty(name = "hbsc.tlr.enabled", havingValue = "true", matchIfMissing = false)
public class TlrLoggingConfiguration {

    @Bean
    public TlrLoggerFilter tlrLoggerFilter(TlrProperties properties, SensitiveDataMasker masker,
                                           TlrLogBuffer buffer, TlrSplunkPublisher publisher) {
        return new TlrLoggerFilter(properties, masker, buffer, publisher);
    }

    @Bean
    public FilterRegistrationBean<TlrLoggerFilter> tlrLoggerFilterRegistration(
            TlrLoggerFilter tlrLoggerFilter) {
        FilterRegistrationBean<TlrLoggerFilter> registration = new FilterRegistrationBean<>(tlrLoggerFilter);
        registration.addUrlPatterns("/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        registration.setName("tlrLoggerFilter");
        return registration;
    }
}
