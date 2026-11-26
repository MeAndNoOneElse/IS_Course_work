# STATUS — этап 3 (backend), итерация P0

Репозиторий: `D:\Projects\Study\IS\IS_Course_work\step_3`
Корень приложения: `step_3/src/main/java` (package `ru.itmo.is`)
Тесты: `step_3/src/test/java`
Артефакты конвейера: `step_3/production_artifacts/`

PROJECT_STATUS: IN_PROGRESS
PIPELINE_PHASE: 3. Test Specification (M1 Foundation)
ARCH_AUDIT: APPROVED (cycle 3 targeted, user-approved). Лично проверены C-01R (inventory 1 = rented), C-10 (overlapsDates), C-11 (spring-boot-starter-test), springdoc 3.0.0, oauth2-jose.
TEST_SCOPE: per-module (сначала shared infra + M1), чтобы сборка оставалась зелёной; тесты следующих модулей добавляются перед их реализацией.
ITERATION_SCOPE: P0 — 41 операция + `/health` (P2); P1/P2 отложены
AUTONOMY: пошагово, пауза после каждого модуля
RETRY_COUNTER: 0

## Зафиксированные решения

- `Requirements.md`: READY (82 FR; P0 = 41 + `/health`). Временные правила из §12 приняты; при отклонениях уведомляем пользователя.
- Java: target **17** (решение пользователя). Локально JDK 21 → собирать с `--release 17` (без скачивания toolchain).
- Проверка: Testcontainers PostgreSQL 16; пользователь запускает Docker Desktop.
- Shell: доступен субагентам (engineer/tester выполняют gradle/git).

## Источники истины (не переписываются)

- `docs/API_CONTRACT.md`
- `docs/openapi.yaml`
- `docs/ARCHITECTURE.md`
- `db/README.md`, `db/01_migration.sql`, `db/02_seed.sql`, `db/00_setup.sql`
- `step_2/ddl.sql`, `triggers.sql`, `function_1..5.sql`, `index.sql`, `dml.sql`

## Среда и ограничения (проверено субагентом)

- У координатора прямой `shell` запрещён, но **субагентам shell доступен** (`SHELL_STATUS: AVAILABLE`). Сборку/тесты/commit выполняет субагент.
- Git: 2.53.0. Корень репозитория — `D:\Projects\Study\IS\IS_Course_work` (не `step_3`); коммиты выполнять из корня.
- Java: Temurin 21.0.7. ⚠️ `build.gradle` задаёт toolchain 17 — локального JDK 17 нет, возможен фейл toolchain. Решение в M1: выровнять на 21 либо настроить auto-download / поставить 17 на helios. Требует решения пользователя.
- Gradle: 9.9.2 (wrapper работает).
- psql: НЕ установлен / не в PATH → проверка БД только через JDBC/Testcontainers.
- Docker: CLI 29.9.1 есть, демон не запущен → Testcontainers требует запуска Docker Desktop.
- `DB_URL / DB_USER / DB_PASSWORD / DB_SCHEMA` не заданы → нужен in-repo конфиг/дефолты для тестов.
- `git status`: изменены `step_2/dml.sql`, `step_3/src/main/resources/application.yaml`; untracked — `step_3/README.md`, `step_3/db/`, `step_3/docs/`, `step_3/production_artifacts/`.

## Модули (из `PLAYBOOK.md`, итерация P0)

| Модуль | FR | Статус | Приёмочный тест | Коммит |
|---|---|---|---|---|
| M1 Foundation | FR-SYS-1; инфраструктура для всех FR | IMPL_IN_PROGRESS | `gradlew test --tests "ru.itmo.is.m1.*" --tests "ru.itmo.is.unit.*"` | `feat(m1): foundation, security, persistence, health` |
| M2 Auth + Employees(create) | FR-AUTH-1…5, FR-EMP-1 | PENDING | `gradlew test --tests "ru.itmo.is.m2.*"` | `feat(m2): auth and employee creation` |
| M3 Catalog + Availability | FR-CAT-1/2/6, FR-AVL-1…3 | PENDING | `gradlew test --tests "ru.itmo.is.m3.*"` | `feat(m3): catalog and availability` |
| M4 Inventory | FR-INV-1…5 | PENDING | `gradlew test --tests "ru.itmo.is.m4.*"` | `feat(m4): inventory p0` |
| M5 Bookings + компенсации №1,2 | FR-BKG-1…5 | PENDING | `gradlew test --tests "ru.itmo.is.m5.*"` | `feat(m5): bookings and state compensation` |
| M6 Rents + Repairs | FR-RNT-1…5, FR-REP-1…4 | PENDING | `gradlew test --tests "ru.itmo.is.m6.*"` | `feat(m6): rents and repairs` |
| M7 Transfers + Notifications | FR-TRF-1…6, FR-NTF-1…3 | PENDING | `gradlew test --tests "ru.itmo.is.m7.*"` | `feat(m7): transfers and notifications` |
| M8 Analytics dashboard + полировка | FR-ANL-1, AC-CROSS-1…7 | PENDING | `gradlew clean build` | `feat(m8): dashboard and cross-cutting` |

