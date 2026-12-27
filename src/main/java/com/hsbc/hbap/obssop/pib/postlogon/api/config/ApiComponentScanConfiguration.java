package com.hsbc.hbap.obssop.pib.postlogon.api.config;

import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

/** Explicitly scans the shared com.hsbc.hbap root so all service jar beans are injected. */
@Configuration
@ComponentScan(basePackages = "com.hsbc.hbap")
public class ApiComponentScanConfiguration {
}
