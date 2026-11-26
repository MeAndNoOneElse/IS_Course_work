package ru.itmo.is.support;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.util.DefaultUriBuilderFactory;

import javax.sql.DataSource;

/**
 * База интеграционных тестов (PLAYBOOK §10.2, M-13).
 *
 * <p>HTTP-тесты идут через реальный сервлет-контур ({@code RANDOM_PORT} +
 * {@link TestRestTemplate} с полными путями {@code /api/...}). {@code MockMvc} не
 * используется, {@code @Transactional} на класс не ставится (D-28): ошибка pl/pgsql
 * переводит транзакцию PostgreSQL в aborted-состояние. Изоляция — {@code db/reset.sql}
 * перед каждым тестом.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@AutoConfigureTestRestTemplate
@SuppressWarnings("removal")
public abstract class AbstractIntegrationTest {

    @Autowired
    protected TestRestTemplate rest;

    @Autowired
    protected DataSource dataSource;

    @LocalServerPort
    protected int port;

    private JdbcTemplate jdbcTemplate;

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", PostgresSupport::jdbcUrl);
        registry.add("spring.datasource.username", PostgresSupport::username);
        registry.add("spring.datasource.password", PostgresSupport::password);
        // NFR-2 / §4.3: native-вызовы pl/pgsql используют search_path соединения.
        registry.add("spring.datasource.hikari.connection-init-sql", () -> "SET search_path TO public");
        registry.add("spring.jpa.properties.hibernate.default_schema", () -> "public");
    }

    @BeforeEach
    void resetDatabase() {
        rest.setUriTemplateHandler(new DefaultUriBuilderFactory("http://localhost:" + port));
        ResourceDatabasePopulator populator =
                new ResourceDatabasePopulator(new ClassPathResource("db/reset.sql"));
        populator.setSqlScriptEncoding("UTF-8");
        populator.setContinueOnError(false);
        populator.execute(dataSource);
    }

    /** Служебный JDBC для контрольных SELECT и подготовки фикстур в тестах. */
    protected JdbcTemplate jdbc() {
        if (jdbcTemplate == null) {
            jdbcTemplate = new JdbcTemplate(dataSource);
        }
        return jdbcTemplate;
    }

    /** Путь начинается с {@code '/'}; context-path {@code /api} добавляется здесь. */
    protected String url(String path) {
        return "/api" + path;
    }

    protected ApiTestClient api() {
        return new ApiTestClient(rest);
    }
}