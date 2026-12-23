package dev.diegojoel.payments.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Enables the scheduled outbox publisher.
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
