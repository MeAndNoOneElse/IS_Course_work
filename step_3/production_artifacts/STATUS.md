# STATUS — этап 3 (backend), P0+P1+P2 (полный контракт)

Репозиторий: `D:\Projects\Study\IS\IS_Course_work\step_3`
Корень приложения: `step_3/src/main/java` (package `ru.itmo.is`)
Тесты: `step_3/src/test/java`
Артефакты конвейера: `step_3/production_artifacts/`

PROJECT_STATUS: DONE (P0+P1+P2; full contract)
PIPELINE_PHASE: 5. P2 complete — final delivery
P2_STATUS: DONE (M14–M16)
TOTAL_ENDPOINTS: 82 (42 P0 + 26 P1 + 14 P2)
CONTRACT: 82/82 (openapi.yaml)
TEST_TOTAL: 566 (final clean build, 0 failed)
P2_FINAL_COMMIT: 59aa9e0
P2_AUDIT: APPROVED (targeted fix; P2-11 verified: Objects.equals/Float.compare; P2-12…P2-18 accepted)
P0P1_STATUS: DONE (68 endpoints, 510/510 selected)
P1_FINAL_COMMIT: 215e310
FINAL_DOCS: step_3/report_part_3.md; step_3/docs/CLASS_DIAGRAM.md; step_3/docs/DEMO.md
P2_SCOPE: 14 endpoints — clients (3), opponents+prices (6), repair-centers CRUD (3), forecast/refresh (1), pricing-recommendation (1)
P1_AUDIT: APPROVED (cycle 2; P1-01/P1-02 closed, 8 minor accepted)
P0_STATUS: DONE (42 endpoints, 371/371 tests)
P0_FINAL_COMMIT: e875ac2 (STATUS: 2d68f97)
P1_SCOPE: P1 (M9–M13); P2 реализован отдельно (M14–M16)
P1_AREAS: Employees admin; Catalog CRUD (spots/types/repair-centers GET); Inventory extras; Transfers remove/cancel; Notifications read-all/create; Analytics financial/inventory/reports/export/forecast/transfer-advice
ARCH_AUDIT: APPROVED (cycle 3 targeted, user-approved). Лично проверены C-01R (inventory 1 = rented), C-10 (overlapsDates), C-11 (spring-boot-starter-test), springdoc 3.0.0, oauth2-jose.
TEST_SCOPE: per-module (сначала shared infra + M1), чтобы сборка оставалась зелёной; тесты следующих модулей добавляются перед их реализацией.
TEST_DISPUTE: T-01 closed (M10 `InventoryHistoryIT` — полный порядок + tie-breaks; retest PASSED)
RETRY_COUNTER: 0
ITERATION_SCOPE: P0 — 41 операция + `/health` (P2); P1/P2 отложены
AUTONOMY: пошагово, пауза после каждого модуля

## Процессные правила (после замечания пользователя)

