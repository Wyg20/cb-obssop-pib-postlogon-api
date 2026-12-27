package com.hsbc.hbap.obssop.pib.postlogon.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * The single executable Spring Boot entry point of the PIB post-logon demo.
 * Scans the shared com.hsbc.hbap root so the domain service jar beans are injected.
 */
@SpringBootApplication(scanBasePackages = "com.hsbc.hbap")
@EnableScheduling
public class PostLogonServiceApp {

    public static void main(String[] args) {
        SpringApplication.run(PostLogonServiceApp.class, args);
    }
}
