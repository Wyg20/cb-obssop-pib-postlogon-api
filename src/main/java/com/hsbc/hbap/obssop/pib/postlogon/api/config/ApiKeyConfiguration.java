package com.hsbc.hbap.obssop.pib.postlogon.api.config;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/**
 * Registers the write-API key filter immediately after the TLR logger filter.
 * The filter guards {@code /api/create/**}, {@code POST /api/scenarios/provision} and
 * {@code PUT|DELETE /api/tables/**}; the two table GETs and the diagnostics GET stay open.
 */
@Configuration
public class ApiKeyConfiguration {

    @Bean
    public ApiKeyFilter apiKeyFilter(@org.springframework.beans.factory.annotation.Value(
            "${pib.write.api-key:}") String expectedApiKey) {
        return new ApiKeyFilter(expectedApiKey);
    }

    @Bean
    public FilterRegistrationBean<ApiKeyFilter> apiKeyFilterRegistration(ApiKeyFilter filter) {
        FilterRegistrationBean<ApiKeyFilter> registration = new FilterRegistrationBean<>(filter);
        registration.addUrlPatterns("/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 20);
        registration.setName("apiKeyFilter");
        return registration;
    }
}