- **engineer**: пишет только `src/main/**` и build/config (`build.gradle`, `application*.yaml`, `db/02_seed.sql`); **не пишет и не правит тесты**, не прогоняет тесты как приёмку. Если тесты не компилируются из-за реализации — сообщает координатору.
- **test-designer**: единственный владелец `src/test/**`, тестовой инфраструктуры и `src/test/resources/**`.
- **tester**: только ревью и запуск тестов; код/тесты не правит.
- Изменения тестов, сделанные engineer в M1 (`AbstractIntegrationTest` root URI, `JwtServiceTest` cast, `ErrorTranslatorSupport`), после отчёта tester передать `test-designer` на ревью и владение (ассерты не ослаблять).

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
| M1 Foundation | FR-SYS-1 + FR-AVL-2 (early, см. deviations); инфраструктура для всех FR | **COMPLETED** (58/58 tests, commit `49bfaf1`) | `gradlew test --tests "ru.itmo.is.m1.*" --tests "ru.itmo.is.unit.*"` | `49bfaf1 feat(m1): foundation, security, persistence, health` |
| M2 Auth + Employees(create) | FR-AUTH-1…5, FR-EMP-1 | **COMPLETED** (97/97; commit `fbc106f`) | `gradlew test --tests "ru.itmo.is.m2.*"` | `fbc106f feat(m2): auth and employee creation` |
| M3 Catalog + Availability | FR-CAT-1/2/6, FR-AVL-1…3 | **COMPLETED** (119/119; commit `5c24aaf`) | `gradlew test --tests "ru.itmo.is.m3.*"` | `5c24aaf feat(m3): catalog and availability` |
| M4 Inventory | FR-INV-1…5 | **COMPLETED** (171/171; commit `0039039`) | `gradlew test --tests "ru.itmo.is.m4.*"` | `0039039 feat(m4): inventory p0` |
| M5 Bookings + компенсации №1,2 | FR-BKG-1…5 | **COMPLETED** (216/216; commit `70ad481`) | `gradlew test --tests "ru.itmo.is.m5.*"` | `70ad481 feat(m5): bookings and state compensation` |
| M6 Rents + Repairs | FR-RNT-1…5, FR-REP-1…4 | **COMPLETED** (298/298; commit `792996a`) | `gradlew test --tests "ru.itmo.is.m6.*"` | `792996a feat(m6): rents and repairs` |
| M7 Transfers + Notifications | FR-TRF-1…6, FR-NTF-1…3 | **COMPLETED** (353/353; commit `13a59e9`) | `gradlew test --tests "ru.itmo.is.m7.*"` | `13a59e9 feat(m7): transfers and notifications` |
| M8 Analytics dashboard + полировка | FR-ANL-1, AC-CROSS-1…7 | **COMPLETED** (371/371; commit `e875ac2`) | `gradlew clean build` | `e875ac2 feat(m8): dashboard and cross-cutting` |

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
- 2026-11-26: замечание пользователя: engineer не должен писать/править тесты — это роль test-designer, запуск — tester. Правило зафиксировано выше; тестовые правки M1 будут переданы test-designer.
- 2026-11-26: `tester` M1: REVIEW_STATUS=PASSED, TEST_STATUS=PASSED (58/58: m1 — 42, unit — 16; `compileJava`/`bootJar` OK; Java 17 artifact). Замечаний нет. M1 → COMPLETED.
- 2026-11-26: выявлен риск репродуктивности: `db/01_migration.sql` (и `db/00_setup.sql`, `db/03_rollback.sql`, `db/99_reset.sql`, `db/README.md`, `docs/`, `step_3/README.md`) untracked — чистый checkout не сможет поднять Testcontainers. Запрошена финализирующая книга-коммит (без `step_2/dml.sql`).
- 2026-11-26: финализирующий bookkeeping-коммит `68f0a64` (db/docs/README/STATUS). `Requirements.md`/`PLAYBOOK.md` пока untracked — добавить в финализацию M2. `step_2/dml.sql` не трогали.
- 2026-11-26: пользователь подтвердил M2. Запущен `test-designer`: тесты M2 + владение/ревью тестовых правок M1 (убрать reflection-мост `ErrorTranslatorSupport`, если классы M1 уже есть; зафиксировать root URI `AbstractIntegrationTest`). Engineer на M2 тесты не пишет и не запускает.
- 2026-11-26: `test-designer` READY: 36 тестов M2 (`m2.*`), reflection-мост удалён, добавлен `SeedBootstrapIT`; `compileTestJava` OK, регресс M1 43/43 и unit 16/16. M2-эндпоинтов пока нет (ожидаемый 404). Запущен `engineer` на M2 (только `src/main`, без тестов/прогонов/коммита).
- 2026-11-26: `engineer` M2 IMPLEMENTED: AuthController/Service, EmployeeController/Service (только POST), DTO по openapi; `compileJava`/`bootJar` OK; тесты не запускались (процесс). Отклонение: `FilterRegistrationBean<JwtFilter>` disabled (защита от двойной регистрации фильтра). Коммит ожидает tester. Запущен `tester` на M2 + регрессию.
- 2026-11-26: `tester` M2: REVIEW_STATUS=PASSED, TEST_STATUS=PASSED (97/97: m2 — 38, m1 — 43 c `SeedBootstrapIT`, unit — 16). M2 → COMPLETED. Запрошен bookkeeping-коммит (M2 main+tests, STATUS, Requirements/PLAYBOOK).
- 2026-11-26: bookkeeping-коммит M2 `fbc106f` (33 files, +5456/−201; включает `Requirements.md`/`PLAYBOOK.md`, M2 main, тесты/seed-support). `step_2/dml.sql` и `step_2/.$ER.drawio.bkp` не добавлены.
- 2026-11-26: пользователь подтвердил M3. Запущен `test-designer` на тесты Catalog + Availability (с учётом уже существующего `GET /stock-summary`).
- 2026-11-26: `test-designer` READY: `CatalogIT` (6), `AvailabilityIT` (7), `StockSummaryIT` (3), `SpotSizesIT` (6); `compileTestJava` OK. Важно: `INTERVAL '5 years'` должен давать **1825** дней (текущий `DurationIntervalUserType` 365.25 даст 1826) — engineer должен исправить. Запущен `engineer` на M3 (только main).
- 2026-11-26: `engineer` M3 IMPLEMENTED: CatalogController/Service/Mapper, Availability findAvailable/spotSizes, `DurationIntervalUserType` → 365 дней/год (2/3/5 years = 730/1095/1825); `compileJava`/`bootJar` OK; тесты не запускались. Запущен `tester` на M3 + регрессию.
- 2026-11-26: `tester` M3: REVIEW_STATUS=PASSED, TEST_STATUS=PASSED (119/119: m3 — 22, m2 — 38, m1 — 43, unit — 16). M3 → COMPLETED. Коммит M3 `5c24aaf` (15 files, +761/−10). Запущен `test-designer` на M4 (Inventory P0).
- 2026-11-26: `test-designer` M4 READY: 52 теста (`InventoryListIT` 8, `InventoryPaginationIT` 8, `InventoryEnumQueryIT` 3, `InventoryQueryCountIT` 1, `InventoryGetIT` 7, `PurchaseIT` 3, `WriteOffIT` 9, `DamageIT` 11, `InventoryScopeIT` 2), `compileTestJava` OK. Запущен `engineer` на M4 (только main).
- 2026-11-26: `engineer` M4 IMPLEMENTED: InventoryController/Service, PurchaseService, mapper/specs, DTO; `compileJava`/`bootJar` OK; тесты не запускались. Отклонения: `sort` как `List<String>` + raw-проверка `?sort=`; предвалидация purchases до первой процедуры. Запущен `tester` на M4 + регрессию.
- 2026-11-26: `tester` M4: TEST_STATUS=FAILED (167/171; 4 падения). D-01: `sort=size,desc` / `sort=wearPercent,asc` / `sort=id,asc` → 400, т.к. `@RequestParam List<String>` разбивает значение по запятой. M3/M2/M1/unit зелёные. Дефект отправлен engineer (попытка 1/3).
- 2026-11-26: `engineer` D-01 FIXED: `sort` читается через `HttpServletRequest#getParameterValues("sort")`, запятая разбирается только `SortWhitelist`; `compileJava`/`bootJar` OK. Запущен `tester` на retest M4 + регрессию.
- 2026-11-26: `tester` M4 retest: REVIEW_STATUS=PASSED, TEST_STATUS=PASSED (171/171: m4 — 52, m3 — 22, m2 — 38, m1 — 43, unit — 16). D-01 закрыт; `InventoryQueryCountIT` (size 5 == size 20, ≤7) зелёный. M4 → COMPLETED. Коммит M4 `0039039` (24 files, +1821/−6). Запущен `test-designer` на M5 (Bookings P0 + компенсации).
- 2026-11-26: `engineer` M5 IMPLEMENTED: BookingController/Service/Mapper/Specifications, `BookingStateRecalculator`, `BookingExpiryJob` (bean `bookingExpiryJob`, `expireBooked()`); `compileJava`/`bootJar` OK; тесты не запускались. Отклонения: `currentTimestamp().as(LocalDateTime.class)` в `statusIs`; `rented` разрешён, `in_transfer` не запрещён (строго §9/M5); batch-подгрузки, ориентир SQL ~10. Запущен `tester` на M5 + регрессию.
- 2026-11-26: `tester` M5: REVIEW_STATUS=PASSED, TEST_STATUS=PASSED (216/216: m5 — 45, m4 — 52, m3 — 22, m2 — 38, m1 — 43, unit — 16). Компенсации №1/№2, `BookingExpiryJob`, `dateFrom`/`dateTo`, `rented`-кейс и AC-CROSS-7 подтверждены. M5 → COMPLETED. Запрошен коммит M5.
- 2026-11-26: `engineer` M6 IMPLEMENTED: RentController/Service/Mapper/DTO, RepairController/Service/Mapper/Specifications, presence-aware `RepairUpdateRequest`; `compileJava`/`bootJar` OK; тесты не запускались. Отклонения: `RentRepository.search` без `Sort` (сортировка в native-query); `RentResponse.spotId` из `Rent.SpotID`; `refresh` после return; `complete` через `DbClock`; presence-aware PATCH. Запущен `tester` на M6 + регрессию.
- 2026-11-26: пользователь попросил продолжить. `build/test-results` пуст — M6 verification ещё идёт, M6 не финализирован. Параллельно запущен `test-designer` на M7 (Transfers + Notifications) с запретом Gradle, чтобы не мешать прогону M6.
- 2026-11-26: артефакты Gradle показывают завершённый прогон M1–M6/unit: **298/298 passed, 0 failed, 0 skipped** (~1m04s), `build/reports/tests/test/index.html` 100%. M7-результатов нет.
- 2026-11-26: коммит M6 `792996a` (39 files, +3850/−4) — включил main/tests M6 и ранее untracked M7-тесты (12 файлов). Запущена компиляция M7-тестов (`compileTestJava`).
- 2026-11-26: `test-designer` M7 COMPILE OK: `compileTestJava` зелёный, 12 классов M7 (55 тестов), M1–M6 не тронуты. Запущен `engineer` на M7 (только main).
- 2026-11-26: `engineer` M7 IMPLEMENTED: TransferController/Service/Mapper/DTO, NotificationController/Service/Mapper/DTO; `compileJava`/`bootJar` OK; тесты не запускались. Отклонения: предвалидация упаковки до создания Transfer (полный откат); статус через JPA + `saveAndFlush`; пакетные подгрузки; `@JsonProperty("isRead")`. Запущен `tester` на M7 + регрессию.
- 2026-11-27: `tester` M7: REVIEW_STATUS=PASSED, TEST_STATUS=PASSED (353/353: m7 — 55, m6 — 82, m5 — 45, m4 — 52, m3 — 22, m2 — 38, m1 — 43, unit — 16). Триггеры `trg_package_add_item`/`trg_transfer_status_change`, откат, видимость sender/recipient, уведомления и N+1 ≤10 подтверждены. M7 → COMPLETED. Запрошен коммит M7 main+STATUS.
- 2026-11-27: коммит M7 `13a59e9` (13 files, +729/−4; M7 main + STATUS; M7-тесты уже были в `792996a`). Запущен `test-designer` на M8 (Dashboard + ProblemDetails + Atomicity).
- 2026-11-27: `engineer` M8 IMPLEMENTED: AnalyticsRepository (12 native aggregates), DashboardResponse/Service/Controller; `GlobalExceptionHandler` + NoHandlerFound→404; `compileJava`/`bootJar` OK; тесты не запускались. Отклонения: `DbClock.now()` всегда для `today`; utilization BigDecimal scale 2; `transfersCount` без даты; 405/415 уже были; `PurchaseService` не менялся (транзакция+gateway REQUIRED). Запущен `tester` на M8 + полный регресс и `clean build`.
- 2026-11-27: `tester` M8: REVIEW_STATUS=PASSED, TEST_STATUS=PASSED; `clean build` — **371/371 passed, 0 failed, 0 skipped**, jar 64.19 MB (Java 17). Dashboard D-ANL, 405/415, Atomicity (spy, откат), CORS, пагинация, даты, enum — зелёные; регресс M1–M7/unit без падений. M8 → COMPLETED. **P0 iteration DONE.** Запрошен финальный коммит M8.
- 2026-11-27: итог P0: 8 модулей, 42 endpoint, 371 тест, `feat`-коммиты M1…M8. Осталось P1/P2 (employees admin, clients, catalog CRUD, inventory extras, transfer remove/cancel, analytics financial/inventory/reports/export/forecast/advice/pricing, notifications read-all/create) + гигиена (`step_2/dml.sql` комментарий, `.bkp`).
- 2026-11-27: `test-designer` M8 READY: 17 тестов (`DashboardIT` 6, `ProblemDetailsIT` 8, `AtomicityIT` 2, `DashboardQueryCountIT` 1), `compileTestJava` OK. Акценты: D-ANL формулы, 405/415 с фактическим status, `errors[]` только 400, атомарность через spy gateway, dashboard без N+1. Запущен `engineer` на M8 (только main).
- 2026-11-27: заметки M8: M7 query-count бюджеты (transfers ≈7, notifications ≈3) не расширять; `TransferService.create` 409 при повторе упаковки предмета (учитывать в демо); `deliver` — только JPA-статус; `NotificationRow`-алиасы не ломать; P1 не добавлять; OI-11/`@Min/@Max`/`principal.email()`/`FilterRegistrationBean` — те же правила.
- 2026-11-26: `tester` M6: REVIEW_STATUS=PASSED, TEST_STATUS=PASSED (298/298). Все P0 rent/repair проверки, presence-aware PATCH, компенсации, N+1 ≤12 зелёные. M6 → COMPLETED. Запрошен коммит M6. Тестовые пробелы (не дефекты): `RentIssueIT` не покрывает `spotId`-404/booked-без-брони/rented-выдачу; `RentListIT` — `clientId`-фильтр; `RepairUpdateIT` — валидную установку `repairCenterId`; `RepairCompleteIT` — завершение из `IN_PROGRESS`.
- 2026-11-26: `test-designer` M7 READY: 55 тестов (`TransferCreateIT` 8, `TransferItemsIT` 9, `TransferFlowIT` 7, `TransferListIT` 6, `TransferGetIT` 4, `TransferAccessIT` 2, `TransferPaginationIT` 3, `TransferEnumQueryIT` 3, `TransferQueryCountIT` 1, `NotificationIT` 9, `NotificationScopeIT` 2, `NotificationQueryCountIT` 1). Gradle не запускался; javac-синтаксис чистый. Компиляцию выполнить после завершения M6-прогона.
- 2026-11-26: `test-designer` M6 READY: 82 теста (`RentIssueIT` 10, `RentListIT` 7, `RentMyIT` 5, `RentGetIT` 6, `RentReturnIT` 9, `RepairListIT` 8, `RepairGetIT` 5, `RepairUpdateIT` 13, `RepairCompleteIT` 7, `RentPaginationIT` 2, `RepairPaginationIT` 2, `RentEnumQueryIT` 3, `RepairEnumQueryIT` 3, `RentQueryCountIT` 1, `RepairQueryCountIT` 1), `compileTestJava` OK. Запущен `engineer` на M6 (только main).
- 2026-11-26: заметки M6+: `BookingQueryCountIT` на верхней границе ≤10 — новые SQL-подгрузки только пакетно; `status` в SQL и отображение по `DbClock` могут кратковременно расходиться; добавить прямой тест «бронь на rented разрешена»; OI-11 для `RentStateApi`/`RequestStatusApi`; `@Min/@Max` сохранять; `principal.email()`=null.
- 2026-11-26: `test-designer` M5 READY: 45 тестов (`BookingCreateIT` 9, `BookingMyIT` 5, `BookingGetIT` 8, `BookingCancelIT` 8, `BookingListIT` 9, `BookingExpiryJobIT` 2, `BookingQueryCountIT` 1, `BookingEnumQueryIT` 3), `compileTestJava` OK. Важно: `rented` можно бронировать (не 409); `BookingExpiryJob` — bean `bookingExpiryJob`, метод `expireBooked()`. Запущен `engineer` на M5 (только main).
- 2026-11-26: заметки M5+: не возвращать `@RequestParam List<String> sort`; tie-break `size` в тесте — потенциальная флейки; purchase rollback второй процедуры — в M8 `AtomicityIT`; OI-11 (enum query) для `BookingStatusApi`; `@Min/@Max` на page/size сохранять; `principal.email()`=null; springdoc может не показывать raw `sort` — при финальной полировке добавить `@Parameter`. Заметки для M4+: валидация `page/size` (`@Min/@Max`), OI-11 (UPPERCASE enum в query → ConverterFactory), `HttpMessageNotReadableException` → `field=body`, `FilterRegistrationBean`-паттерн, `principal.email()`=null, `sizes` — все состояния (не переиспользовать как «доступные»), `SeedBootstrapIT` — последовательно, `Client.Email` — гонка регистраций.
- 2026-11-26: заметки tester для M3+: (1) `PaginationSupport` не валидирует `page/size` — `@Min/@Max` на контроллерах M4+; (2) enum из query (OI-11) проверить в M4; (3) `HttpMessageNotReadableException` → `field=body`; (4) `FilterRegistrationBean`-паттерн сохранять для новых `Filter`; (5) `principal.email()` = `null` — не использовать; (6) `Client.Email` уникален регистрозависимо — гонка регистраций (OQ-1); (7) `SeedBootstrapIT` — только последовательный запуск; (8) M2-тестов фактически 38.
- 2026-11-26: заметки tester для M2+: (1) `PaginationSupport` не валидирует `page/size` — `@Min(0) @Max(100)` ставить на контроллерах; (2) `SecuritySmokeIT` пока без 403 — добавить при появлении role-protected endpoint; (3) `DurationIntervalUserType` 365.25/30 сут — сравнивать `toDays()`, не `Duration.ofDays`; (4) `PlpgsqlExceptionTranslator` матчит по сообщению без SQLState — учитывать при новых ошибках; (5) `SeedFixtureIT` проверяет `reset.sql`, а не чистый `02_seed.sql` — при желании добавить `SeedBootstrapIT`; (6) `step_2/dml.sql` имеет незакоммиченную правку-комментарий — откатить перед финальной сдачей. Отклонения: ранний `GET /stock-summary` (FR-AVL-2) ради `SeedFixtureIT`; Jackson 3 datetime property; Testcontainers 2.0.5; `TestRestTemplate` root URI; `DurationIntervalUserType` (365.25 дней/год → 730); `PSQLState` fallback; `PlpgsqlGateway` на `doReturningWork`. Запущен `tester` на приёмку M1.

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

