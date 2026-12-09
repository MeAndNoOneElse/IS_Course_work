package ru.itmo.is.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Включает периодические задачи (компенсация №2, OQ-14). */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}