## Журнал

- 2026-11-26: прочитаны все артефакты (README, db/*, API_CONTRACT, openapi, ARCHITECTURE, step_2/*). Запущены `brainstormer` (Requirements.md) и проба shell.
- 2026-11-26: проба среды завершена — shell у субагентов доступен; Java 21 / Gradle 9.9.2 OK; psql отсутствует, Docker-демон не запущен, `DB_*` не заданы.
- 2026-11-26: `brainstormer` → `Requirements.md` READY (82 FR; P0 = 41 + `/health`). Пользователь выбрал Java 17 и Testcontainers (Docker Desktop запускает сам).
- 2026-11-26: запущен `architect` → `PLAYBOOK.md` (модули P0) + последующий `arch-auditor`.
- 2026-11-26: `PLAYBOOK.md` READY (8 модулей M1…M8, 42 endpoint). Запущен `arch-auditor`; карта модулей внесена в STATUS.
- 2026-11-26: `arch-auditor` → REJECTED (9 critical, 20 minor). Критичное: seed без `available`-предмета; M4→M6; springdoc 2.8.9; OAuth2-starter; `AppProperties`; коллизия «не найден»; `PATCH` ремонта; запись `BookingExpiryJob`; `MANDATORY`+тесты. Правки отправлены architect (цикл 1/2).
- 2026-11-26: architect внёс C-01…C-09, M-01…M-20, Change log/Deviation log. Повторный аудит: 9/9 прежних critical закрыты, но REJECTED из-за 3 новых локальных: C-01R (`reset.sql`: `inventory 1` не переведён в `rented`), C-10 (`BookingSpecifications` перепутаны `dateFrom/dateTo`), C-11 (нет Mockito для `AtomicityIT`). Пользователь разрешил точечную правку (цикл 3).
- 2026-11-26: architect закрыл C-01R/C-10/C-11 и M-01R…M-14R (`Change log cycle 2`). Личная проверка подтвердила правки → `ARCH_AUDIT: APPROVED`. Запущен `test-designer` (shared Testcontainers infra + M1 tests).
- 2026-11-26: `test-designer` READY: созданы `support/PostgresSupport`, `AbstractIntegrationTest`, `ApiTestClient`, `reset.sql`, `application-test.yaml` и M1/unit-тесты. Findings: Boot 4.2 → Testcontainers 2.0.5 (иные координаты/пакеты), `TestRestTemplate` в `org.springframework.boot.resttestclient`, Jackson 3; `application.yaml` ещё не по §4.3. Запущен `engineer` на M1.

## M1 implementation report (2026-11-26)

MODULE_STATUS: IMPLEMENTED
FR: FR-SYS-1; FR-AVL-2 (forced by SeedFixtureIT, see deviations)
BUILD: compileJava=OK, bootJar=OK (is-0.0.1-SNAPSHOT.jar)
TESTS: PASSED (58/58: ru.itmo.is.m1.* + ru.itmo.is.unit.*, Testcontainers PostgreSQL 16)

DEVIATIONS:
- PlpgsqlGateway uses Session.doReturningWork (present in Hibernate 7.4.15); no JdbcTemplate fallback needed.
- Testcontainers 2.0.5 coordinates: org.testcontainers:testcontainers-junit-jupiter and testcontainers-postgresql.
- Jackson 3: write-dates-as-timestamps moved to spring.jackson.datatype.datetime.
- Test infra: AbstractIntegrationTest pins TestRestTemplate root URI to http://localhost:<port> (Boot 4.2 prepends context-path while url() already adds /api). JwtServiceTest uses (Object) cast for an AssertJ generic ambiguity. ErrorTranslatorSupport resolves PSQLState by getState() and falls back to UNKNOWN_STATE for P0001 (driver has no such constant).
- Duration mapping: custom UserType<Duration> (M-09R fallback); Hibernate INTERVAL_SECOND drops years/months, 2 years -> 730.5 days -> toDays() == 730.
- Added org.springframework.boot:spring-boot-restclient (Boot 4.2 split RestTemplateBuilder out of the test starters).
- Minimal GET /stock-summary (FR-AVL-2) implemented in M1 because SeedFixtureIT (an M1 test) calls it; PLAYBOOK assigns availability/** to M3. No other M3 endpoints were added.

COMMIT: pending