---

## Итог P0 (закрыто)

- **Модули:** M1 Foundation → M2 Auth/Employees → M3 Catalog/Availability → M4 Inventory → M5 Bookings → M6 Rents/Repairs → M7 Transfers/Notifications → M8 Dashboard/AC-CROSS. Все 8 — `COMPLETED`.
- **Объём:** 42 P0 endpoint (41 + `/health`), **371 тест**, финальный `clean build` зелёный, исполняемый jar (Java 17).
- **Финальный коммит:** `e875ac2`. История: `49bfaf1` → `fbc106f` → `5c24aaf` → `0039039` → `70ad481` → `792996a` → `13a59e9` → `e875ac2` (+ `68f0a64` — db/docs).
- **Обязательная хранимка:** 5 pl/pgsql-функций/процедур и 4 триггера используются по контракту; компенсации §6.3 — в сервисах; `PlpgsqlGateway` на том же соединении/транзакции.
- **Как запускать:** схема `db/00_setup.sql` (или `01_migration.sql` + `02_seed.sql`); env `DB_URL`, `DB_USER`, `DB_PASSWORD`, `DB_SCHEMA`, `JWT_SECRET`, `CORS_ALLOWED_ORIGINS`, `PORT`; `.\gradlew.bat bootRun`; Swagger `/api/swagger-ui/index.html`; демо-пароль `Password1!`.
- **Проверка:** `.\gradlew.bat clean build` (Testcontainers PostgreSQL 16); по модулям — `.\gradlew.bat test --tests "ru.itmo.is.mN.*"` (+ `ru.itmo.is.unit.*`).
- **Осталось (P1/P2):** employees admin (list/get/patch/delete/reset), clients, catalog CRUD (spots/types/repair-centers/opponents), inventory history/pricing/attention/recommendation, transfer remove/cancel, analytics financial/inventory/reports/export/forecast/transfer-advice/pricing, notifications read-all/create.
- **Допущения:** D-ANL-формулы dashboard (OQ-3), `ddl-auto=none`, 365-дневный `DurationIntervalUserType`, `transfersCount` без даты, `TransferService.create` → 409 при повторной упаковке, OI-11 (lowercase enum → 400). Гигиена перед сдачей: откатить комментарий в `step_2/dml.sql`, убрать `step_2/.$ER.drawio.bkp`.

