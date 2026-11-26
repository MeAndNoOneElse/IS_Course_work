package ru.itmo.is.support;

import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Singleton Testcontainers PostgreSQL 16, поднятый один раз на JVM (PLAYBOOK §10.1, D-29).
 *
 * <p>Схема накатывается <b>внутри</b> контейнера через {@code psql -f} после старта.
 * Init-скрипты {@code /docker-entrypoint-initdb.d} не используются: они гоняются
 * параллельно с wait-strategy, а хостовой {@code psql} в окружении отсутствует.
 *
 * <p>Зависимости — Testcontainers 2.0.5 из Boot BOM: артефакты
 * {@code org.testcontainers:testcontainers-postgresql} / {@code testcontainers-junit-jupiter},
 * классы остаются в пакетах {@code org.testcontainers.containers.*} и
 * {@code org.testcontainers.utility.*}. Дополнительный прогон скриптов в отдельную схему
 * ({@link #bootstrapSchema(String)}) проверяет чистый seed (§10.3.0), не трогая public.
 */
public final class PostgresSupport {

    private static final String DATABASE = "winter_rental";
    private static final String USER = "test";
    private static final String PASSWORD = "test";

    /** Контейнерный путь -> путь на хосте относительно {@code step_3/}. */
    private static final Map<String, String> SCRIPTS = new LinkedHashMap<>();

    static {
        SCRIPTS.put("10_ddl.sql", "../step_2/ddl.sql");
        SCRIPTS.put("11_triggers.sql", "../step_2/triggers.sql");
        SCRIPTS.put("12_function_1.sql", "../step_2/function_1.sql");
        SCRIPTS.put("13_function_2.sql", "../step_2/function_2.sql");
        SCRIPTS.put("14_function_3.sql", "../step_2/function_3.sql");
        SCRIPTS.put("15_function_4.sql", "../step_2/function_4.sql");
        SCRIPTS.put("16_function_5.sql", "../step_2/function_5.sql");
        SCRIPTS.put("17_index.sql", "../step_2/index.sql");
        SCRIPTS.put("18_dml.sql", "../step_2/dml.sql");
        SCRIPTS.put("20_migration.sql", "db/01_migration.sql");
        SCRIPTS.put("21_seed.sql", "db/02_seed.sql");
    }

    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16")
            .withDatabaseName(DATABASE)
            .withUsername(USER)
            .withPassword(PASSWORD);

    static {
        try {
            // Копирование возможно только ДО start(): Testcontainers применяет
            // copyToContainer в фазе containerIsStarting.
            SCRIPTS.forEach((containerName, hostRelative) -> POSTGRES.withCopyFileToContainer(
                    MountableFile.forHostPath(resolve(hostRelative).toString()),
                    "/scripts/" + containerName));

            POSTGRES.start();

            for (String containerName : SCRIPTS.keySet()) {
                execute(containerName);
            }
        } catch (RuntimeException e) {
            stopQuietly();
            throw e;
        } catch (Exception e) {
            stopQuietly();
            throw new ExceptionInInitializerError(e);
        }
    }

    private PostgresSupport() {
    }

    public static String jdbcUrl() {
        return POSTGRES.getJdbcUrl();
    }

    public static String username() {
        return POSTGRES.getUsername();
    }

    public static String password() {
        return POSTGRES.getPassword();
    }

    private static void execute(String containerName) throws IOException, InterruptedException {
        ExecResult result = POSTGRES.execInContainer(
                "psql", "-v", "ON_ERROR_STOP=1", "-U", USER,
                "-d", DATABASE, "-f", "/scripts/" + containerName);
        if (result.getExitCode() != 0) {
            throw new IllegalStateException(containerName + " failed: "
                    + result.getStderr() + result.getStdout());
        }
    }

    private static void stopQuietly() {
        try {
            POSTGRES.stop();
        } catch (RuntimeException ignored) {
            // исходное исключение важнее
        }
    }

    /**
     * Накатывает полный bootstrap (все 11 скриптов) в отдельную схему контейнера.
     *
     * <p>Нужен для проверки чистого результата {@code db/02_seed.sql} (§10.3.0): основной
     * public-схемой владеет {@code reset.sql}, поэтому чистый seed проверяется изолированно.
     * Схема пересоздаётся; вызывающий обязан удалить её через {@link #dropSchema(String)}.
     */
    public static void bootstrapSchema(String schema) {
        requireSafeSchemaName(schema);
        runSql("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
        runSql("CREATE SCHEMA " + schema);
        for (String containerName : SCRIPTS.keySet()) {
            executeInSchema(schema, containerName);
        }
    }

    /** Удаляет схему, созданную {@link #bootstrapSchema(String)}. */
    public static void dropSchema(String schema) {
        requireSafeSchemaName(schema);
        runSql("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
    }

    private static void requireSafeSchemaName(String schema) {
        if (schema == null || !schema.matches("[a-z_][a-z0-9_]*")) {
            throw new IllegalArgumentException("недопустимое имя схемы: " + schema);
        }
    }

    private static void runSql(String sql) {
        try {
            ExecResult result = POSTGRES.execInContainer(
                    "psql", "-v", "ON_ERROR_STOP=1", "-U", USER, "-d", DATABASE, "-c", sql);
            if (result.getExitCode() != 0) {
                throw new IllegalStateException("psql '" + sql + "' failed: "
                        + result.getStderr() + result.getStdout());
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("psql '" + sql + "' interrupted", exception);
        } catch (IOException exception) {
            throw new IllegalStateException("psql '" + sql + "' failed", exception);
        }
    }

    private static void executeInSchema(String schema, String containerName) {
        try {
            // PGOPTIONS действует на сессию psql: search_path задаётся до выполнения скрипта.
            ExecResult result = POSTGRES.execInContainer(
                    "env", "PGOPTIONS=-c search_path=" + schema,
                    "psql", "-v", "ON_ERROR_STOP=1", "-U", USER,
                    "-d", DATABASE, "-f", "/scripts/" + containerName);
            if (result.getExitCode() != 0) {
                throw new IllegalStateException(containerName + " failed in schema " + schema + ": "
                        + result.getStderr() + result.getStdout());
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(containerName + " interrupted in schema " + schema, exception);
        } catch (IOException exception) {
            throw new IllegalStateException(containerName + " failed in schema " + schema, exception);
        }
    }

    /**
     * Рабочий каталог Gradle-тестов — {@code step_3}. Дополнительно допускаются
     * запуск из корня репозитория и из вложенного каталога.
     */
    private static Path resolve(String relativeToStep3) {
        Path cwd = Path.of("").toAbsolutePath().normalize();
        List<Path> candidates = new ArrayList<>();
        candidates.add(cwd.resolve(relativeToStep3).normalize());
        candidates.add(cwd.resolve("..").resolve(relativeToStep3).normalize());
        candidates.add(cwd.resolve("..").resolve("..").resolve(relativeToStep3).normalize());

        String stripped = relativeToStep3.replace("../", "");
        candidates.add(cwd.resolve(stripped).normalize());
        candidates.add(cwd.resolve("step_3").resolve(stripped).normalize());

        for (Path candidate : candidates) {
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("SQL file '" + relativeToStep3
                + "' not found (run tests from step_3): tried " + candidates);
    }
}