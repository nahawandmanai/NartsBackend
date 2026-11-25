package com.narts.backend.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/** Lets slow side tasks (like order e-mails) run without delaying the HTTP response. */
@Configuration
@EnableAsync
public class AsyncConfig {
}