---

## P1 iteration (в работе)

- Пользователь запустил P1. Роли: `architect` (append P1 modules) → `arch-auditor` → `test-designer` → `engineer` (только main) → `tester`.
- **P1 scope:** Employees admin; Catalog CRUD (spots/types/repair-centers GET); Inventory extras; Transfers remove/cancel; Notifications read-all/create; Analytics financial/inventory/reports/export/forecast/transfer-advice.
- **P2 исключён:** clients, opponents, repair-centers CRUD, forecast/refresh, pricing-recommendation.

### P1 modules (из PLAYBOOK §15; аудит в процессе)

| Модуль | FR | Статус |
|---|---|---|
| M9 Employees admin + Catalog CRUD | FR-EMP-2…6, FR-CAT-3/4/5/7/8/9/10 | **COMPLETED** (427/427; commit `25326ac`) |
| M10 Inventory extras | FR-INV-6…9 | **COMPLETED** (453/453; commit `5d5361a`) |
| M11 Transfers remove/cancel + Notifications read-all/create | FR-TRF-7/8, FR-NTF-4/5 | **COMPLETED** (475/475; commit `0f88d03`) |
| M12 Analytics financial/inventory/reports/export | FR-ANL-2/3/4/5 | **COMPLETED** (497/497; commit `a9e9417`) |
| M13 Analytics forecast/transfer-advice + `DemandForecast` | FR-ANL-6/7 | **COMPLETED** (510/510 final clean build; commit `215e310`) |

