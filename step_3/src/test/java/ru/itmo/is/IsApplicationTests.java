package ru.itmo.is;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Smoke-тест приложения (PLAYBOOK §3.1: дефолтный {@code @SpringBootTest} заменяется тестом
 * на Testcontainers — локальная БД и переменные окружения в тестах не используются).
 */
class IsApplicationTests extends AbstractIntegrationTest {

	@Test
	void contextLoads() {
		assertThat(dataSource).isNotNull();
		assertThat(rest).isNotNull();
	}

}