- P1-архитектор добавил: §13.1 чек-лист, §14 контракты, §15 модули, §16 тест-план, §17 Open Issues (OI-P1-1…14).
- 2026-12-06: `arch-auditor` P1 → REJECTED (2 critical, 10 minor). Critical: P0 scope-тесты фиксируют отсутствие P1 (`CatalogIT`, `InventoryScopeIT`, `NotificationScopeIT`); `ErrorMappingTest.hasSize(15)` vs новый `ENTITY_IN_USE`. Правки плана отправлены architect; тестовую миграцию выполнит test-designer.
- 2026-12-06: architect внёс P1-01…P1-12: §16.4–§16.6 (P0 test migration, `P2ScopeIT`, `ErrorMappingTest` → 16), M10 query-count (history ≤6, attention ≤5), `@Validated`/`@Valid`, no-arg `Pricing`/`InStock`, фикстуры, `DemandForecast` mapping, POI plan B, `condition=null→GOOD`, `EntityManager.refresh` для notifications. Запущен повторный аудит.
- 2026-12-06: `arch-auditor` P1 повторно → **APPROVED** (P1-01/P1-02 closed; 8 minor P1-13…P1-20 — уточнения тест-фикстур). Запущен `test-designer` на M9: тесты Employees/Catalog + миграция P0 scope-тестов (`CatalogIT`/`InventoryScopeIT`/`NotificationScopeIT`) + `P2ScopeIT` + `ErrorMappingTest`→16. Владелец тестов — test-designer; engineer main не трогает.
- 2026-12-06: `engineer` M9 IMPLEMENTED: Employees admin, Catalog CRUD, `GET /repair-centers`, `ENTITY_IN_USE(409)`, presence-aware `EmployeeUpdateRequest`, `SortParameters`; `compileJava`/`bootJar` OK; тесты не запускались. Запущен `tester` на M9 + `scope.*` + регресс P0.
- 2026-12-06: `tester` M9: TEST_STATUS=PASSED (427/427: m9=59, scope=2, M8=17, M7=53, M6=82, M5=45, M4=50, M3=22, M2=38, M1=43, unit=16), REVIEW_STATUS=DEFECTS (D-01/D-02: английские пользовательские сообщения в EmployeeService/CatalogService и P1-валидациях, нарушение §0.4). Дефекты отправлены engineer (попытка 1/3); тесты не менялись.
- 2026-12-06: `engineer` D-01/D-02 FIXED: P0-сообщения восстановлены, P1-сообщения и validation `message` переведены на русский; логика/коды/статусы/`field` не менялись; `compileJava`/`bootJar` OK. Запущен `tester` на retest M9 + `scope.*` + регресс.
- 2026-12-06: `tester` M9 retest: REVIEW_STATUS=PASSED, TEST_STATUS=PASSED (427/427; m9=59, scope=2, M8=17, M7=53, M6=82, M5=45, M4=50, M3=22, M2=38, M1=43, unit=16). D-01/D-02 закрыты. M9 → COMPLETED. Запрошен коммит M9. Заметки M10+: сохранять `P2ScopeIT`/не добавлять P2; тестовые пробелы M9 (Pricing-блокировка spot, Purchase.TypeID, sort=position) — по желанию; OI-11/`principal.email()`/`FilterRegistrationBean`/`@Min/@Max` — сохранять.
- 2026-12-06: коммит M9 `25326ac` (40 files, +2995/−146). Запущен `test-designer` на M10 (history/pricing/attention/repair-recommendation) с фикстурами P1-13 и query-count (history ≤6, attention ≤5, recommendation ≤6).
- 2026-12-06: `engineer` M10 IMPLEMENTED: InventoryHistoryService/InsightsService/ExtrasMapper, history/pricing/attention/recommendation, `PlacementHeaderRow`, DTO; `compileJava`/`bootJar` OK; тесты не запускались. Замечание: возможный противоречивый ассерт в `InventoryHistoryIT` (REPAIR/RENT) — проверит tester. Запущен `tester` на M10 + `scope.*` + регресс.
- 2026-12-06: `tester` M10: REVIEW_STATUS=PASSED (код соответствует PLAYBOOK), TEST_STATUS=TEST_DISPUTE T-01 (`InventoryHistoryIT` строки 51–54 взаимоисключающие: `types[0]=="REPAIR"` и `indexOf("RENT") < indexOf("REPAIR")`). Фактически 452/453; код history сортирует `date desc,type asc,referenceId desc` по §14.5. Тест передан `test-designer`; main не меняем.
- 2026-12-06: `test-designer` T-01 FIXED: `InventoryHistoryIT` → `containsExactly("REPAIR","RENT","PURCHASE","WRITE_OFF")` + `date desc`/`type asc`/`refId desc` tie-breaks; остальные ассерты сохранены; `compileTestJava` OK. Запущен `tester` на retest M10 + `scope.*` + регресс.
- 2026-12-06: `tester` M10 retest: REVIEW_STATUS=PASSED, TEST_STATUS=PASSED (453/453: m10=26, m9=59, scope=2, M8=17, M7=53, M6=82, M5=45, M4=50, M3=22, M2=38, M1=43, unit=16). T-01 закрыт. M10 → COMPLETED. Коммит M10 `5d5361a` (22 files, +1344/−8). Запущен `test-designer` на M11.
- 2026-12-06: `engineer` M11 IMPLEMENTED: Transfer remove/cancel (компенсации InStock/available, Package-история), Notification read-all (bulk update) и create (AddressTo, refresh createdAt); `NotificationService` + EmployeeRepository; `compileJava`/`bootJar` OK; тесты не запускались. Запущен `tester` на M11 + `scope.*` + регресс.
- 2026-12-06: `tester` M11: REVIEW_STATUS=PASSED, TEST_STATUS=PASSED (475/475: m11=22, m10=26, m9=59, scope=2, M8=17, M7=53, M6=82, M5=45, M4=50, M3=22, M2=38, M1=43, unit=16). Remove/cancel компенсации, read-all/create, `P2ScopeIT` зелёные. M11 → COMPLETED. Коммит M11 `0f88d03` (13 files, +796/−7). Запущен `test-designer` на M12 (financial/inventory/reports/export).
- 2026-12-06: `engineer` M12 IMPLEMENTED: AnalyticsService/ReportService, financial/inventory/reports/export, CSV/XLSX writers, DTO, `ReportTypeApi`/`ExportFormatApi`; POI `5.4.1` resolved; CORS `Content-Disposition`; `compileJava`/`bootJar` OK; тесты не запускались. Запущен `tester` на M12 + `scope.*` + регресс.
- 2026-12-06: `tester` M12: REVIEW_STATUS=PASSED, TEST_STATUS=PASSED (497/497: m12=22, m11=22, m10=26, m9=59, scope=2, M8=17, M7=53, M6=82, M5=45, M4=50, M3=22, M2=38, M1=43, unit=16). Financial/inventory/reports/export (CSV+XLSX POI), query-count, `P2ScopeIT` зелёные. M12 → COMPLETED. Коммит M12 `a9e9417` (23 files, +1353/−12). Запущен `test-designer` на M13 (forecast/transfer-advice).
- 2026-12-06: `engineer` M13 IMPLEMENTED: DemandForecast/DemandForecastId/Repository, ForecastService/TransferAdviceService, ForecastItem/TransferAdvice DTO, `AnalyticsRepository` aggregates; `compileJava`/`bootJar` OK; тесты не запускались. Query: forecast 4, advice 5. Запущен `tester` на M13 + `scope.*` + регресс.
- 2026-12-06: `tester` M13: REVIEW_STATUS=PASSED, TEST_STATUS=PASSED (509/509: m13=12, m12=22, m11=22, m10=26, m9=59, scope=2, M8=17, M7=53, M6=82, M5=45, M4=50, M3=22, M2=38, M1=43, unit=16). M13 → COMPLETED; **P1 (M9–M13) готов**. Запрошен коммит M13 + финальный `clean build`.
- 2026-12-06: `test-designer` M13 READY: 12 тестов (`AnalyticsForecastIT` 5, `AnalyticsTransferAdviceIT` 6, `AnalyticsM13QueryCountIT` 1), `compileTestJava` OK. Акценты: 15 forecast-строк, demandLevel относительно max, horizonDays 1..30, surplus/deficit, economics null, P2Scope. Запущен `engineer` на M13 (только main).
- 2026-12-06: `test-designer` M12 READY: 22 теста (`AnalyticsFinancialIT` 5, `AnalyticsInventoryIT` 5, `AnalyticsReportsIT` 4, `AnalyticsExportIT` 7, `AnalyticsQueryCountIT` 1), `compileTestJava` OK. XLSX читается JDK ZIP/XML (POI тесту не нужен); CSV/Content-Disposition/TOTAL/экранирование проверяются. Запущен `engineer` на M12 (только main).
- 2026-12-06: `test-designer` M11 READY: 22 теста (`TransferRemoveItemIT` 6, `TransferCancelIT` 6, `NotificationReadAllIT` 5, `NotificationCreateIT` 5), `compileTestJava` OK. Запущен `engineer` на M11 (только main). M11+: не добавлять подгрузок в history/attention/recommendation; сохранять `P2ScopeIT`/не добавлять P2; тестовые пробелы M9 (Pricing-блокировка spot, Purchase.TypeID, sort=position) — по желанию; OI-11/`principal.email()`/`FilterRegistrationBean`.
- 2026-12-06: `test-designer` M10 READY: 26 тестов (`InventoryHistoryIT` 7, `InventoryPricingIT` 6, `InventoryAttentionIT` 4, `InventoryRecommendationIT` 8, `InventoryExtrasQueryCountIT` 1), `compileTestJava` OK. Акценты: 4 источника истории, upsert Pricing, attention reason-order, 5 правил recommendation, condition=null→GOOD, query-count с +1 JwtFilter. Запущен `engineer` на M10 (только main).
- 2026-12-06: `test-designer` M9 READY: 61 тест (`EmployeeList/Get/Update/Delete/ResetPassword`, `SpotCrud`, `InventoryTypeCrud`, `RepairCenterList`, `EmployeeQueryCount`) + `P2ScopeIT`; миграция P0 scope-тестов выполнена; `reset.sql` дополнен forecast-строками. `compileTestJava` падает только на `ErrorCode.ENTITY_IN_USE` (ожидаемо, TDD). Запущен `engineer` на M9 (только main).
- P2 исключён; заглушек нет.

---

## Итог P1 (закрыто)

- **Модули P1:** M9 Employees admin + Catalog CRUD; M10 Inventory extras; M11 Transfers remove/cancel + Notifications read-all/create; M12 Analytics financial/inventory/reports/export; M13 Analytics forecast/transfer-advice + `DemandForecast`. Все — `COMPLETED`.
- **Объём:** 26 P1 endpoint; вместе с P0 — 68 endpoint. **510 тестов**, финальный `clean build` зелёный, bootJar ~78.85 MB (POI).
- **Коммиты P1:** `25326ac` (M9) → `5d5361a` (M10) → `0f88d03` (M11) → `a9e9417` (M12) → `215e310` (M13).
- **P2 осталось (14 endpoint):** clients (3), opponents + prices (6), repair-centers CRUD (3), `forecast/refresh` (1), `pricing-recommendation` (1). Не реализованы; `P2ScopeIT` подтверждает отсутствие (404/405).
- **Как проверять:** `.\gradlew.bat clean build` (510 тестов, Testcontainers); Swagger `/api/swagger-ui/index.html`; демо-пароль `Password1!`.
- **P1-риски/допущения:** `ENTITY_IN_USE(409)` (OI-P1-1); гонка precheck/FK может дать 500 (OI-P1-2); M10/M13 query-бюджеты на верхней границе (DbClock/JwtFilter); POI `5.4.1`; P2Scope не должен начать проверять P1-маршруты.
- **Тестовые пробелы (не дефекты):** `SpotCrudIT` не изолирует Pricing-блокировку, `InventoryTypeCrudIT` — Purchase.TypeID, `EmployeeListIT sort=position` — только размер; нет отдельного `DemandForecastMappingIT`, null-пути `amount` и мульти-строчного advice.
- **Техдолг:** комментарная правка `step_2/dml.sql`, `step_2/.$ER.drawio.bkp`, deprecation `TestRestTemplate`/`UserType`; OI-11/`PaginationSupport`/`principal.email()`/`FilterRegistrationBean` — сохранять.

### Финальная сдача

- Подготовлены `report_part_3.md`, `docs/CLASS_DIAGRAM.md`, `docs/DEMO.md`.
- Гигиена: `step_2/dml.sql` откачен, `step_2/.$ER.drawio.bkp` удалён; рабочее дерево чистое.
- `.docx` не генерировался: `pandoc`/`python-docx` в окружении отсутствуют; Markdown открывается в Word/Typora и сохраняется как `.docx`.
- Финальный docs-commit/push выполняется после переноса файлов в `step_3/`.
- 2026-12-06: финальная сдача P0+P1 завершена (`9f3491b`, push OK); staging-копии удалены, рабочее дерево чистое.
- 2026-12-06: пользователь запустил P2 («весь бек готов»). Роли: `architect` → `arch-auditor` → `test-designer` → `engineer` (только main) → `tester`. P2ScopeIT должен быть выведен/заменён, иначе P2 сломает `clean build`.
- 2026-12-06: `architect` P2 READY: M14–M16, 14 endpoint, §13.2/§19–§22, новые `Opponent`/`OpponentPrice` + repos, формулы ClientHistory/refresh/pricing, `P2ScopeIT` → `UnknownRoutesIT`. OI-P2-1…11. Запущен `arch-auditor` на P2.
- 2026-12-06: `arch-auditor` P2 → **REJECTED** (P2-01 critical: нет метода/владельца `demandHistory` для forecast refresh; P2-02…P2-10 minor: size-фильтр inventoryReport, стиль проекций, `@Valid` на списке цен, `scope.*` в приёмке, точные фикстуры, /4, 404 base vs spot, query-count reset). Правки отправлены architect; main не меняем.
- 2026-12-06: architect P2-01…P2-10 FIXED: `AnalyticsRepository.demandHistory` (interface-projection), size-фильтр inventoryReport, interface-projections, `@Valid List<@Valid …>`, `scope.*` только M14, точные ClientHistory/ForecastRefresh фикстуры, `/4` как приближение, 404 base, query-count без DbClock. Запущен повторный P2-аудит.
- 2026-12-06: `arch-auditor` P2 повторно → **REJECTED** (остался 1 critical P2-11: `getSize() == size` для `Float` → нужно `Objects.equals`/`Float.compare`; 7 minor P2-12…P2-18). Архитектура не пересматривается; ожидается решение пользователя (лимит 2 циклов аудита).
- 2026-12-06: пользователь разрешил точечную правку P2-11…P2-18 без нового полного аудита. Отправлено architect; после ответа координатор лично проверяет P2-11 и запускает M14.
- 2026-12-06: architect P2-11…P2-18 FIXED; лично проверено: `Objects.equals`/`Float.compare` для size, `==` по ссылке запрещён; методика query-count, `@Positive size`, единый `now`, 404 detail, точные фикстуры, `[null]` prices, quoted aliases. `P2_AUDIT: APPROVED`. Запущен `test-designer` на M14 + `UnknownRoutesIT`.
- 2026-12-06: `engineer` M14 IMPLEMENTED: ClientController/Service/Mapper/HistoryRepository, Opponent/OpponentPrice entities/repos/service/controller/DTO; `compileJava`/`bootJar` OK; тесты не запускались. Запущен `tester` на M14 + `scope.*` + регресс.
- 2026-12-06: `tester` M14: TEST_STATUS=FAILED (535/537). D-01: `GET /clients?page=1&size=2` → 500 `lower(bytea)` (nullable `search` + offset); T-01: `m3/CatalogIT.p2CatalogOperationsAreNotImplemented` ещё требует 404 на `/opponents`, а M14 его реализовал. D-01 → engineer (main), T-01 → test-designer (тест), параллельно.
- 2026-12-06: `test-designer` T-01 FIXED: удалён устаревший `p2CatalogOperationsAreNotImplemented` (и helper/import); P0-проверки каталога сохранены; `compileTestJava` OK. D-01 у engineer в работе.
- 2026-12-06: `engineer` D-01 FIXED: blank/null search → `findAllPage`+`count()` без `lower(...)`; непустой search → `search/countSearch`; page/size/`id asc`/`ClientResponse` сохранены; `compileJava`/`bootJar` OK. Запущен `tester` на retest M14 + `scope.*` + регресс.
- 2026-12-06: `tester` M14 retest: REVIEW_STATUS=PASSED, TEST_STATUS=PASSED (536/536: m14=27, scope=3, M13=12, M12=22, M11=22, M10=26, M9=59, M8=17, M7=53, M6=82, M5=45, M4=50, M3=21, M2=38, M1=43, unit=16). D-01/T-01 закрыты. M14 → COMPLETED. Коммит M14 `2be8315` (30 files, +2163/−122). Запущен `test-designer` на M15.
- 2026-12-06: `engineer` M15 IMPLEMENTED: `RepairCenterRequest`, CatalogController/Service POST/PATCH/DELETE, `RepairRequestRepository.existsByRepairCenterId`; `compileJava`/`bootJar` OK; тесты не запускались. Запущен `tester` на M15 + `scope.*` + регресс.
- 2026-12-06: `tester` M15: REVIEW_STATUS=PASSED, TEST_STATUS=PASSED (550/550: m15=14, scope=3, M14=27, M13=12, M12=22, M11=22, M10=26, M9=59, M8=17, M7=53, M6=82, M5=45, M4=50, M3=21, M2=38, M1=43, unit=16). M15 → COMPLETED. Коммит M15 `7f6d9bb` + push. M16: файлы тестов созданы (`ForecastRefreshIT`, `PricingRecommendationIT`, `AnalyticsP2QueryCountIT`); запущен engineer (только main), отчёт test-designer ожидается.
- 2026-12-06: `engineer` M16 IMPLEMENTED: ForecastRefreshService/PricingRecommendationService, `PricingRecommendationResponse`, `DemandHistoryRow`/`PriceStatsRow`, `AnalyticsRepository.demandHistory/sumForecastCurrent`, `DemandForecastRepository.deleteFromDate`, `PricingRepository.priceStats`, `OpponentPriceRepository.averageAmount`; `compileJava`/`bootJar` OK; тесты не запускались. Запущен `tester` на M16 + `scope.*` + регресс.
- 2026-12-06: `tester` M16: REVIEW_STATUS=PASSED, TEST_STATUS=PASSED (565/565: m16=15, scope=3, M15=14, M14=27, M13=12, M12=22, M11=22, M10=26, M9=59, M8=17, M7=53, M6=82, M5=45, M4=50, M3=21, M2=38, M1=43, unit=16). Refresh/recommendation, два 404, size-by-value, query ≤6 зелёные. M16 → COMPLETED; **P2 code complete**. Коммит M16 `59aa9e0` + push.
- 2026-12-06: **финальный `clean build`: 566/566 passed, 0 failed/skipped**, jar 78.88 MB (POI). 82 endpoint подтверждены (41 GET + 26 POST + 7 DELETE + 6 PATCH + 2 PUT) = 82 operations в openapi. `UnknownRoutesIT` 3/3, `P2ScopeIT` отсутствует. **P0+P1+P2 DONE.**
- 2026-12-06: `report_part_3.md` обновлён до 82 endpoint/566 тестов/P2 complete; добавлены P2-разделы в `CLASS_DIAGRAM.md` (Client/Opponent/Pricing) и `DEMO.md`. Финальный docs-commit/push выполняется.

### Итог P2 (закрыто)

- **M14:** clients (3), opponents + prices (6), new `Opponent`/`OpponentPrice`.
- **M15:** repair-centers CRUD (3), `DELETE` 409 `ENTITY_IN_USE`.
- **M16:** forecast/refresh + pricing-recommendation (2).
- **P2:** 14 endpoint, 56 тестов (M14 27, M15 14, M16 15); финальный `clean build` — 566/566.
- **Коммиты P2:** `2be8315` → `7f6d9bb` → `59aa9e0`.
- **Контракт:** 82/82 endpoint; `P2ScopeIT` заменён `UnknownRoutesIT`.
- **OI-P2:** `ClientHistory`/refresh/pricing — принятые эвристики (OI-P2-1…3); `amount INT`; repair-center delete pre-check race (OI-P2-6).
- 2026-12-06: `test-designer` M16 READY: 15 тестов (`ForecastRefreshIT` 4, `PricingRecommendationIT` 9, `AnalyticsP2QueryCountIT` 2), `compileTestJava` OK. Акценты: 4 rent → одна строка amount=1; seed 1500→1725; fallback/множители; два 404 detail; size по значению; query ≤6. Engineer M16 в работе.
- 2026-12-06: `test-designer` M15 READY: 14 тестов (`RepairCenterListIT` 3, `RepairCenterCreateIT` 3, `RepairCenterUpdateIT` 3, `RepairCenterDeleteIT` 4, `RepairCenterQueryCountIT` 1), `compileTestJava` OK. `DELETE` 409 `ENTITY_IN_USE` предпроверкой, `GET` P1 guard. Запущен `engineer` на M15 (только main).
- 2026-12-06: `test-designer` M14 READY: 30 тестов (`ClientListIT` 5, `ClientGetIT` 3, `ClientHistoryIT` 5, `OpponentCrudIT` 7, `OpponentPricesIT` 7, `UnknownRoutesIT` 3); `P2ScopeIT` удалён; `reset.sql` + opponents/opponentprices; `compileTestJava` OK. Запущен `engineer` на M14 (только main).

### P2 modules (из PLAYBOOK §20; аудит в процессе)

| Модуль | FR | Статус |
|---|---|---|
| M14 Clients + Opponents + OpponentPrices | FR-CLI-1…3, FR-CAT-14…19 | **COMPLETED** (536/536; commit `2be8315`) |
| M15 Repair-centers CRUD | FR-CAT-11…13 | **COMPLETED** (550/550; commit `7f6d9bb`) |
| M16 Analytics P2: forecast/refresh + pricing-recommendation | FR-ANL-8/9 | **COMPLETED** (566 final; commit `59aa9e0`) |

- Architect добавил §13.2 (P2-чек-лист), §19 (14 P2-контрактов), §20 (M14–M16), §21 (P2 test plan), §22 (OI-P2).
- P2 завершает контракт: 68 + 14 = **82 endpoint**.
- Новые сущности: `Opponents`, `OpponentPrices` (в БД есть, в JPA не маппились).
- `P2ScopeIT` перестаёт быть валидным; заменить на `UnknownRoutesIT` (только реально неизвестные пути) или удалить.
- Новые формулы: `ClientHistory` (OQ-4), forecast refresh, pricing recommendation — зафиксировать в PLAYBOOK с OI-P2.