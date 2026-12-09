# PLAYBOOK — этап 3 (backend), итерация P0

Контрактно-строгий план реализации. Источник требований — `production_artifacts/Requirements.md`
(далее **REQ**). Источники контракта не переписываются: `docs/API_CONTRACT.md`,
`docs/openapi.yaml`, `docs/ARCHITECTURE.md`, `db/*`, `step_2/*`.

Документ не содержит прикладного кода: только пути файлов, типы, сигнатуры, имена колонок,
коды ошибок, порядок работ и критерии приёмки. Всё, что не определено требованиями, вынесено
в §11 (решения `D-*`) и §12 (Open issues).

---

## 0. Как пользоваться документом

| Роль | Что брать |
|---|---|
| `engineer` | §3 (дерево), §4 (build/config), §5 (storage), §6 (security), §7 (errors), §8 (web), §9 (модули) |
| `test-designer` | §8 (эндпоинты), §9 (verification per module), §10 (test strategy), §13 (чек-лист) |
| `arch-auditor` | §11 (решения), §12 (Open issues), трассировка FR в §9 |

Правила:

1. Модули выполняются строго по порядку `M1 → M8`. Зависимости — только «назад».
2. Никаких P1/P2-эндпоинтов, DTO, сущностей и заглушек (REQ §5.4).
3. Любое отклонение от этого документа фиксируется в `STATUS.md` (раздел «Отклонения»),
   а не «молча» в коде.
4. Идентификаторы — английские, сообщения пользователю — русские.

---

## 1. Цель, scope, допущения, Definition of Done

### 1.1. Цель

Реализовать серверную часть ИС проката горнолыжного инвентаря (уровень хранения + уровень
бизнес-логики) итерации **P0**: 41 операция из `API_CONTRACT.md` §4 + `GET /health` (P2,
реализуется тривиально). Итого **42 endpoint**.

### 1.2. В scope (P0), по областям

| Область | FR |
|---|---|
| Auth | FR-AUTH-1 … FR-AUTH-5 |
| Employees | FR-EMP-1 (только создание) |
| Catalog | FR-CAT-1, FR-CAT-2, FR-CAT-6 |
| Availability | FR-AVL-1, FR-AVL-2, FR-AVL-3 |
| Inventory | FR-INV-1 … FR-INV-5 |
| Bookings | FR-BKG-1 … FR-BKG-5 |
| Rents | FR-RNT-1 … FR-RNT-5 |
| Repairs | FR-REP-1 … FR-REP-4 |
| Transfers | FR-TRF-1 … FR-TRF-6 |
| Analytics | FR-ANL-1 |
| Notifications | FR-NTF-1 … FR-NTF-3 |
| System | FR-SYS-1 |

### 1.3. Вне scope P0 (в итерации P0 не реализуется, заглушек не создаётся)

> Реализовано позже отдельными итерациями: **P1** — §13.1/§14–§16 (M9–M13), **P2** —
> §13.2/§19–§21 (M14–M16). Ниже — исходные границы итерации P0.

- **P1:** FR-EMP-2…FR-EMP-6; FR-CAT-3, FR-CAT-4, FR-CAT-5, FR-CAT-7, FR-CAT-8, FR-CAT-9,
  FR-CAT-10; FR-INV-6, FR-INV-7, FR-INV-8, FR-INV-9; FR-TRF-7, FR-TRF-8; FR-ANL-2…FR-ANL-7;
  FR-NTF-4, FR-NTF-5.
- **P2:** FR-CLI-1…FR-CLI-3; FR-CAT-11…FR-CAT-19; FR-ANL-8, FR-ANL-9.
- Frontend (Angular), миграции Flyway/Liquibase, изменение `step_2/*` и `db/*`, клиентские
  уведомления, invite-flow, версионирование API, rate limiting, аудит.

Сущности, ненужные P0 (`Opponents`, `OpponentPrices`, `DemandForecast`), **не создаются**
(REQ §5.4). `DemandForecast` создаётся в P1-модуле M13 (§14.10); `Opponents`/`OpponentPrices`
не создаются и в P1.

### 1.4. Допущения (REQ §12.1, приняты без изменений)

1. Одна активная refresh-сессия на пользователя (в БД один хэш).
2. Пароль — 8…72 **байта** UTF-8 (ограничение BCrypt).
3. `page`/`size` валидируются, а не «зажимаются».
4. Публичные эндпоинты не требуют и не проверяют `Authorization`; невалидный заголовок
   на публичном пути не даёт `401` (REQ A-5).
5. `MANAGER` не ограничен точкой; `spotId` менеджера — информационный.
6. Все write-операции — одна транзакция, включая вызовы pl/pgsql на том же соединении.
7. Время бизнес-правил — БД (`LOCALTIMESTAMP`), не часы JVM.
8. `overdue` в БД не пишется; `OVERDUE` вычисляется.
9. Деньги округляются `HALF_UP` до 2 знаков на границе API (`BigDecimal`, scale 2).
10. `null`-поля присутствуют в JSON, кроме `errors` вне 400.

### 1.5. Технические ограничения среды (зафиксированы)

| Параметр | Решение |
|---|---|
| JDK | локально Temurin 21; целевая Java **17**; сборка байткода 17 без toolchain-download (см. §4.1) |
| Gradle | wrapper 9.9.2, команды `.\gradlew.bat` |
| `psql` на хосте | отсутствует — не использовать; SQL накатывается **внутри** контейнера |
| Docker | Docker Desktop запускает пользователь; тесты — Testcontainers `postgres:16` |
| `DB_*` | локально не заданы; в репозитории секретов и паролей нет |

### 1.6. Definition of Done (итерация P0)

1. `.\gradlew.bat clean build` — зелёный, артефакт `build/libs/is-0.0.1-SNAPSHOT.jar`
   собран под Java 17 (`javap -verbose` → major version 61).
2. `.\gradlew.bat test` — зелёный на Testcontainers PostgreSQL 16; покрыты все P0 FR.
3. Приложение стартует с переменными окружения из §4.5; `GET /api/health` → `200`.
4. `/api/v3/api-docs` отдаёт 200, `/api/swagger-ui/index.html` доступен. Соответствие контракту
   проверяется тестами путей/ролей/кодов/полей P0-DTO (M-20), **не** побайтовым сравнением
   сгенерированного документа с `openapi.yaml`.
5. Все ответы-ошибки — `application/problem+json` с `type,title,status,detail,instance,code`
   (для 400 — `errors[]`); `status` в теле совпадает с HTTP-статусом (включая 405/415).
6. Ни одна P1/P2-операция не реализована; неизвестный путь → 404.
7. `STATUS.md` обновлён по чек-листу §13.

---

## 2. Архитектура и поток данных

### 2.1. Слои (без изменений относительно `docs/ARCHITECTURE.md`)

```
HTTP → Controller (web) → Service (бизнес-логика, @Transactional)
        ├── Repository (Spring Data JPA)          → PostgreSQL (JPA/DML)
        ├── PlpgsqlGateway (raw JDBC)             → pl/pgsql step-2 (5 функций/процедур)
        └── DbClock (LOCALTIMESTAMP БД)           → отображение (статусы DTO, /health)
      Controller ← Mapper (record DTO) ← Service
```

Запрещено: контроллер ходит в репозиторий/`PlpgsqlGateway`; сервис возвращает JPA-сущность
в web-слой; прямой `UPDATE Inventory/Booking/...` в обход сервиса (REQ S-6).

### 2.2. Жизненный цикл запроса (write)

1. `JwtFilter` декодирует JWT, проверяет существование `sub` в БД, кладёт `AppPrincipal`.
2. `SecurityFilterChain` проверяет аутентификацию и `@PreAuthorize` (роль).
3. Контроллер валидирует DTO (Bean Validation), формирует команду и вызывает сервис.
4. `@Transactional`-метод сервиса: проверки доступа по точке (`AccessGuard`), предпроверки
   (для выбора `code`), вызов `PlpgsqlGateway` **на соединении Hibernate-сессии** и/или
   JPA-запись. Триггеры БД отрабатывают внутри той же транзакции.
5. Компенсации (§6.3 REQ) выполняются в той же транзакции.
6. Маппер собирает DTO; `BigDecimal`-деньги округляются `HALF_UP` до 2 знаков.
7. Исключение → `GlobalExceptionHandler` → `ProblemDetail` с `code`.

### 2.3. Жизненный цикл чтения списка (без N+1)

1. Страница сущностей одним запросом (`Page<Entity>`; для `rent` — native, для
   `notification` — native join).
2. Пакетная подгрузка связанных строк **одним** запросом на каждый тип связи
   (`findAllByIdIn(ids)`): клиенты, сотрудники, типы, точки, размещения (`InStock`+`Pricing`).
3. Маппинг из `Map<Long, …>`.
   Итог: число SQL-запросов на запрос страницы **не зависит** от `size` (NFR-11, AC-CROSS-7).

### 2.4. Ключевое техническое решение по транзакциям

`PlpgsqlGateway` выполняет SQL через
`entityManager.unwrap(org.hibernate.Session.class).doReturningWork(connection -> …)`
(либо `doWork`). Это гарантирует, что pl/pgsql-вызов идёт **на том же JDBC-соединении и в той же
транзакции**, что и JPA-операции сервиса (REQ §3.3, S-3). Использовать отдельный
`JdbcTemplate` для write-вызовов **запрещено**.

`JdbcTemplate` разрешён **только для служебных read-only проверок** (`/health`):
под `JpaTransactionManager` он получает отдельное соединение из пула и не участвует
в транзакции сервиса. Все записи — только JPA-сущности или `PlpgsqlGateway`.

`DbClock` использует `EntityManager.createNativeQuery("SELECT LOCALTIMESTAMP")` (то же
соединение), поэтому в §2.2/§2.4 `JdbcTemplate` к бизнес-времени не относится (M-08R).
Исключение для entity-тестов — §10.4 (M-07R).

---

## 3. Дерево каталогов и файлов

Корень проекта: `D:\Projects\Study\IS\IS_Course_work\step_3`.
Все пути ниже — относительно `step_3/`. Пометка `[M]` — файл изменяется, `[+]` — создаётся.

### 3.1. Build / config / resources

```
build.gradle                                   [M]
settings.gradle                                (без изменений)
src/main/resources/application.yaml            [M]
src/main/resources/application-dev.yaml        [+]
src/test/resources/application-test.yaml       [+]
src/test/resources/db/reset.sql                 [+]
src/main/java/ru/itmo/is/IsApplication.java     [M]  (@SpringBootApplication + @ConfigurationPropertiesScan)
src/test/java/ru/itmo/is/IsApplicationTests.java [M] (заменить на smoke-тест §10)
```

### 3.2. `ru.itmo.is.common`

```
common/config/AppProperties.java                  [+]  (@ConfigurationProperties("app"), вложенные records — §4.3.1)
common/config/JacksonConfig.java                  [-]  не создаётся (настройки только в yaml)
common/config/OpenApiConfig.java                  [+]
common/config/SchedulingConfig.java               [+]  (@EnableScheduling)
common/config/WebConfig.java                      [+]  (регистрация CurrentUserArgumentResolver)

common/api/UserType.java                          [+]  CLIENT|EMPLOYEE
common/api/UserRole.java                          [+]  CLIENT|EMPLOYEE|MANAGER
common/api/EmployeePositionApi.java               [+]  MANAGER|CASHIER|TECHNICIAN
common/api/InventoryStateApi.java                 [+]  AVAILABLE|BOOKED|RENTED|NEEDS_REPAIR|IN_REPAIR|IN_TRANSFER|WRITTEN_OFF
common/api/InventoryConditionApi.java             [+]  GOOD|WORN|DAMAGED
common/api/RentStateApi.java                      [+]  ACTIVE|COMPLETED|OVERDUE
common/api/RequestStatusApi.java                  [+]  PENDING|IN_PROGRESS|COMPLETED|CANCELLED
common/api/TransferStatusApi.java                 [+]  CREATED|IN_TRANSIT|DELIVERED|CANCELLED
common/api/WriteOffReasonApi.java                 [+]  OVER_WORN|BROKEN_BEYOND_REPAIR|LOST|EXPIRED
common/api/BookingStatusApi.java                  [+]  UPCOMING|ACTIVE|FINISHED

common/db/EmployeePositionDb.java                 [+]  manager|cashier|technician
common/db/InventoryStateDb.java                   [+]  available|booked|rented|needs_repair|in_repair|in_transfer|written_off
common/db/InventoryConditionDb.java               [+]  good|worn|damaged
common/db/RentStateDb.java                        [+]  active|completed|overdue
common/db/RequestStatusDb.java                    [+]  pending|in_progress|completed|cancelled
common/db/TransferStatusDb.java                   [+]  created|in_transit|delivered|cancelled
common/db/WriteOffReasonDb.java                   [+]  over_worn|broken_beyond_repair|lost|expired
common/db/EnumBridge.java                         [+]  toDb/toApi (<A,D extends Enum>)

common/error/ErrorCode.java                       [+]
common/error/ApiException.java                    [+]
common/error/FieldErrorItem.java                  [+]  record(field,message)
common/error/ProblemDetailsFactory.java           [+]
common/error/GlobalExceptionHandler.java          [+]
common/error/RestAuthenticationEntryPoint.java    [+]
common/error/RestAccessDeniedHandler.java          [+]
common/error/PlpgsqlExceptionTranslator.java      [+]
common/error/DbConstraintTranslator.java           [+]

common/security/SecurityConfig.java               [+]
common/security/JwtService.java                   [+]
common/security/JwtFilter.java                    [+]
common/security/AppPrincipal.java                 [+]  record
common/security/AppAuthenticationToken.java       [+]
common/security/CurrentUser.java                  [+]  @interface
common/security/CurrentUserArgumentResolver.java  [+]
common/security/UserDirectory.java                [+]  (existence/lookup CLIENT|EMPLOYEE)
common/security/RefreshTokenService.java          [+]
common/security/PasswordEncoderConfig.java        [+]  (BCryptPasswordEncoder strength 10)
common/security/AccessGuard.java                  [+]  (проверки роли/точки)

common/persistence/DbClock.java                   [+]
common/persistence/PlpgsqlGateway.java            [+]  (+ nested records)

common/web/PageResponse.java                      [+]  record
common/web/PaginationSupport.java                 [+]  (валидация page/size, построение Pageable)
common/web/SortWhitelist.java                     [+]  (белый список сортировки)
```

### 3.3. Домены и репозитории (создаются в M1)

```
employee/domain/Employee.java                     [+]
employee/domain/Client.java                       [+]
employee/repository/EmployeeRepository.java       [+]
employee/repository/ClientRepository.java         [+]

catalog/domain/RentalSpot.java                    [+]
catalog/domain/InventoryType.java                 [+]
catalog/domain/RepairCenter.java                  [+]
catalog/repository/RentalSpotRepository.java      [+]
catalog/repository/InventoryTypeRepository.java   [+]
catalog/repository/RepairCenterRepository.java    [+]

inventory/domain/Inventory.java                   [+]
inventory/domain/InStock.java                     [+]
inventory/domain/InStockId.java                   [+]
inventory/domain/Pricing.java                     [+]
inventory/domain/PricingId.java                   [+]
inventory/domain/Purchase.java                    [+]
inventory/domain/WriteOff.java                    [+]
inventory/repository/InventoryRepository.java     [+]
inventory/repository/InStockRepository.java       [+]
inventory/repository/PricingRepository.java       [+]
inventory/repository/PurchaseRepository.java      [+]
inventory/repository/WriteOffRepository.java      [+]

booking/domain/Booking.java                       [+]
booking/repository/BookingRepository.java         [+]

rent/domain/Rent.java                             [+]
rent/repository/RentRepository.java               [+]

repair/domain/RepairRequest.java                   [+]
repair/repository/RepairRequestRepository.java    [+]

transfer/domain/Transfer.java                     [+]
transfer/domain/PackageItem.java                  [+]
transfer/repository/TransferRepository.java       [+]
transfer/repository/PackageItemRepository.java    [+]

notification/domain/Notification.java             [+]
notification/domain/AddressTo.java                [+]
notification/repository/NotificationRepository.java [+]
notification/repository/AddressToRepository.java  [+]
```

### 3.4. Модульные web/service/mapper-файлы

> Владение файлом по модулю определено в §9 (`Target files`). Файлы, помеченные `(M1)`,
> создаются в M1 как shared contract и используются более поздними модулями (это устраняет
> forward-зависимость M4→M6, см. C-02).

```
auth/web/AuthController.java                       [+]
auth/web/dto/LoginRequest.java                     [+]
auth/web/dto/ClientRegisterRequest.java            [+]
auth/web/dto/RefreshRequest.java                   [+]
auth/web/dto/TokenResponse.java                    [+]
auth/web/dto/UserResponse.java                     [+]
auth/service/AuthService.java                      [+]
auth/mapper/UserMapper.java                        [+]

employee/web/EmployeeController.java               [+]
employee/web/dto/EmployeeCreateRequest.java        [+]
employee/web/dto/EmployeeResponse.java             [+]
employee/service/EmployeeService.java              [+]
employee/mapper/EmployeeMapper.java                [+]

catalog/web/CatalogController.java                 [+]
catalog/web/dto/SpotResponse.java                  [+]
catalog/web/dto/InventoryTypeResponse.java         [+]
catalog/service/CatalogService.java                [+]
catalog/mapper/CatalogMapper.java                   [+]

availability/web/AvailabilityController.java       [+]
availability/web/dto/AvailabilityItemResponse.java  [+]
availability/web/dto/StockSummaryItemResponse.java  [+]
availability/service/AvailabilityService.java      [+]
availability/mapper/AvailabilityMapper.java         [+]

inventory/web/InventoryController.java             [+]
inventory/web/dto/InventoryItemResponse.java       [+]
inventory/web/dto/InventorySearchCriteria.java     [+]
inventory/web/dto/PurchaseItemRequest.java         [+]
inventory/web/dto/PurchaseRequest.java             [+]
inventory/web/dto/PurchaseResponse.java            [+]
inventory/web/dto/PurchaseResultResponse.java      [+]
inventory/web/dto/WriteOffRequest.java             [+]
inventory/web/dto/DamageRequest.java               [+]
inventory/service/InventoryService.java            [+]
inventory/service/PurchaseService.java             [+]
inventory/mapper/InventoryMapper.java              [+]
inventory/repository/InventorySpecifications.java  [+]
inventory/repository/InventoryBatchLoader.java     [+]
inventory/repository/PlacementRow.java             [+]  record

booking/web/BookingController.java                 [+]
booking/web/dto/BookingCreateRequest.java          [+]
booking/web/dto/BookingResponse.java               [+]
booking/service/BookingService.java                [+]
booking/service/BookingStateRecalculator.java      [+]
booking/service/BookingExpiryJob.java              [+]
booking/mapper/BookingMapper.java                  [+]
booking/repository/BookingSpecifications.java      [+]

rent/web/RentController.java                       [+]
rent/web/dto/RentCreateRequest.java                [+]
rent/web/dto/RentResponse.java                     [+]
rent/web/dto/ReturnRequest.java                    [+]
rent/web/dto/ReturnResponse.java                   [+]
rent/service/RentService.java                      [+]
rent/mapper/RentMapper.java                        [+]

repair/web/RepairController.java                   [+]
repair/web/dto/RepairUpdateRequest.java            [+]
repair/web/dto/RepairRequestResponse.java          [+]  (M1 — shared contract)
repair/service/RepairService.java                  [+]
repair/mapper/RepairMapper.java                    [+]  (M1 — shared contract)
repair/repository/RepairSpecifications.java        [+]

transfer/web/TransferController.java               [+]
transfer/web/dto/TransferCreateRequest.java        [+]
transfer/web/dto/TransferItemsRequest.java         [+]
transfer/web/dto/TransferResponse.java             [+]
transfer/web/dto/TransferItemResponse.java         [+]
transfer/service/TransferService.java              [+]
transfer/mapper/TransferMapper.java                [+]

notification/web/NotificationController.java       [+]
notification/web/dto/NotificationResponse.java     [+]
notification/web/dto/UnreadCountResponse.java      [+]
notification/service/NotificationService.java     [+]
notification/mapper/NotificationMapper.java        [+]
notification/repository/NotificationRow.java       [+]  interface-projection

analytics/web/AnalyticsController.java             [+]
analytics/web/dto/DashboardResponse.java           [+]
analytics/repository/AnalyticsRepository.java      [+]
analytics/service/AnalyticsService.java            [+]

health/web/HealthController.java                   [+]
health/web/dto/HealthResponse.java                 [+]
```

### 3.5. Тесты

```
src/test/java/ru/itmo/is/support/PostgresSupport.java        [+]
src/test/java/ru/itmo/is/support/AbstractIntegrationTest.java [+]
src/test/java/ru/itmo/is/support/ApiTestClient.java            [+]
src/test/java/ru/itmo/is/support/TestTokens.java               [+]
src/test/java/ru/itmo/is/m1/…   (см. §9, M1)
src/test/java/ru/itmo/is/m2/…
src/test/java/ru/itmo/is/m3/…
src/test/java/ru/itmo/is/m4/…
src/test/java/ru/itmo/is/m5/…
src/test/java/ru/itmo/is/m6/…
src/test/java/ru/itmo/is/m7/…
src/test/java/ru/itmo/is/m8/…
src/test/java/ru/itmo/is/unit/… (enum bridge, error code, price calc, refresh hash)
```

---

## 4. Build / config contract

### 4.1. `build.gradle` — точные изменения

Удалить блок `java { toolchain { … } }` целиком (скачивание JDK 17 не используется).
Заменить на:

```groovy
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

tasks.withType(JavaCompile).configureEach {
    options.release = 17
    options.encoding = 'UTF-8'
    options.compilerArgs << '-parameters'   // имена параметров для Spring Data/Jackson
}

tasks.withType(Test).configureEach {
    useJUnitPlatform()
    maxHeapSize = '1g'
    systemProperty 'file.encoding', 'UTF-8'
}
```

`ext { springdocVersion = '3.0.0' }` — ветка **3.x**, совместимая с Spring Boot 4 / Spring
Framework 7 (см. C-03). Запрещено «молча» менять версию: если координата или версия не
резолвится, engineer фиксирует это в `STATUS.md` как **блокер** и останавливает M1.

Блок `dependencies` — итоговый состав:

```groovy
dependencies {
    implementation 'org.springframework.boot:spring-boot-starter-data-jpa'
    implementation 'org.springframework.boot:spring-boot-starter-validation'
    implementation 'org.springframework.boot:spring-boot-starter-webmvc'
    implementation 'org.springframework.boot:spring-boot-starter-security'
    // JWT: явные координаты вместо Boot-starter'а (C-04), версии — из Boot BOM
    implementation 'org.springframework.security:spring-security-oauth2-jose'
    // spring-security-oauth2-resource-server НЕ используется (M-12R): JWT проверяется
    // кастомным JwtFilter через NimbusJwtDecoder; JwtAuthenticationConverter не нужен.
    implementation "org.springdoc:springdoc-openapi-starter-webmvc-ui:${springdocVersion}"

    compileOnly 'org.projectlombok:lombok'
    annotationProcessor 'org.projectlombok:lombok'
    runtimeOnly 'org.postgresql:postgresql'

    testImplementation 'org.springframework.boot:spring-boot-starter-test'   // C-11: JUnit5, Mockito, AssertJ
    testImplementation 'org.springframework.boot:spring-boot-starter-data-jpa-test'
    testImplementation 'org.springframework.boot:spring-boot-starter-validation-test'
    testImplementation 'org.springframework.boot:spring-boot-starter-webmvc-test'
    testImplementation 'org.springframework.security:spring-security-test'
    testImplementation 'org.springframework.boot:spring-boot-testcontainers'
    testImplementation 'org.testcontainers:junit-jupiter'
    testImplementation 'org.testcontainers:postgresql'
    testCompileOnly 'org.projectlombok:lombok'
    testAnnotationProcessor 'org.projectlombok:lombok'
    testRuntimeOnly 'org.junit.platform:junit-platform-launcher'
}
```

Замечания:

- Версии `spring-security-oauth2-jose`, testcontainers, `spring-security-test` — из Boot BOM,
  явно не задавать.
- Используются только `org.springframework.security.oauth2.jwt.JwtDecoder`/`JwtEncoder`,
  `NimbusJwtDecoder`, `NimbusJwtEncoder` из `spring-security-oauth2-jose`. Boot-starter
  `spring-boot-starter-oauth2-resource-server` **не используется**, `JwtAuthenticationConverter`
  **отсутствует** (M-12R): аутентификацию строит кастомный `JwtFilter`. Зависимости «на всякий
  случай» запрещены.
- `spring-boot-starter-webmvc` (Boot 4) уже есть — не менять на `starter-web`.
- Никаких `mapstruct`, `flyway`, `spotless`, `checkstyle` — не требуются.
- Lombok: groupId строго `org.projectlombok:lombok` (и в `testCompileOnly`, и в
  `testAnnotationProcessor`).

### 4.2. `settings.gradle`

Без изменений (`rootProject.name = 'is'`).

### 4.3. `src/main/resources/application.yaml` (полный целевой состав)

```yaml
server:
  port: ${PORT:28190}
  servlet:
    context-path: /api

spring:
  application:
    name: winter-rental-system
  datasource:
    url: ${DB_URL}
    username: ${DB_USER}
    password: ${DB_PASSWORD}
    driver-class-name: org.postgresql.Driver
    hikari:
      connection-init-sql: "SET search_path TO ${DB_SCHEMA:public}"
      maximum-pool-size: 10
  jpa:
    open-in-view: false
    hibernate:
      ddl-auto: none
      default_schema: ${DB_SCHEMA:public}
    properties:
      hibernate:
        default_batch_fetch_size: 32
        format_sql: false
  jackson:
    default-property-inclusion: always
    serialization:
      write-dates-as-timestamps: false
    deserialization:
      fail-on-unknown-properties: false
  mvc:
    problemdetails:
      enabled: false

springdoc:
  api-docs:
    path: /v3/api-docs
  swagger-ui:
    path: /swagger-ui.html
    operations-sorter: method

app:
  jwt:
    secret: ${JWT_SECRET:}
    access-ttl-seconds: 900
    refresh-ttl-days: 7
    issuer: winter-rental
  cors:
    allowed-origins: ${CORS_ALLOWED_ORIGINS:http://localhost:4200}
  booking:
    expire-fixed-delay-ms: ${BOOKING_EXPIRE_FIXED_DELAY_MS:600000}
    expire-initial-delay-ms: ${BOOKING_EXPIRE_INITIAL_DELAY_MS:600000}
  health:
    version: ${APP_VERSION:0.0.1-SNAPSHOT}
```

Обоснования:

| Ключ | Причина |
|---|---|
| `ddl-auto: none` (**не** `validate`) | `validate` даёт ложные ошибки: Hibernate ожидает `varchar` для `@Enumerated`, а в БД PG ENUM; `Duration`↔`interval`; имена в lower-case. Схема ведётся SQL-скриптами (NFR-3), валидация не нужна. |
| `hikari.connection-init-sql` | native-вызовы функций и `JdbcTemplate`/JDBC используют `search_path` соединения (NFR-2, `db/README.md`). `hibernate.default_schema` этого не заменяет. |
| `open-in-view: false` | запрет неявных сессий в web-слое (ARCHITECTURE). |
| `default-property-inclusion: always` | `null`-поля присутствуют (REQ §3.1). |
| `write-dates-as-timestamps: false` | `LocalDateTime` → `2026-12-10T10:00:00` без `Z` (AC-CROSS-3). |
| `mvc.problemdetails.enabled: false` | ошибки формирует только `GlobalExceptionHandler` — иначе фреймворк отдаст ProblemDetail без `code`. |
| `app.jwt.secret: ${JWT_SECRET:}` | пустой дефолт → `JwtService` падает на старте с понятным сообщением, если секрет не задан. Секретов в репозитории нет (NFR-15). |
| `app.booking.expire-*` | OQ-14: интервал настраиваемый, дефолт 10 минут. |

Таймзона Hibernate не задаётся (`hibernate.jdbc.time_zone` не указывать): все значения —
`timestamp without time zone` (REQ §8.2).

### 4.3.1. `AppProperties` — точная структура (M-13R)

`common/config/AppProperties.java`, `@ConfigurationProperties(prefix = "app")`,
`@Validated`. Вложенные **record'ы**; имена аксессоров обязаны совпадать с §4.3 и §9/M1:

```java
@ConfigurationProperties(prefix = "app")
@Validated
public record AppProperties(Jwt jwt, Cors cors, Booking booking, Health health) {

    public record Jwt(@NotBlank String secret,
                      @Min(60) long accessTtlSeconds,     // 900
                      @Min(1)  long refreshTtlDays,       // 7
                      @NotBlank String issuer) {}

    public record Cors(@NotBlank String allowedOrigins) {}    // comma-separated

    public record Booking(@Min(1000) long expireFixedDelayMs,  // 600000
                          @Min(0)    long expireInitialDelayMs) {}

    public record Health(@NotBlank String version) {}
}
```

Использование: `props.jwt().secret()`, `props.jwt().accessTtlSeconds()`,
`props.jwt().refreshTtlDays()`, `props.cors().allowedOrigins()`,
`props.booking().expireFixedDelayMs()`, `props.booking().expireInitialDelayMs()`,
`props.health().version()`.

`@ConfigurationPropertiesScan` на `IsApplication` (C-05) обязателен; без него бин не создаётся.

### 4.4. Профили

`application-dev.yaml` (только dev, секретов нет):

```yaml
spring:
  jpa:
    show-sql: true
    properties:
      hibernate:
        format_sql: true
logging:
  level:
    org.hibernate.SQL: debug
```

`application-test.yaml` (используется тестами; datasource переопределяется Testcontainers):

```yaml
spring:
  jpa:
    show-sql: false
    hibernate:
      ddl-auto: none
    properties:
      hibernate:
        generate_statistics: true
app:
  jwt:
    secret: "test-only-secret-0123456789-0123456789-abcdef"
    access-ttl-seconds: 900
    refresh-ttl-days: 7
  booking:
    expire-fixed-delay-ms: 86400000
    expire-initial-delay-ms: 86400000
```

### 4.5. Переменные окружения (обязательные для запуска)

| Переменная | Пример / правило |
|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/postgres` (на helios — свой) |
| `DB_USER` | логин БД |
| `DB_PASSWORD` | пароль БД (в репозиторий не коммитить) |
| `DB_SCHEMA` | `public` локально; на helios — `s467742` |
| `JWT_SECRET` | ≥ 32 байта UTF-8; вне репозитория |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:4200` (+ прод-домены через запятую) |
| `PORT` | дефолт 28190 |

---

## 5. Storage layer contract

### 5.1. Общие правила маппинга

1. **Плоские сущности:** FK — скалярные `Long`-поля, ORM-ассоциаций нет (кроме перечисленных
   ниже исключений: их нет вовсе). Причины: точное соответствие DDL, отсутствие lazy-loading
   и N+1, независимость от `@EntityGraph`, безопасные составные ключи.
2. `@Column(name = "…")` — **строго в нижнем регистре**, как хранит PostgreSQL (`spotid`,
   `bookingstart`, `psswrd`, `startat`, `bookingpercent`). Никаких кавычек и CamelCase.
3. `@Table(name = "…")` — в нижнем регистре фактического имени таблицы
   (`rentalspot`, `inventorytype`, `repaircenter`, `instock`, `pricing`, `purchase`, `writeoff`,
   `booking`, `rent`, `repairrequest`, `transfer`, `package`, `notification`, `addressto`,
   `employee`, `client`).
4. `@Id @GeneratedValue(strategy = GenerationType.IDENTITY)` для `BIGSERIAL`.
5. Колонки с дефолтом БД и «серверным» временем (`writeoff.date`, `purchase.date`,
   `repairrequest.createdat`) маппятся `insertable = false, updatable = false`.
   Значение после вставки получается `EntityManager.refresh(entity)` (см. §5.7).
6. Время — `LocalDateTime`/`LocalDate`, деньги/размеры — `Float`, `REAL`; API-деньги —
   `BigDecimal` scale 2.

### 5.2. Enum: PostgreSQL ENUM ↔ Java (главное решение)

**Стратегия (две семьи enum):**

- `common/db/*Db` — константы **в нижнем регистре**, точно равные меткам PG ENUM. Используются
  в сущностях.
- `common/api/*Api` — константы **UPPERCASE**. Используются в DTO и query-параметрах и
  сериализуются Jackson по умолчанию (`name()` = UPPERCASE), десериализуются через
  `Enum.valueOf` — ровно контракт (REQ §8.1).
- Переход — `EnumBridge.toDb(api, DbType.class)` / `EnumBridge.toApi(db, ApiType.class)`
  (`name().toLowerCase(Locale.ROOT)` / `toUpperCase(Locale.ROOT)`).

**Персистентность (запись идёт через JPA: `Employee.position`, `Inventory.state`,
`Inventory.condition`, `Rent.state`, `RepairRequest.status`, `Transfer.status`,
`WriteOff.reason`):**

```java
@Enumerated(EnumType.STRING)
@JdbcTypeCode(org.hibernate.type.SqlTypes.NAMED_ENUM)
@Column(name = "state", nullable = false, columnDefinition = "inventory_state_enum")
private InventoryStateDb state;
```

- `@Enumerated(STRING)` даёт `name()` = метка БД (lower-case константы).
- `@JdbcTypeCode(SqlTypes.NAMED_ENUM)` заставляет драйвер биндить значение как `Types.OTHER`,
  поэтому PostgreSQL принимает его для enum-колонки (без этого — ошибка
  `column is of type … but expression is of type character varying`).
- `columnDefinition` задаёт имя типа для метаданных/чтения.

Таблица `columnDefinition`:

| Поле | Тип БД |
|---|---|
| `Employee.position` | `employee_position_enum` |
| `Inventory.state` | `inventory_state_enum` |
| `Inventory.condition` | `inventory_condition_enum` |
| `Rent.state` | `rent_state_enum` |
| `RepairRequest.status` | `request_status_enum` |
| `Transfer.status` | `transfer_status_enum` |
| `WriteOff.reason` | `writeoff_reason_enum` |

`AttributeConverter` **не используется** (иначе драйвер биндит `varchar` и PG отвергает
запись; обход через `stringtype=unspecified` глобально менять поведение драйвера не нужно).

**Проверка (обязательный тест M1):** `EnumPersistenceIT` — для каждого из 7 полей выполнить
JPA-запись допустимого значения, `flush`, затем native `SELECT` и убедиться, что в БД лежит
lower-case метка, а чтение сущности возвращает тот же enum. Отдельно — попытка записать
недопустимое значение → ошибка БД (не 200).

### 5.3. `INTERVAL` ↔ `java.time.Duration`

Поля: `Rent.duration`, `InventoryType.durability`, `WriteOff.exploitationDuration`.

```java
@JdbcTypeCode(org.hibernate.type.SqlTypes.INTERVAL_SECOND)
@Column(name = "duration", nullable = false, columnDefinition = "interval")
private Duration duration;
```

- `Rent.durationHours` в DTO = `(int) duration.toHours()`.
- `InventoryType.durabilityDays` = `duration == null ? null : (int) duration.toDays()`.
- `WriteOff.exploitationDuration` = `Duration.ofDays(exploitationDays)`.
- Контроль: `IntervalMappingIT` (M1) — round-trip `Duration.ofHours(4)` и `Duration.ofDays(730)`;
  если тест падает на аннотации — убрать `@JdbcTypeCode`, оставить Hibernate-дефолт
  `Duration`→`INTERVAL_SECOND`, зафиксировать в `STATUS.md` (схему БД не менять).

### 5.4. Сущности: таблица → класс → колонки

> Формат: `javaField` → `db_column : type` (ограничения DDL — в `step_2/ddl.sql`,
> `db/01_migration.sql`; приложение DDL не создаёт).

#### `Client` → `employee/domain/Client.java`, `@Table(name="client")`

| Поле | Колонка | Java | Прим. |
|---|---|---|---|
| `id` | `id` | `Long` | PK, IDENTITY |
| `name` | `name` | `String` | NOT NULL, ≤150 |
| `email` | `email` | `String` | NOT NULL, UNIQUE (регистрозависимо) |
| `password` | **`psswrd`** | `String` | NOT NULL, BCrypt |
| `refreshTokenHash` | `refreshtokenhash` | `String` | nullable, 64 hex |
| `refreshTokenExpiresAt` | `refreshtokenexpiresat` | `LocalDateTime` | nullable |

#### `Employee` → `employee/domain/Employee.java`, `@Table(name="employee")`

| Поле | Колонка | Java | Прим. |
|---|---|---|---|
| `id` | `id` | `Long` | PK |
| `name` | `name` | `String` | nullable |
| `position` | `position` | `EmployeePositionDb` | nullable, enum |
| `rentalSpotId` | `rentalspot` | `Long` | nullable |
| `email` | `email` | `String` | nullable, ≤150, `ux_employee_email_lower` |
| `passwordHash` | `passwordhash` | `String` | nullable |
| `refreshTokenHash` | `refreshtokenhash` | `String` | nullable |
| `refreshTokenExpiresAt` | `refreshtokenexpiresat` | `LocalDateTime` | nullable |

#### `RentalSpot` → `catalog/domain/RentalSpot.java`, `@Table(name="rentalspot")`

`id`→`id`, `address`→`address` (`String`, NOT NULL).

#### `InventoryType` → `catalog/domain/InventoryType.java`, `@Table(name="inventorytype")`

`id`→`id`, `name`→`name` (`String`, NOT NULL), `durability`→`durability` (`Duration`, nullable).

#### `RepairCenter` → `catalog/domain/RepairCenter.java`, `@Table(name="repaircenter")`

`id`→`id`, `address`→`address`.

#### `Inventory` → `inventory/domain/Inventory.java`, `@Table(name="inventory")`

| Поле | Колонка | Java | Прим. |
|---|---|---|---|
| `id` | `id` | `Long` | PK |
| `typeId` | `type` | `Long` | NOT NULL |
| `size` | `size` | `Float` | NOT NULL, >0 |
| `state` | `state` | `InventoryStateDb` | NOT NULL, enum |
| `condition` | `condition` | `InventoryConditionDb` | **nullable** (OQ-15) |
| `bookingPercent` | `bookingpercent` | `Float` | NOT NULL, 0..100 |

#### `InStock` → `inventory/domain/InStock.java`, `@Table(name="instock")`

`@EmbeddedId InStockId id` (колонки `spotid`, `inventoryid`). Своих полей нет.
`InStockId` (`@Embeddable`, `Serializable`): `Long spotId` (`@Column(name="spotid")`),
`Long inventoryId` (`@Column(name="inventoryid")`); обязательны no-arg ctor, all-args ctor,
`equals/hashCode`.

#### `Pricing` → `inventory/domain/Pricing.java`, `@Table(name="pricing")`

`@EmbeddedId PricingId id` (`inventoryid`, `spotid`), поле `price`→`price` (`Float`, nullable).
`PricingId` — `@Embeddable`, `Long inventoryId`, `Long spotId`, `equals/hashCode`, **обязательны
публичный no-arg конструктор и all-args конструктор** (`PricingId(Long inventoryId, Long spotId)`)
— Hibernate использует no-arg, сервис/тесты — all-args.
**Решение:** `spotid` входит в PK (OQ-9) — составной ключ не «упрощать».

#### `Purchase` → `inventory/domain/Purchase.java`, `@Table(name="purchase")`

`id`; `inventoryId`→`inventoryid` (`Long`, nullable); `typeId`→`typeid` (`Long`, NOT NULL);
`price`→`price` (`Float`); `source`→`source` (`String`, NOT NULL); `date`→`date`
(`LocalDate`, `insertable=false, updatable=false`).

#### `WriteOff` → `inventory/domain/WriteOff.java`, `@Table(name="writeoff")`

`id`; `inventoryId`→`inventoryid` (nullable); `exploitationDuration`→`exploitationduration`
(`Duration`, nullable); `reason`→`reason` (`WriteOffReasonDb`, nullable); `date`→`date`
(`LocalDate`, `insertable=false, updatable=false`).

#### `Booking` → `booking/domain/Booking.java`, `@Table(name="booking")`

`id`; `clientId`→`clientid` (`Long`, NOT NULL); `inventoryId`→`inventoryid` (nullable);
`bookingStart`→`bookingstart` (`LocalDateTime`, NOT NULL); `bookingEnd`→`bookingend`
(`LocalDateTime`, NOT NULL); `bookingPrice`→`bookingprice` (`Float`, NOT NULL).
Поля `status` в сущности **нет** (вычисляется).

#### `Rent` → `rent/domain/Rent.java`, `@Table(name="rent")`

`id`; `clientId`→`clientid` (NOT NULL); `inventoryId`→`inventoryid` (nullable);
`employeeId`→`employeeid` (nullable); `spotId`→`spotid` (Long, NOT NULL);
`duration`→`duration` (`Duration`, NOT NULL); `state`→`state` (`RentStateDb`, NOT NULL);
`startAt`→**`startat`** (`LocalDateTime`, NOT NULL).

#### `RepairRequest` → `repair/domain/RepairRequest.java`, `@Table(name="repairrequest")`

`id`; `repairCenterId`→`repaircenterid` (nullable); `inventoryId`→`inventoryid` (NOT NULL);
`price`→`price` (`Float`, NOT NULL); `status`→`status` (`RequestStatusDb`, NOT NULL);
`description`→`description` (`String`, TEXT, nullable); `createdAt`→`createdat`
(`LocalDateTime`, `insertable=false, updatable=false`); `completedAt`→`completedat`
(`LocalDateTime`, nullable).

#### `Transfer` → `transfer/domain/Transfer.java`, `@Table(name="transfer")`

`id`; `senderSpotId`→`senderspotid` (NOT NULL); `recipientSpotId`→`recipientspotid` (NOT NULL);
`price`→`price` (`Float`, NOT NULL); `status`→`status` (`TransferStatusDb`, NOT NULL).
**Поля даты нет** (REQ §8.2) — не добавлять.

#### `PackageItem` → `transfer/domain/PackageItem.java`, `@Table(name="package")`

`id`; `inventoryId`→`inventoryid` (NOT NULL); `transferId`→`transferid` (NOT NULL).
Уникальности `(transferid, inventoryid)` в БД нет — дубликаты контролирует сервис.

#### `Notification` → `notification/domain/Notification.java`, `@Table(name="notification")`

`id`; `message`→`message` (`String`, NOT NULL); `createdAt`→`createdat`
(`LocalDateTime`, `insertable=false, updatable=false`); `addressedToEmployees`→
`addressedtoemployees` (`Long`, nullable, сервисом не заполняется, OQ-16).

#### `AddressTo` → `notification/domain/AddressTo.java`, `@Table(name="addressto")`

`id`; `employeeId`→`employeeid` (NOT NULL); `notificationId`→`notificationid` (NOT NULL);
`isRead`→`isread` (`boolean`, NOT NULL); `readAt`→`readat` (`LocalDateTime`, nullable).

### 5.5. Репозитории (точные интерфейсы и методы)

Все — `@Repository`-бин Spring Data JPA (аннотацию не обязательно). Возвращаемые типы —
только сущности/примитивы/проекции, без DTO. В сигнатурах ниже `@Param("…")` опущен для
краткости; он **обязателен** на каждом параметре `@Query`-метода (либо включён флаг
`-parameters`, см. §4.1 — используется и то, и другое).

```java
public interface ClientRepository extends JpaRepository<Client, Long> {
    Optional<Client> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    Optional<Client> findByRefreshTokenHash(String hash);
    List<Client> findAllByIdIn(Collection<Long> ids);
}

public interface EmployeeRepository extends JpaRepository<Employee, Long> {
    Optional<Employee> findByEmailIgnoreCaseAndPasswordHashIsNotNull(String email);
    boolean existsByEmailIgnoreCase(String email);
    Optional<Employee> findByRefreshTokenHash(String hash);
    List<Employee> findAllByIdIn(Collection<Long> ids);
}

public interface RentalSpotRepository extends JpaRepository<RentalSpot, Long> {
    List<RentalSpot> findAllByOrderByIdAsc();
    List<RentalSpot> findAllByIdIn(Collection<Long> ids);
}

public interface InventoryTypeRepository extends JpaRepository<InventoryType, Long> {
    List<InventoryType> findAllByOrderByNameAsc();
    List<InventoryType> findAllByIdIn(Collection<Long> ids);
}

public interface RepairCenterRepository extends JpaRepository<RepairCenter, Long> {
    List<RepairCenter> findAllByIdIn(Collection<Long> ids);
}

public interface InventoryRepository extends JpaRepository<Inventory, Long>,
                                             JpaSpecificationExecutor<Inventory> {
    List<Inventory> findAllByIdIn(Collection<Long> ids);
    long countByState(InventoryStateDb state);

    @Query("""
        select distinct i.size from Inventory i, InStock s
        where s.id.inventoryId = i.id and s.id.spotId = :spotId and i.typeId = :typeId
        order by i.size asc
        """)
    List<Float> findDistinctSizes(long spotId, long typeId);

    /**
     * Санкционированное исключение из §2.2/REQ S-6: единственный bulk-UPDATE состояния
     * инвентаря, который не выражается через сущность (компенсация №2, REQ §6.3).
     * Бизнес-время — CURRENT_TIMESTAMP БД (M-18).
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
        UPDATE inventory SET state = 'available'
        WHERE state = 'booked'
          AND NOT EXISTS (SELECT 1 FROM booking b
                          WHERE b.inventoryid = inventory.id
                            AND b.bookingend > CURRENT_TIMESTAMP)
        """, nativeQuery = true)
    int releaseOrphanBooked();
}

public interface InStockRepository extends JpaRepository<InStock, InStockId> {
    List<InStock> findAllByIdInventoryIdIn(Collection<Long> ids);
    boolean existsByIdSpotIdAndIdInventoryId(long spotId, long inventoryId);
    long countByIdInventoryId(long inventoryId);
    void deleteByIdSpotIdAndIdInventoryId(long spotId, long inventoryId);
}

public interface PricingRepository extends JpaRepository<Pricing, PricingId> {
    List<Pricing> findAllByIdInventoryIdIn(Collection<Long> ids);
    Optional<Pricing> findByIdInventoryIdAndIdSpotId(long inventoryId, long spotId);
}

public interface PurchaseRepository extends JpaRepository<Purchase, Long> { }
// нужен P0: AC-INV-3 проверяет 2 строки Purchase после покупки; EntityMappingIT.
// Сервисы P0 читают Purchase только через native-агрегаты AnalyticsRepository (§5.5.1).

public interface WriteOffRepository extends JpaRepository<WriteOff, Long> { }

public interface BookingRepository extends JpaRepository<Booking, Long>,
                                            JpaSpecificationExecutor<Booking> {
    @Query("""
        select count(b) > 0 from Booking b
        where b.inventoryId = :inventoryId
          and b.bookingStart < :endPlusBuffer
          and b.bookingEnd > :startMinusBuffer
        """)
    boolean hasOverlap(long inventoryId, LocalDateTime startMinusBuffer, LocalDateTime endPlusBuffer);

    /** Бизнес-время — БД (M-18): «есть ли будущая бронь». */
    @Query("""
        select count(b) > 0 from Booking b
        where b.inventoryId = :inventoryId and b.bookingEnd > CURRENT_TIMESTAMP
        """)
    boolean existsFutureBooking(long inventoryId);

    /** Бизнес-время — БД (M-18): «бронь уже началась». */
    @Query("""
        select count(b) > 0 from Booking b
        where b.id = :bookingId and b.bookingStart <= CURRENT_TIMESTAMP
        """)
    boolean isStarted(long bookingId);
}

public interface RentRepository extends JpaRepository<Rent, Long> {
    Optional<Rent> findById(long id);

    @Query(value = """
        SELECT r.* FROM rent r
        WHERE (:spotId IS NULL OR r.spotid = :spotId)
          AND (:clientId IS NULL OR r.clientid = :clientId)
          AND ( (:fCompleted = FALSE AND :fActive = FALSE AND :fOverdue = FALSE)
             OR (:fCompleted = TRUE AND r.state = 'completed')
             OR (:fActive    = TRUE AND r.state = 'active' AND r.startat + r.duration >= CURRENT_TIMESTAMP)
             OR (:fOverdue   = TRUE AND r.state = 'active' AND r.startat + r.duration <  CURRENT_TIMESTAMP) )
        ORDER BY r.startat DESC, r.id DESC
        """,
        countQuery = """
        SELECT COUNT(*) FROM rent r
        WHERE (:spotId IS NULL OR r.spotid = :spotId)
          AND (:clientId IS NULL OR r.clientid = :clientId)
          AND ( (:fCompleted = FALSE AND :fActive = FALSE AND :fOverdue = FALSE)
             OR (:fCompleted = TRUE AND r.state = 'completed')
             OR (:fActive    = TRUE AND r.state = 'active' AND r.startat + r.duration >= CURRENT_TIMESTAMP)
             OR (:fOverdue   = TRUE AND r.state = 'active' AND r.startat + r.duration <  CURRENT_TIMESTAMP) )
        """,
        nativeQuery = true)
    Page<Rent> search(@Param("spotId") Long spotId,
                      @Param("clientId") Long clientId,
                      @Param("fCompleted") boolean fCompleted,
                      @Param("fActive") boolean fActive,
                      @Param("fOverdue") boolean fOverdue,
                      Pageable pageable);
}

public interface RepairRequestRepository extends JpaRepository<RepairRequest, Long>,
                                                  JpaSpecificationExecutor<RepairRequest> {
    boolean existsByInventoryIdAndStatusIn(long inventoryId, Collection<RequestStatusDb> statuses);
    boolean existsByInventoryIdAndStatus(long inventoryId, RequestStatusDb status);
}

public interface TransferRepository extends JpaRepository<Transfer, Long>,
                                             JpaSpecificationExecutor<Transfer> {
    List<Transfer> findAllByIdIn(Collection<Long> ids);
}

public interface PackageItemRepository extends JpaRepository<PackageItem, Long> {
    List<PackageItem> findAllByTransferId(long transferId);
    List<PackageItem> findAllByTransferIdIn(Collection<Long> transferIds);
    boolean existsByTransferIdAndInventoryId(long transferId, long inventoryId);
    boolean existsByInventoryIdAndTransferIdNot(long inventoryId, long transferId);
    boolean existsByInventoryId(long inventoryId);
    long countByTransferId(long transferId);
}

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    @Query(value = """
        SELECT n.id AS id, n.message AS message, n.createdat AS "createdAt",
               a.isread AS "isRead", a.readat AS "readAt"
        FROM notification n
        JOIN addressto a ON a.notificationid = n.id
        WHERE a.employeeid = :employeeId
          AND (:unreadOnly = FALSE OR a.isread = FALSE)
        ORDER BY n.createdat DESC, n.id DESC
        """,
        countQuery = """
        SELECT COUNT(*) FROM notification n
        JOIN addressto a ON a.notificationid = n.id
        WHERE a.employeeid = :employeeId
          AND (:unreadOnly = FALSE OR a.isread = FALSE)
        """,
        nativeQuery = true)
    Page<NotificationRow> findForEmployee(@Param("employeeId") long employeeId,
                                          @Param("unreadOnly") boolean unreadOnly,
                                          Pageable pageable);
}

public interface AddressToRepository extends JpaRepository<AddressTo, Long> {
    Optional<AddressTo> findByEmployeeIdAndNotificationId(long employeeId, long notificationId);
    long countByEmployeeIdAndIsReadFalse(long employeeId);
}
```

#### 5.5.1. `analytics/repository/AnalyticsRepository.java`

Все методы — `@Query(nativeQuery = true)`. Именованные параметры: `:from` (`LocalDateTime`),
`:toExclusive` (`LocalDateTime`), `:fromDate`/`:toDate` (`LocalDate`), `:spotId` (`Long`, null —
без фильтра). Фильтр по точке для связанных таблиц — `EXISTS (SELECT 1 FROM instock s
WHERE s.inventoryid = <alias>.inventoryid AND s.spotid = :spotId)`.

```java
public interface AnalyticsRepository extends Repository<Inventory, Long> {

    @Query(value = """
        SELECT COALESCE(SUM(b.bookingprice), 0)::numeric FROM booking b
        WHERE b.bookingstart >= :from AND b.bookingstart < :toExclusive
          AND (:spotId IS NULL OR EXISTS (SELECT 1 FROM instock s
               WHERE s.inventoryid = b.inventoryid AND s.spotid = :spotId))
        """, nativeQuery = true)
    BigDecimal sumBookingRevenue(@Param("from") LocalDateTime from,
                                 @Param("toExclusive") LocalDateTime toExclusive,
                                 @Param("spotId") Long spotId);

    @Query(value = """
        SELECT COALESCE(SUM(p.price), 0)::numeric FROM purchase p
        WHERE p.date >= :fromDate AND p.date <= :toDate
          AND (:spotId IS NULL OR EXISTS (SELECT 1 FROM instock s
               WHERE s.inventoryid = p.inventoryid AND s.spotid = :spotId))
        """, nativeQuery = true)
    BigDecimal sumPurchases(@Param("fromDate") LocalDate fromDate,
                            @Param("toDate") LocalDate toDate,
                            @Param("spotId") Long spotId);

    @Query(value = """
        SELECT COALESCE(SUM(rr.price), 0)::numeric FROM repairrequest rr
        WHERE rr.status = 'completed' AND rr.completedat >= :from AND rr.completedat < :toExclusive
          AND (:spotId IS NULL OR EXISTS (SELECT 1 FROM instock s
               WHERE s.inventoryid = rr.inventoryid AND s.spotid = :spotId))
        """, nativeQuery = true)
    BigDecimal sumCompletedRepairs(@Param("from") LocalDateTime from,
                                   @Param("toExclusive") LocalDateTime toExclusive,
                                   @Param("spotId") Long spotId);

    @Query(value = """
        SELECT COUNT(*) FROM rent r
        WHERE r.startat >= :from AND r.startat < :toExclusive
          AND (:spotId IS NULL OR r.spotid = :spotId)
        """, nativeQuery = true)
    long countRents(@Param("from") LocalDateTime from,
                    @Param("toExclusive") LocalDateTime toExclusive,
                    @Param("spotId") Long spotId);

    @Query(value = """
        SELECT COUNT(*) FROM booking b
        WHERE b.bookingstart >= :from AND b.bookingstart < :toExclusive
          AND (:spotId IS NULL OR EXISTS (SELECT 1 FROM instock s
               WHERE s.inventoryid = b.inventoryid AND s.spotid = :spotId))
        """, nativeQuery = true)
    long countBookings(@Param("from") LocalDateTime from,
                       @Param("toExclusive") LocalDateTime toExclusive,
                       @Param("spotId") Long spotId);

    @Query(value = """
        SELECT COUNT(*) FROM rent r
        WHERE r.startat + r.duration >= :from AND r.startat + r.duration < :toExclusive
          AND (:spotId IS NULL OR r.spotid = :spotId)
        """, nativeQuery = true)
    long countReturns(@Param("from") LocalDateTime from,
                      @Param("toExclusive") LocalDateTime toExclusive,
                      @Param("spotId") Long spotId);

    @Query(value = """
        SELECT COUNT(*) FROM repairrequest rr
        WHERE rr.createdat >= :from AND rr.createdat < :toExclusive
          AND (:spotId IS NULL OR EXISTS (SELECT 1 FROM instock s
               WHERE s.inventoryid = rr.inventoryid AND s.spotid = :spotId))
        """, nativeQuery = true)
    long countDamages(@Param("from") LocalDateTime from,
                      @Param("toExclusive") LocalDateTime toExclusive,
                      @Param("spotId") Long spotId);

    @Query(value = """
        SELECT COUNT(*) FROM writeoff w
        WHERE w.date >= :fromDate AND w.date <= :toDate
          AND (:spotId IS NULL OR EXISTS (SELECT 1 FROM instock s
               WHERE s.inventoryid = w.inventoryid AND s.spotid = :spotId))
        """, nativeQuery = true)
    long countWriteOffs(@Param("fromDate") LocalDate fromDate,
                        @Param("toDate") LocalDate toDate,
                        @Param("spotId") Long spotId);

    @Query(value = """
        SELECT COUNT(*) FROM purchase p
        WHERE p.date >= :fromDate AND p.date <= :toDate
          AND (:spotId IS NULL OR EXISTS (SELECT 1 FROM instock s
               WHERE s.inventoryid = p.inventoryid AND s.spotid = :spotId))
        """, nativeQuery = true)
    long countPurchases(@Param("fromDate") LocalDate fromDate,
                        @Param("toDate") LocalDate toDate,
                        @Param("spotId") Long spotId);

    @Query(value = """
        SELECT COUNT(*) FROM repairrequest rr
        WHERE rr.status = 'completed' AND rr.completedat >= :from AND rr.completedat < :toExclusive
          AND (:spotId IS NULL OR EXISTS (SELECT 1 FROM instock s
               WHERE s.inventoryid = rr.inventoryid AND s.spotid = :spotId))
        """, nativeQuery = true)
    long countRepairs(@Param("from") LocalDateTime from,
                      @Param("toExclusive") LocalDateTime toExclusive,
                      @Param("spotId") Long spotId);

    @Query(value = """
        SELECT COUNT(*) FROM transfer t
        WHERE (:spotId IS NULL OR t.senderspotid = :spotId OR t.recipientspotid = :spotId)
        """, nativeQuery = true)
    long countTransfers(@Param("spotId") Long spotId);

    @Query(value = """
        SELECT COALESCE(100.0 * COUNT(*) FILTER (WHERE i.state = 'rented')
                        / NULLIF(COUNT(*), 0), 0)::numeric(10,2)
        FROM inventory i
        WHERE (:spotId IS NULL OR EXISTS (SELECT 1 FROM instock s
               WHERE s.inventoryid = i.id AND s.spotid = :spotId))
        """, nativeQuery = true)
    BigDecimal utilizationPercent(@Param("spotId") Long spotId);
}
```

#### 5.5.2. `booking/repository/BookingSpecifications.java` — точные предикаты

`public final class BookingSpecifications` со статическими методами, возвращающими
`Specification<Booking>`; все предикаты комбинируются через `Specification.allOf(...)`.
Бизнес-время — только SQL `CURRENT_TIMESTAMP` (M-18), параметров `:now` нет.

```java
// список (FR-BKG-5): filters = spotId, dateFrom, dateTo, clientId, status
// «мои брони» (FR-BKG-2): filters = clientId (из JWT), status

public static Specification<Booking> spotIs(Long spotId);
// spotId == null -> conjunction()
// EXISTS (SELECT 1 FROM InStock s WHERE s.id.inventoryId = root.get("inventoryId")
//         AND s.id.spotId = :spotId)

public static Specification<Booking> clientIs(Long clientId);
// clientId == null -> conjunction(); иначе cb.equal(root.get("clientId"), clientId)

public static Specification<Booking> overlapsDates(LocalDate dateFrom, LocalDate dateTo);
// dateFrom == null -> нет условия; иначе: bookingEnd   > dateFrom.atStartOfDay()
// dateTo   == null -> нет условия; иначе: bookingStart < dateTo.plusDays(1).atStartOfDay()
// Оба null -> conjunction(). Семантика — «пересечение интервалов» (FR-BKG-5).

public static Specification<Booking> statusIs(BookingStatusApi status);
// status == null -> conjunction()
// UPCOMING:  bookingStart >  CURRENT_TIMESTAMP
// ACTIVE:    bookingStart <= CURRENT_TIMESTAMP AND bookingEnd > CURRENT_TIMESTAMP
// FINISHED:  bookingEnd   <= CURRENT_TIMESTAMP
// через cb.greaterThan(root.<LocalDateTime>get("bookingStart"), cb.currentTimestamp())
```

Сортировка задаётся `PageRequest.of(page, size, Sort.by("bookingStart").ascending()
.and(Sort.by("id").ascending()))` — `sort`-параметр у этих эндпоинтов отсутствует.

`NotificationRow` (интерфейс-проекция, `notification/repository/NotificationRow.java`):

```java
public interface NotificationRow {
    Long getId();
    String getMessage();
    LocalDateTime getCreatedAt();
    @Value("#{target.isRead}") boolean isRead();   // M-04R
    LocalDateTime getReadAt();
}
```

- Алиасы в SQL — **в кавычках** (`"createdAt"`, `"isRead"`, `"readAt"`), иначе PostgreSQL вернёт
  lower-case и проекция не свяжется.
- Альтернатива (равнозначна): метод `boolean getIsRead();` с алиасом `AS "isRead"`.
- `@Value("#{target.isRead}")` обязателен, т.к. Spring Data для `isRead()` без аннотации
  ищет свойство `read`.

### 5.6. `PlpgsqlGateway` — точный контракт

`common/persistence/PlpgsqlGateway.java`, `@Component`.

```java
@Component
public class PlpgsqlGateway {

    public record AvailableInventoryRow(long inventoryId,
                                        InventoryConditionDb condition,
                                        float bookingPercent,
                                        Float spotPrice) {}

    public record StockSummaryRow(long spotId, String spotAddress, long typeId,
                                  String typeName, float size, long availableCount) {}

    public record PurchaseIds(long inventoryId, long purchaseId) {}

    public List<AvailableInventoryRow> getAvailableInventory(long spotId, long typeId, float size,
                                                              LocalDateTime start, LocalDateTime end);
    // SELECT * FROM get_available_inventory(?, ?, ?, ?, ?)   (6-й параметр не передаётся — дефолт 20 минут)

    public List<StockSummaryRow> getAvailableStockSummary(Long spotId);
    // SELECT * FROM get_available_stock_summary(?)          (null допустим)

    public long issueInventoryForRent(long clientId, long inventoryId, long employeeId,
                                      long spotId, Duration duration);
    // CALL issue_inventory_for_rent(?, ?, ?, ?, CAST(? AS interval))
    //   → затем SELECT currval(pg_get_serial_sequence('rent','id'))

    public void returnInventoryFromRent(long rentId, boolean damaged);
    // CALL return_inventory_from_rent(?, ?)

    public PurchaseIds registerInventoryPurchase(long typeId, float size, float bookingPercent,
                                                 float purchasePrice, String source,
                                                 Long spotId, Float rentalPrice);
    // CALL register_inventory_purchase(?, ?, ?, ?, ?, ?, ?, NULL, NULL)
    //   → затем SELECT currval(pg_get_serial_sequence('inventory','id')),
    //                 currval(pg_get_serial_sequence('purchase','id'))
}
```

Правила реализации (обязательные):

1. Каждый метод исполняется внутри `entityManager.unwrap(Session.class).doReturningWork(...)`
   — одно соединение с транзакцией сервиса. Методы вызываются из `@Transactional` методов
   сервисов; сам gateway аннотируется `@Transactional(propagation = REQUIRED)` (по умолчанию,
   C-09) — при прямом вызове из теста создаётся/присоединяется транзакция.
2. `duration` передаётся строкой `duration.getSeconds() + " seconds"` в `CAST(? AS interval)`.
3. `condition` из результата функции читается как `String` и переводится
   `InventoryConditionDb.valueOf(value)` (lower-case метка).
4. `spot_price` (`REAL`, nullable) читается **только** через
   `rs.getObject("spot_price", Float.class)`; `0.0` не подставлять (M-04). То же правило —
   для любого nullable-числа в native-результате.
5. Любой `DataAccessException` переводится `PlpgsqlExceptionTranslator.translate(e)`
   (см. §7.3) до выхода из gateway.
6. Пустой `ResultSet` для `stock-summary` и `availability` — нормальный результат (пустой список).
7. `currval` вызывается **в той же транзакции/сессии** сразу после `CALL`; альтернатива
   (`lastval()`, `RETURNING`) запрещена.

### 5.7. Вспомогательные компоненты хранения

`DbClock` (`common/persistence/DbClock.java`):

```java
@Component
public class DbClock {
    /** SELECT LOCALTIMESTAMP через EntityManager.createNativeQuery — то же соединение/транзакция. */
    public LocalDateTime now();
}
```

**Границы применения (M-18):**

- **Бизнес-время в предикатах/фильтрах** — только SQL `CURRENT_TIMESTAMP`/`LOCALTIMESTAMP`
  внутри запроса (`BookingSpecifications`, `RentRepository.search`, `releaseOrphanBooked`,
  `BookingRepository.existsFutureBooking/isStarted`).
- `DbClock` — **только для отображения и для значений, которые затем записываются в БД**
  (вычисление `booking.status`/`rent.state` в DTO, `from`/`to` dashboard, `timestamp` в `/health`,
  `RefreshTokenExpiresAt`). Значение читается из БД (`LOCALTIMESTAMP`), часовой пояс JVM
  не участвует; в write-транзакции используется то же соединение. `LocalDateTime.now()`
  в прикладном коде запрещён (NFR-13).

`InventoryBatchLoader` (`inventory/repository/InventoryBatchLoader.java`):

```java
public record PlacementRow(long inventoryId, long spotId, String spotAddress, Float price) {}

@Component
public class InventoryBatchLoader {
    public Map<Long, PlacementRow> loadPlacements(Collection<Long> inventoryIds);
    // ровно 3 запроса на страницу, независимо от size:
    //   1) InStockRepository.findAllByIdInventoryIdIn(ids)
    //   2) PricingRepository.findAllByIdInventoryIdIn(ids)
    //   3) RentalSpotRepository.findAllByIdIn(собранные spotId)
    // при нескольких InStock у предмета выбирается строка с минимальным spotId (детерминизм, OQ-20)
}
```

---

## 6. Security contract

### 6.1. `SecurityConfig`

- `@EnableWebSecurity`, `@EnableMethodSecurity(prePostEnabled = true)`, `SessionCreationPolicy.STATELESS`,
  `csrf.disable()`, `formLogin.disable()`, `httpBasic.disable()`, `logout.disable()`.
- Цепочка (порядок важен):

| Матчер | Правило |
|---|---|
| `OPTIONS /**` | `permitAll()` |
| `POST /auth/client/register`, `POST /auth/login`, `POST /auth/refresh` | `permitAll()` |
| `GET /spots/**` | `permitAll()` |
| `GET /inventory-types` | `permitAll()` |
| `GET /stock-summary` | `permitAll()` |
| `GET /health` | `permitAll()` |
| `/v3/api-docs/**`, `/swagger-ui/**`, `/swagger-ui.html` | `permitAll()` |
| `/error` | `permitAll()` (M-14: контейнерный error-dispatch) |
| всё остальное | `authenticated()` |

- `.addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)`
- `.exceptionHandling(e -> e.authenticationEntryPoint(restAuthenticationEntryPoint)
  .accessDeniedHandler(restAccessDeniedHandler))`
- `.cors(Customizer.withDefaults())`.

### 6.2. JWT-бины и `JwtService` (M-09, C-04)

`SecurityConfig` содержит **все** JWT-бины (никаких `@Bean` в `JwtService`):

```java
@Bean
SecretKey jwtSecretKey(AppProperties props);          // props.jwt().secret() UTF-8; ≥ 32 байта

@Bean
JwtEncoder jwtEncoder(SecretKey key);                  // NimbusJwtEncoder.withSecretKey(key).build()

@Bean
JwtDecoder jwtDecoder(SecretKey key);                  // NimbusJwtDecoder.withSecretKey(key)
                                                       //   .macAlgorithm(MacAlgorithm.HS256).build()
```

`JwtAuthenticationConverter` **не создаётся** (M-12R): `SecurityContext` заполняет `JwtFilter`
собственным `AppAuthenticationToken`, authorities строятся вручную (§6.3).

`JwtService` (`common/security/JwtService.java`) — только выдача:

```java
@Component
public class JwtService {
    public String issueAccessToken(AppPrincipal principal);   // JwtEncoder + JwsHeader HS256
    public long accessTtlSeconds();                            // 900
}
```

- Алгоритм HS256 (`MacAlgorithm.HS256`), секрет — UTF-8 байты `app.jwt.secret`.
- Валидация секрета при старте: длина ≥ 32 байт, иначе `IllegalStateException`
  («JWT_SECRET must be at least 32 bytes»).
- Claims: `sub` = `CLIENT:<id>` | `EMPLOYEE:<id>`, `type` = `CLIENT`|`EMPLOYEE`,
  `role` = `CLIENT`|`EMPLOYEE`|`MANAGER`, `position` = `MANAGER`|`CASHIER`|`TECHNICIAN`|(нет),
  `spotId` = number | (нет), `iat`, `exp` (now + 900 c), `iss` = `winter-rental`.
- `expiresIn` в `TokenResponse` = `accessTtlSeconds()` = 900.

### 6.3. `AppPrincipal` и авторизация

```java
public record AppPrincipal(Long id, UserType type, String email, UserRole role,
                           EmployeePositionApi position, Long spotId) implements Principal {
    public String getName();   // "CLIENT:<id>" / "EMPLOYEE:<id>"
}
```

- `UserRole` ∈ `CLIENT, EMPLOYEE, MANAGER`; для `Employee.Position IS NULL` → `EMPLOYEE` (A-4).
- Authorities: `CLIENT → [ROLE_CLIENT]`; `EMPLOYEE → [ROLE_EMPLOYEE]`;
  `MANAGER → [ROLE_MANAGER, ROLE_EMPLOYEE]` (A-1).
- `@PreAuthorize("hasRole('CLIENT')")`, `hasRole('EMPLOYEE')`, `hasRole('MANAGER')`.

### 6.4. `JwtFilter`

Порядок:

1. Нет `Authorization` или он не `Bearer ` → пропустить без ошибки.
2. `JwtDecoder.decode(token)`:
   - успех → `UserDirectory.exists(type, id)`; если пользователь удалён → записать атрибут
     запроса `ru.itmo.is.authError = ErrorCode.UNAUTHORIZED`, аутентификацию не ставить;
     иначе — `AppAuthenticationToken` в `SecurityContext`.
   - `JwtValidationException`/`JwtException`: если причина — истёкший `exp` →
     атрибут `TOKEN_EXPIRED`, иначе `UNAUTHORIZED`. Цепочку **не прерывать** (A-5: на публичных
     путях `Authorization` игнорируется).
3. `RestAuthenticationEntryPoint` читает атрибут и отдаёт 401 с соответствующим `code`
   (`TOKEN_EXPIRED`/`UNAUTHORIZED`), если запрос требует аутентификации.

`UserDirectory` (`common/security/UserDirectory.java`):

```java
@Component
public class UserDirectory {
    public boolean exists(UserType type, long id);
    public Optional<Employee> findEmployee(long id);
    public Optional<Client> findClient(long id);
    public Optional<String> findSpotAddress(Long spotId);
}
```

### 6.5. `CurrentUser`

`@interface CurrentUser` (parameter annotation) + `CurrentUserArgumentResolver implements
HandlerMethodArgumentResolver` (поддерживает `AppPrincipal`), регистрируется в `WebConfig`.
В контроллерах: `@CurrentUser AppPrincipal principal`. `@AuthenticationPrincipal` не использовать.

### 6.6. Пароли и refresh-токены

- `BCryptPasswordEncoder` (strength 10) — единственный бин кодировщика.
- `RefreshTokenService`:

```java
@Component
public class RefreshTokenService {
    public record Generated(String rawToken, String sha256Hex, LocalDateTime expiresAt) {}
    public Generated generate();                    // 32 байта SecureRandom → Base64URL без padding;
                                                   // expiresAt = DbClock.now() + 7 дней
    public String sha256Hex(String rawToken);       // hex, 64 символа, lower-case
}
```

- В БД пишется только `sha256Hex`. Сравнение — по хэшу (`RefreshTokenExpiresAt > now`).
- Ротация при каждом `/auth/refresh`: новый opaque-токен, новый хэш, срок 7 дней.
- Токены и пароли не логируются (NFR-6).

### 6.7. CORS

`CorsConfigurationSource` (бин в `SecurityConfig`):

- `allowedOrigins` = `app.cors.allowed-origins` (split `,`, trim, без пустых)
  \+ всегда `http://localhost:4200`, дедупликация;
- `allowedMethods` = `GET, POST, PUT, PATCH, DELETE, OPTIONS`;
- `allowedHeaders` = `Authorization, Content-Type`;
- `allowCredentials` = `false`; `maxAge` = 3600; `exposedHeaders` — пусто.

---

## 7. Error contract

### 7.1. `ErrorCode`

```java
public enum ErrorCode {
    VALIDATION_ERROR(400), INVALID_CREDENTIALS(401), TOKEN_EXPIRED(401),
    REFRESH_TOKEN_INVALID(401), UNAUTHORIZED(401), FORBIDDEN(403), NOT_FOUND(404),
    EMAIL_TAKEN(409), BOOKING_CONFLICT(409), INVENTORY_NOT_AVAILABLE(409),
    INVENTORY_NOT_ON_SPOT(409), RENT_ALREADY_CLOSED(409), TRANSFER_INVALID_STATE(409),
    REPAIR_INVALID_STATE(409), INTERNAL_ERROR(500);
    public int httpStatus(); public String title();   // "Bad Request", "Conflict", …
}
```

`ApiException extends RuntimeException`:

```java
public class ApiException extends RuntimeException {
    public ApiException(ErrorCode code, String detail);
    public ApiException(ErrorCode code, String detail, List<FieldErrorItem> errors);
    public ErrorCode code(); public String detail(); public List<FieldErrorItem> errors();
}
```

`FieldErrorItem(String field, String message)`.

### 7.2. `GlobalExceptionHandler` — таблица маппинга

| Исключение | HTTP | `code` | `errors[]` |
|---|---|---|---|
| `ApiException` | `code.httpStatus()` | `code` | из исключения (только 400) |
| `MethodArgumentNotValidException` | 400 | `VALIDATION_ERROR` | да (`field` = путь, напр. `items[0].size`) |
| `HandlerMethodValidationException` | 400 | `VALIDATION_ERROR` | да |
| `ConstraintViolationException` | 400 | `VALIDATION_ERROR` | да |
| `BindException` | 400 | `VALIDATION_ERROR` | да |
| `MissingServletRequestParameterException` | 400 | `VALIDATION_ERROR` | да (`field` = имя параметра) |
| `MethodArgumentTypeMismatchException` | 400 | `VALIDATION_ERROR` | да |
| `HttpMessageNotReadableException` (в т.ч. неизвестный enum) | 400 | `VALIDATION_ERROR` | да (`field` = путь, если извлекается, иначе `body`) |
| `NoResourceFoundException` | 404 | `NOT_FOUND` | нет |
| `AccessDeniedException` (`AuthorizationDeniedException`) | 403 | `FORBIDDEN` | нет |
| `AuthenticationException` | 401 | `UNAUTHORIZED` | нет |
| `DataIntegrityViolationException` | см. §7.4 | см. §7.4 | нет |
| `DataAccessException` (pl/pgsql) | см. §7.3 | см. §7.3 | нет |
| `HttpRequestMethodNotSupportedException` | 405 | `VALIDATION_ERROR` | нет (M-01, D-27: `status` = 405) |
| `HttpMediaTypeNotSupportedException` | 415 | `VALIDATION_ERROR` | нет (M-01, D-27: `status` = 415) |
| `Exception` | 500 | `INTERNAL_ERROR` | нет |

`ProblemDetailsFactory`:

```java
public class ProblemDetailsFactory {
    public ProblemDetail create(ErrorCode code, String detail,
                                HttpServletRequest request, List<FieldErrorItem> errors);
    /** Для случаев, когда HTTP-статус не совпадает с «базовым» статусом кода (405/415, M-01). */
    public ProblemDetail create(ErrorCode code, int httpStatus, String detail,
                                HttpServletRequest request, List<FieldErrorItem> errors);
}
```

- `type` = `"about:blank"`, `title` = `HttpStatus.valueOf(httpStatus).getReasonPhrase()`,
  `status` = `httpStatus` (**обязательно совпадает с фактическим HTTP-статусом ответа**, M-01),
  `detail` = текст, `instance` = `request.getRequestURI()` (включая `/api` — context-path),
  `code` = `code.name()`, `errors` — только для 400 (`List<FieldErrorItem>`).
- Для 405/415 используется перегрузка с явным `httpStatus` (405/415), `code = VALIDATION_ERROR`.
- `Content-Type: application/problem+json` (возвращать `ResponseEntity<ProblemDetail>` с этим типом).

### 7.3. `PlpgsqlExceptionTranslator` (C-06, M-10R)

Вход — `DataAccessException`. Сообщение берётся так (порядок):

1. `PSQLException.getServerErrorMessage().getMessage()` (чистое сообщение сервера **без**
   префикса `ERROR:`), если `getServerErrorMessage() != null`;
2. иначе `SQLException.getMessage()`.

`SQLState` — `SQLException.getSQLState()`.

Сообщения — из `step_2/function_*.sql`, `step_2/triggers.sql`. Правила применяются
**строго по порядку**, первое совпадение выигрывает; сравнение —
`Pattern.compile(regex, CASE_INSENSITIVE | UNICODE_CASE).matcher(message).find()` —
**без `^`**: сообщение может прийти с префиксом `ERROR:` или обёрткой драйвера.
Общие подстроки («не найден») стоят **последними**:

| # | SQLState | Regex (поиск по сообщению, без `^`) | `code` |
|---|---|---|---|
| 1 | `P0001` | `Аренда с ID \d+ уже закрыта` | `RENT_ALREADY_CLOSED` |
| 2 | `P0001` | `Инвентарь с ID \d+ не числится на точке проката` | `INVENTORY_NOT_ON_SPOT` |
| 3 | `P0001` | `Инвентарь ID \d+ отсутствует на точке отправителя` | `INVENTORY_NOT_ON_SPOT` |
| 4 | `P0001` | `Инвентарь с ID \d+ поврежден \(damaged\)` | `INVENTORY_NOT_AVAILABLE` |
| 5 | `P0001` | `Инвентарь с ID \d+ недоступен для выдачи` | `INVENTORY_NOT_AVAILABLE` |
| 6 | `P0001` | `Невозможно забронировать неисправный` | `INVENTORY_NOT_AVAILABLE` |
| 7 | `P0001` | `Инвентарь с ID \d+ забронирован другим клиентом` | `BOOKING_CONFLICT` |
| 8 | `P0001` | `Инвентарь имеет статус booked, но подходящая бронь` | `BOOKING_CONFLICT` |
| 9 | `P0001` | `Конфликт времени бронирования` | `BOOKING_CONFLICT` |
| 10 | `P0001` | `Время окончания бронирования` | `VALIDATION_ERROR` |
| 11 | `P0001` | `Инвентарь с ID \d+ не найден` | `NOT_FOUND` |
| 12 | `P0001` | `Аренда с ID \d+ не найдена` | `NOT_FOUND` |
| — | иначе | — | `INTERNAL_ERROR` |

`detail` — сообщение БД как есть, `code` детерминирован (S-4).

Обязательный unit-тест `PlpgsqlExceptionTranslatorTest`:

- `bookedWithoutSuitableBookingIsBookingConflict`: сообщение
  `«Инвентарь имеет статус booked, но подходящая бронь для клиента 7 не найдена»` →
  `BOOKING_CONFLICT` (а **не** `NOT_FOUND`, несмотря на «не найдена»);
- `realPsqlExceptionWithErrorPrefix`: реальный `org.postgresql.util.PSQLException`
  (`new PSQLException("ERROR: Аренда с ID 5 уже закрыта", PSQLState.raise_exception)`) →
  `RENT_ALREADY_CLOSED` (проверяется, что префикс `ERROR:` не мешает);
- `inventoryNotFound` → `NOT_FOUND`; `rentAlreadyClosed` → `RENT_ALREADY_CLOSED`;
  `overlap` → `BOOKING_CONFLICT`; `damaged` → `INVENTORY_NOT_AVAILABLE`;
- неизвестное сообщение → `INTERNAL_ERROR`.

### 7.4. `DbConstraintTranslator`

| Причина | Определение | Результат |
|---|---|---|
| Уникальность email | SQLState `23505` и (`client_email_key` или `ux_employee_email_lower`) | `409 EMAIL_TAKEN` |
| Прочие `23505`, `23503`, `23514` | — | `500 INTERNAL_ERROR` (все входные данные предпроверяются; см. OI-4) |
| `23502` | NOT NULL | `500 INTERNAL_ERROR` |

---

## 8. Web layer contract

### 8.1. Общие типы

```java
public record PageResponse<T>(List<T> content, int page, int size,
                              long totalElements, int totalPages) {
    public static <T> PageResponse<T> of(Page<T> page);
}

public record FieldErrorItem(String field, String message) {}   // common/error

public final class PaginationSupport {
    public static Pageable pageable(int page, int size);                          // без сортировки
    public static Pageable pageable(int page, int size, List<String> sort,
                                    SortWhitelist whitelist);                     // M-17
}

public record SortWhitelist(Map<String,String> propertyByParam, Sort defaultSort) {
    public static final SortWhitelist INVENTORY =
        new SortWhitelist(Map.of("id","id", "size","size", "state","state",
                                 "condition","condition", "wearPercent","bookingPercent"),
                          Sort.by("id").ascending());
    public Sort resolve(List<String> sortParams);   // null/empty → defaultSort
}
```

Правила:

- `page` default 0, `@Min(0)`; `size` default 20, `@Min(1) @Max(100)`;
  `size=101` или `page=-1` → `400 VALIDATION_ERROR`.
- `sort` — только у `GET /inventory`; контроллер принимает
  `@RequestParam(required = false) List<String> sort` (M-17). Семантика (M-01R):
  - параметр **отсутствует** → `defaultSort` (`id,asc`);
  - `?sort=` (пустая строка) → `400 VALIDATION_ERROR` (`field = "sort"`);
  - больше одного значения параметра (`?sort=a&sort=b`) → `400 VALIDATION_ERROR`;
  - одно непустое значение — разбирается по формату ниже.
- Формат `field` или `field,asc` или `field,desc`; `sort=id` эквивалентно `sort=id,asc`.
  Неизвестное поле/направление → `400 VALIDATION_ERROR` (`field = "sort"`).
- `LocalDateTime`/`LocalDate` в query-параметрах парсятся конвертером Spring (ISO-8601:
  `2026-12-10T10:00:00` / `2026-12-10`); невалидный формат →
  `400 VALIDATION_ERROR` (`MethodArgumentTypeMismatchException`).
- Enum в query-параметрах — `*Api`-типы (UPPERCASE). Используется игнорирующий регистр
  конвертер Spring Boot; если в текущей версии он не подхватится — зарегистрировать
  `ConverterFactory<String, Enum<?>>` в `WebConfig` (см. OI-11).
- Контроллеры аннотируются `@Validated` (для валидации `@RequestParam`).
- Деньги в ответах — `BigDecimal` со `scale=2`, `RoundingMode.HALF_UP`.
- Все DTO — `record`, **кроме** `RepairUpdateRequest` (presence-aware класс, §8.3, M-05R);
  `null`-поля не опускаются.

### 8.2. Эндпоинты P0 (строго по `openapi.yaml`)

Все пути указаны **без** префикса `/api` (он добавляется context-path).

#### Auth

| Метод, путь | Роль | Request | Response | Коды |
|---|---|---|---|---|
| `POST /auth/client/register` | П | `ClientRegisterRequest` | `201 TokenResponse` | 400, 409 |
| `POST /auth/login` | П | `LoginRequest` | `200 TokenResponse` | 400, 401 |
| `POST /auth/refresh` | П | `RefreshRequest` | `200 TokenResponse` | 400, 401 |
| `POST /auth/logout` | auth | `RefreshRequest` | `204` | 401 |
| `GET /auth/me` | auth | — | `200 UserResponse` | 401 |

#### Employees / Catalog

| Метод, путь | Роль | Request | Response | Коды |
|---|---|---|---|---|
| `POST /employees` | М | `EmployeeCreateRequest` | `201 EmployeeResponse` | 400, 401, 403, 409 |
| `GET /spots` | П | — | `200 SpotResponse[]` | — |
| `GET /spots/{id}` | П | — | `200 SpotResponse` | 404 |
| `GET /inventory-types` | П | — | `200 InventoryTypeResponse[]` | — |

#### Availability

| Метод, путь | Роль | Params | Response | Коды |
|---|---|---|---|---|
| `GET /spots/{spotId}/availability` | П | `typeId`(обяз.), `size`(обяз.), `start`(обяз.), `end`(обяз.) | `200 AvailabilityItemResponse[]` | 400 |
| `GET /stock-summary` | П | `spotId?` | `200 StockSummaryItemResponse[]` | — |
| `GET /spots/{spotId}/sizes` | П | `typeId`(обяз.) | `200 number[]` | 400, 404 |

#### Inventory

| Метод, путь | Роль | Params / Body | Response | Коды |
|---|---|---|---|---|
| `GET /inventory` | С | `page,size,sort,spotId,typeId,itemSize,state,condition,search` | `200 PageResponse<InventoryItemResponse>` | 400, 401, 403 |
| `GET /inventory/{id}` | С | — | `200 InventoryItemResponse` | 401, 403, 404 |
| `POST /inventory/purchases` | М | `PurchaseRequest` | `201 PurchaseResponse` | 400, 401, 403, 409 |
| `POST /inventory/{id}/write-off` | М | `WriteOffRequest` | `204` | 400, 401, 403, 404, 409 |
| `POST /inventory/{id}/damage` | С | `DamageRequest` | `201 RepairRequestResponse` | 400, 401, 403, 404, 409 |

#### Bookings

| Метод, путь | Роль | Params / Body | Response | Коды |
|---|---|---|---|---|
| `POST /bookings` | К | `BookingCreateRequest` | `201 BookingResponse` | 400, 401, 409 |
| `GET /bookings` | С | `page,size,spotId,dateFrom,dateTo,clientId,status` | `200 PageResponse<BookingResponse>` | 400, 401, 403 |
| `GET /bookings/my` | К | `page,size,status` | `200 PageResponse<BookingResponse>` | 400, 401 |
| `GET /bookings/{id}` | К/С | — | `200 BookingResponse` | 401, 403, 404 |
| `DELETE /bookings/{id}` | К/С | — | `204` | 401, 403, 404, 409 |

#### Rents

| Метод, путь | Роль | Params / Body | Response | Коды |
|---|---|---|---|---|
| `POST /rents` | С | `RentCreateRequest` | `201 RentResponse` | 400, 401, 403, 404, 409 |
| `GET /rents` | С | `page,size,spotId,state,clientId` | `200 PageResponse<RentResponse>` | 400, 401, 403 |
| `GET /rents/my` | К | `page,size,state` | `200 PageResponse<RentResponse>` | 400, 401 |
| `GET /rents/{id}` | К/С | — | `200 RentResponse` | 401, 403, 404 |
| `POST /rents/{id}/return` | С | `ReturnRequest` | `200 ReturnResponse` | 400, 401, 403, 404, 409 |

#### Repairs

| Метод, путь | Роль | Params / Body | Response | Коды |
|---|---|---|---|---|
| `GET /repair-requests` | С | `page,size,status,spotId` | `200 PageResponse<RepairRequestResponse>` | 400, 401, 403 |
| `GET /repair-requests/{id}` | С | — | `200 RepairRequestResponse` | 401, 403, 404 |
| `PATCH /repair-requests/{id}` | М/С | `RepairUpdateRequest` | `200 RepairRequestResponse` | 400, 401, 403, 404, 409 |
| `POST /repair-requests/{id}/complete` | С | — | `200 RepairRequestResponse` | 401, 403, 404, 409 |

#### Transfers

| Метод, путь | Роль | Params / Body | Response | Коды |
|---|---|---|---|---|
| `GET /transfers` | С | `page,size,status,senderSpotId,recipientSpotId` | `200 PageResponse<TransferResponse>` | 400, 401, 403 |
| `GET /transfers/{id}` | С | — | `200 TransferResponse` | 401, 403, 404 |
| `POST /transfers` | М | `TransferCreateRequest` | `201 TransferResponse` | 400, 401, 403, 409 |
| `POST /transfers/{id}/inventory` | С | `TransferItemsRequest` | `200 TransferResponse` | 400, 401, 403, 404, 409 |
| `POST /transfers/{id}/ship` | С | — | `200 TransferResponse` | 401, 403, 404, 409 |
| `POST /transfers/{id}/deliver` | С | — | `200 TransferResponse` | 401, 403, 404, 409 |

#### Analytics / Notifications / System

| Метод, путь | Роль | Params | Response | Коды |
|---|---|---|---|---|
| `GET /analytics/dashboard` | М | `from?,to?,spotId?` | `200 DashboardResponse` | 400, 401, 403 |
| `GET /notifications` | С | `page,size,unreadOnly?` | `200 PageResponse<NotificationResponse>` | 400, 401, 403 |
| `GET /notifications/unread-count` | С | — | `200 UnreadCountResponse` | 401, 403 |
| `POST /notifications/{id}/read` | С | — | `204` | 401, 403, 404 |
| `GET /health` | П | — | `200 HealthResponse` | — |

### 8.3. Request DTO (records + Bean Validation)

```java
public record ClientRegisterRequest(
    @NotBlank @Size(max = 150) String name,
    @NotBlank @Email @Size(max = 150) String email,
    @NotBlank String password) {}

public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}

public record RefreshRequest(@NotBlank String refreshToken) {}

public record EmployeeCreateRequest(
    @NotBlank @Size(max = 150) String name,
    @NotBlank @Email @Size(max = 150) String email,
    @NotBlank String password,
    @NotNull EmployeePositionApi position,
    @NotNull Long spotId) {}

public record PurchaseItemRequest(
    @NotNull Long typeId,
    @NotNull @DecimalMin(value = "0.0", inclusive = false) Float size,
    @NotNull @DecimalMin("0.0") @DecimalMax("100.0") Float bookingPercent,
    @NotNull @DecimalMin("0.0") Float purchasePrice,
    @NotBlank @Size(max = 255) String source,
    Long spotId,
    @DecimalMin("0.0") Float rentalPrice) {}

public record PurchaseRequest(@NotEmpty @Valid List<PurchaseItemRequest> items) {}

public record WriteOffRequest(@NotNull WriteOffReasonApi reason,
                             @Min(0) Integer exploitationDays) {}

public record DamageRequest(@NotBlank String description, Long repairCenterId) {}

public record BookingCreateRequest(@NotNull Long inventoryId,
                                   @NotNull LocalDateTime start,
                                   @NotNull LocalDateTime end) {}

public record RentCreateRequest(@NotNull Long clientId, @NotNull Long inventoryId,
                                @NotNull Long spotId, @Min(1) int durationHours) {}

public record ReturnRequest(boolean damaged, String description) {}

// C-07: presence-aware DTO (класс, не record) — Jackson вызывает setter и при явном null
public class RepairUpdateRequest {
    private Long repairCenterId;          private boolean repairCenterIdPresent;
    private Float price;                  private boolean pricePresent;
    private RequestStatusApi status;      private boolean statusPresent;

    public Long getRepairCenterId();      public boolean isRepairCenterIdPresent();
    public Float getPrice();              public boolean isPricePresent();
    public RequestStatusApi getStatus();  public boolean isStatusPresent();

    // @JsonSetter на каждом: явный null тоже выставляет Present=true
    public void setRepairCenterId(Long value);
    public void setPrice(Float value);
    public void setStatus(RequestStatusApi value);

    public boolean isEmpty();             // ни одно поле не присутствовало
}

public record TransferCreateRequest(@NotNull Long senderSpotId,
                                    @NotNull Long recipientSpotId,
                                    @NotNull @DecimalMin("0.0") Float price,
                                    List<Long> inventoryIds) {}

public record TransferItemsRequest(@NotEmpty List<@NotNull Long> inventoryIds) {}
```

Дополнительные проверки (в сервисе, `400 VALIDATION_ERROR` с точным `field`):

| Правило | `field` |
|---|---|
| пароль 8…72 **байта** UTF-8 | `password` / `newPassword` |
| `end > start` | `end` |
| `rentalPrice` задан без `spotId` | `items[<i>].rentalPrice` |
| `spotId` не существует (purchase) | `items[<i>].spotId` |
| `typeId` не существует (purchase) | `items[<i>].typeId` |
| `from > to` (dashboard) | `from` |
| `start >= end` (availability) | `end` |
| `PATCH /repair-requests` без полей (`isEmpty()`) | `body` |
| `PATCH /repair-requests`: явный `null` в `price` | `price` |
| `PATCH /repair-requests`: явный `null` в `status` | `status` |
| `PATCH /repair-requests`: `price < 0` | `price` |
| `TransferCreateRequest.inventoryIds` содержит дубликаты | `inventoryIds` |
| `TransferItemsRequest.inventoryIds` содержит дубликаты | `inventoryIds` |
| `damaged=true` без `description` | `description` |

Семантика `RepairUpdateRequest` (absent vs `null`), обязательная к реализации:

| Поле | absent | явный `null` | значение |
|---|---|---|---|
| `repairCenterId` | не менять | **очистить** (`NULL`) | проверить существование → иначе `400` |
| `price` | не менять | `400 VALIDATION_ERROR` (`field=price`) | `< 0` → `400`; иначе записать |
| `status` | не менять | `400 VALIDATION_ERROR` (`field=status`) | применить переход (§9/M6) |

Пустое тело (`{}` или тело без полей) → `400 VALIDATION_ERROR`, `field="body"`.
`@Validated`/`@Valid` на классе не используются: валидация — в `RepairService.update`.

### 8.4. Response DTO (точные поля и типы)

```java
public record UserResponse(Long id, UserType type, String name, String email, UserRole role,
                           EmployeePositionApi position, Long spotId, String spotAddress) {}

public record TokenResponse(String accessToken, String refreshToken, String tokenType,
                            int expiresIn, UserResponse user) {}   // tokenType = "Bearer"

public record EmployeeResponse(Long id, String name, String email, EmployeePositionApi position,
                               Long spotId, String spotAddress) {}

public record SpotResponse(Long id, String address) {}
public record InventoryTypeResponse(Long id, String name, Integer durabilityDays) {}

public record AvailabilityItemResponse(Long inventoryId, InventoryConditionApi condition,
                                       Float wearPercent, BigDecimal price) {}

public record StockSummaryItemResponse(Long spotId, String spotAddress, Long typeId,
                                       String typeName, Float size, long availableCount) {}

public record InventoryItemResponse(Long id, Long typeId, String typeName, Float size,
                                    InventoryStateApi state, InventoryConditionApi condition,
                                    Float wearPercent, Long spotId, String spotAddress,
                                    BigDecimal price) {}

public record PurchaseResultResponse(Long inventoryId, Long purchaseId) {}
public record PurchaseResponse(List<PurchaseResultResponse> items) {}

public record BookingResponse(Long id, Long clientId, String clientName, Long inventoryId,
                              String typeName, Float size, Long spotId, String spotAddress,
                              LocalDateTime start, LocalDateTime end, BigDecimal price,
                              BookingStatusApi status) {}

public record RentResponse(Long id, Long clientId, String clientName, Long inventoryId,
                           String typeName, Float size, Long employeeId, String employeeName,
                           Long spotId, String spotAddress, int durationHours,
                           RentStateApi state, LocalDateTime startAt, LocalDateTime dueAt) {}

public record ReturnResponse(Long id, RentStateApi state, InventoryStateApi inventoryState,
                             Long repairRequestId) {}

public record RepairRequestResponse(Long id, Long inventoryId, String typeName, Float size,
                                    Long spotId, Long repairCenterId, String repairCenterAddress,
                                    BigDecimal price, RequestStatusApi status, String description,
                                    LocalDateTime createdAt, LocalDateTime completedAt) {}

public record TransferItemResponse(Long inventoryId, String typeName, Float size) {}

public record TransferResponse(Long id, Long senderSpotId, String senderAddress,
                               Long recipientSpotId, String recipientAddress,
                               BigDecimal price, TransferStatusApi status,
                               List<TransferItemResponse> items) {}

public record NotificationResponse(Long id, String message, LocalDateTime createdAt,
                                   @JsonProperty("isRead") boolean isRead,
                                   LocalDateTime readAt) {}
// M-03: @JsonProperty("isRead") обязателен — страхует от переименования в "read"
// (для record-компонента имя и так isRead, но аннотация фиксирует контракт;
//  если DTO когда-либо станет классом с getter isRead(), имя свойства не изменится).
public record UnreadCountResponse(long count) {}

public record DashboardResponse(LocalDate from, LocalDate to, Long spotId,
                                BigDecimal revenue, BigDecimal expenses, BigDecimal profit,
                                long rentsCount, long bookingsCount, long returnsCount,
                                long damagesCount, long writeOffsCount, long purchasesCount,
                                long repairsCount, long transfersCount,
                                BigDecimal utilizationPercent) {}

public record HealthResponse(String status, String version, LocalDateTime timestamp) {}
```

Правила маппинга:

- `InventoryItemResponse.condition`: `NULL` в БД → `GOOD` (OQ-15).
- `InventoryItemResponse.spotId/spotAddress/price`: текущее размещение; если `InStock` нет
  (предмет в перевозке/списан) — `null`.
- `BookingResponse.spotId/spotAddress`: текущее размещение предмета (OQ-20); `price` — `BookingPrice`.
- `RentResponse.dueAt` = `startAt + duration`; `state` вычисляется (§9/M6).
- `RepairRequestResponse.price` — 0 означает «не оценено» (не «бесплатно»).
- `AvailabilityItemResponse.price` = `spot_price`, может быть `null`.

### 8.5. Соответствие контроллер ↔ сервис (без бизнес-логики в web)

Контроллеры только: валидация DTO, `PaginationSupport`, вызов одного метода сервиса,
`ResponseEntity`. Все проверки прав по точке — в сервисах через `AccessGuard`:

```java
@Component
public class AccessGuard {
    public void requireEmployeeSpot(AppPrincipal p);              // 403, если EMPLOYEE без spotId
    public void requireSameSpot(AppPrincipal p, Long objectSpotId); // MANAGER — всегда ок
    public Long effectiveSpotFilter(AppPrincipal p, Long requestedSpotId); // EMPLOYEE → p.spotId()
}
```

`effectiveSpotFilter` реализует REQ A-2/FR-INV-1: для не-`MANAGER` запрошенный `spotId`
игнорируется, используется `principal.spotId()`; при `null` → `403 FORBIDDEN`.

### 8.6. Сервисные контракты (полные сигнатуры, границы транзакций)

Все сервисы — `@Service`. `@Transactional` — Spring, propagation `REQUIRED`, isolation по умолчанию.
Read-операции — `@Transactional(readOnly = true)`. Публичные методы сервиса принимают/возвращают
только DTO/примитивы (не сущности). Проверки ролей — `@PreAuthorize` на контроллере, проверки
точки — `AccessGuard` внутри метода.

```java
@Service
public class AuthService {
    @Transactional
    public TokenResponse registerClient(ClientRegisterRequest request);
    @Transactional
    public TokenResponse login(LoginRequest request);
    @Transactional
    public TokenResponse refresh(RefreshRequest request);
    @Transactional
    public void logout(AppPrincipal principal, RefreshRequest request);     // 204
    @Transactional(readOnly = true)
    public UserResponse currentUser(AppPrincipal principal);
}

@Service
public class EmployeeService {
    @Transactional
    public EmployeeResponse create(EmployeeCreateRequest request);
}

@Service
public class CatalogService {
    @Transactional(readOnly = true) public List<SpotResponse> listSpots();
    @Transactional(readOnly = true) public SpotResponse getSpot(long id);
    @Transactional(readOnly = true) public List<InventoryTypeResponse> listInventoryTypes();
}

@Service
public class AvailabilityService {
    @Transactional(readOnly = true)
    public List<AvailabilityItemResponse> findAvailable(long spotId, long typeId, float size,
                                                        LocalDateTime start, LocalDateTime end);
    @Transactional(readOnly = true)
    public List<StockSummaryItemResponse> stockSummary(Long spotId);
    @Transactional(readOnly = true)
    public List<Float> spotSizes(long spotId, long typeId);
}

@Service
public class InventoryService {
    @Transactional(readOnly = true)
    public PageResponse<InventoryItemResponse> list(InventorySearchCriteria criteria,
                                                    Pageable pageable, AppPrincipal principal);
    @Transactional(readOnly = true)
    public InventoryItemResponse get(long id, AppPrincipal principal);
    @Transactional
    public void writeOff(long id, WriteOffRequest request);
    @Transactional
    public RepairRequestResponse registerDamage(long id, DamageRequest request,
                                                AppPrincipal principal);
}

@Service
public class PurchaseService {
    @Transactional
    public PurchaseResponse purchase(PurchaseRequest request);
}

@Service
public class BookingService {
    @Transactional
    public BookingResponse create(BookingCreateRequest request, AppPrincipal principal);
    @Transactional(readOnly = true)
    public PageResponse<BookingResponse> listForEmployee(Long spotId, LocalDate dateFrom,
                                                         LocalDate dateTo, Long clientId,
                                                         BookingStatusApi status,
                                                         Pageable pageable, AppPrincipal principal);
    @Transactional(readOnly = true)
    public PageResponse<BookingResponse> my(BookingStatusApi status, Pageable pageable,
                                            AppPrincipal principal);
    @Transactional(readOnly = true)
    public BookingResponse get(long id, AppPrincipal principal);
    @Transactional
    public void cancel(long id, AppPrincipal principal);
}

@Service
public class BookingStateRecalculator {
    // вызывается только внутри транзакции BookingService.cancel
    public void recalculate(long inventoryId);
}

@Service
public class BookingExpiryJob {
    @Transactional
    public void expireBooked();     // @Scheduled(fixedDelayString = "${app.booking.expire-fixed-delay-ms:600000}",
                                    //            initialDelayString = "${app.booking.expire-initial-delay-ms:600000}")
}

@Service
public class RentService {
    @Transactional
    public RentResponse issue(RentCreateRequest request, AppPrincipal principal);
    @Transactional(readOnly = true)
    public PageResponse<RentResponse> list(Long spotId, RentStateApi state, Long clientId,
                                           Pageable pageable, AppPrincipal principal);
    @Transactional(readOnly = true)
    public PageResponse<RentResponse> my(RentStateApi state, Pageable pageable,
                                         AppPrincipal principal);
    @Transactional(readOnly = true)
    public RentResponse get(long id, AppPrincipal principal);
    @Transactional
    public ReturnResponse returnInventory(long id, ReturnRequest request, AppPrincipal principal);
}

@Service
public class RepairService {
    @Transactional(readOnly = true)
    public PageResponse<RepairRequestResponse> list(RequestStatusApi status, Long spotId,
                                                    Pageable pageable, AppPrincipal principal);
    @Transactional(readOnly = true)
    public RepairRequestResponse get(long id, AppPrincipal principal);
    @Transactional
    public RepairRequestResponse update(long id, RepairUpdateRequest request,
                                        AppPrincipal principal);
    @Transactional
    public RepairRequestResponse complete(long id, AppPrincipal principal);
}

@Service
public class TransferService {
    @Transactional(readOnly = true)
    public PageResponse<TransferResponse> list(TransferStatusApi status, Long senderSpotId,
                                               Long recipientSpotId, Pageable pageable,
                                               AppPrincipal principal);
    @Transactional(readOnly = true)
    public TransferResponse get(long id, AppPrincipal principal);
    @Transactional
    public TransferResponse create(TransferCreateRequest request);
    @Transactional
    public TransferResponse addItems(long id, TransferItemsRequest request,
                                     AppPrincipal principal);
    @Transactional
    public TransferResponse ship(long id, AppPrincipal principal);
    @Transactional
    public TransferResponse deliver(long id, AppPrincipal principal);
}

@Service
public class NotificationService {
    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> list(boolean unreadOnly, Pageable pageable,
                                                    AppPrincipal principal);
    @Transactional(readOnly = true)
    public UnreadCountResponse unreadCount(AppPrincipal principal);
    @Transactional
    public void markRead(long notificationId, AppPrincipal principal);
}

@Service
public class AnalyticsService {
    @Transactional(readOnly = true)
    public DashboardResponse dashboard(LocalDate from, LocalDate to, Long spotId);
}
```

`InventorySearchCriteria` (`inventory/web/dto`):

```java
public record InventorySearchCriteria(Long spotId, Long typeId, Float itemSize,
                                      InventoryStateApi state, InventoryConditionApi condition,
                                      String search) {}
```

Правила для `BookingService`:

- `create`: `clientId = principal.id()` (A-3).
- `cancel`: `bookingRepository.isStarted(id)` (SQL `CURRENT_TIMESTAMP`) → `409`; после `delete` +
  `flush` вызвать `bookingStateRecalculator.recalculate(inventoryId)` — **в той же транзакции**.
- `my/list/get`: `status` вычисляется маппером по `dbClock.now()` (только отображение, M-18);
  фильтр — `BookingSpecifications.statusIs(...)` с SQL `CURRENT_TIMESTAMP`.

Правила для `RentService`:

- `issue`: `now` не нужен, `startAt` берётся из БД после процедуры; `employeeId = principal.id()`.
- `list/my/get`: `state` вычисляется по `dbClock.now()` (отображение); фильтр — булевы флаги
  с SQL `CURRENT_TIMESTAMP` в native-запросе (§5.5).

Правила для `TransferService`:

- `create`/`addItems`: дубликаты проверяются до вставки; при `addItems` предпроверка
  «в другой посылке» → `409 INVENTORY_NOT_ON_SPOT`, «нет на точке отправителя» → `409`
  (триггер даст то же самое; предпроверка только для детерминированного `code`).

---

## 9. Модули (порядок реализации, зависимости только назад)

> Каждый модуль обязан: (а) компилироваться отдельно, (б) иметь зелёные тесты своего набора,
> (в) не ломать тесты предыдущих модулей. Команда приёмки — из §10.6.

### M1 — Foundation: build, security-каркас, persistence, `/health`

**Target files:** §3.1, §3.2, §3.3 (все сущности и репозитории),
`inventory/repository/InventoryBatchLoader.java` и `inventory/repository/PlacementRow.java` (M-03R),
`health/*`, `repair/web/dto/RepairRequestResponse.java` **(shared contract, C-02)**,
`repair/mapper/RepairMapper.java` **(shared contract, C-02)**,
`src/test/java/ru/itmo/is/{support/*, m1/*, unit/*}`.

**Dependencies:** нет.

**Responsibilities:**

| # | Что | FR |
|---|---|---|
| 1 | `build.gradle`, `application*.yaml` по §4; `@ConfigurationPropertiesScan` на `IsApplication` (C-05) | NFR-1…3, 15 |
| 2 | Enum-семьи + `EnumBridge` по §5.2 | REQ §8.1 |
| 3 | Сущности и составные ключи по §5.4 | REQ §8.2 |
| 4 | Репозитории по §5.5 (включая `releaseOrphanBooked`) | — |
| 5 | `DbClock` (только отображение), `InventoryBatchLoader` (3 запроса) | NFR-13 |
| 6 | `ErrorCode`, `ApiException`, `ProblemDetailsFactory` (обе перегрузки), `GlobalExceptionHandler`, entry point/denied handler, `PlpgsqlExceptionTranslator` (regex по порядку), `DbConstraintTranslator` | REQ §3.2 |
| 7 | `SecurityConfig` (+`JwtEncoder`/`JwtDecoder`/`SecretKey` бины), `JwtService`, `JwtFilter`, `AppPrincipal`, `AppAuthenticationToken`, `CurrentUser(+resolver)`, `UserDirectory`, `PasswordEncoderConfig`, `AccessGuard` | REQ §1.3, NFR-4…7 |
| 8 | `RefreshTokenService` | NFR-5 |
| 9 | `PlpgsqlGateway` (5 вызовов, `@Transactional(REQUIRED)`) | REQ §6.1 |
| 10 | `GET /health` → `{status:"UP", version: app.health.version, timestamp: DbClock.now()}` | FR-SYS-1 |
| 11 | `OpenApiConfig` (title/version, bearer), `SchedulingConfig`, `WebConfig` | NFR-14 |
| 12 | `RepairRequestResponse` + `RepairMapper` (нужны уже M4 для ответа `POST /inventory/{id}/damage`) | FR-INV-5 |

**Verification criteria:**

1. `.\gradlew.bat clean compileJava` — успех; `.\gradlew.bat bootJar` — jar собирается.
2. `ContextLoadsIT` — контекст поднимается на Testcontainers; `AppProperties` забинжен
   (проверка: `appProperties.jwt().accessTtlSeconds() == 900`, `jwt().secret()` не пуст);
   `GET /api/v3/api-docs` → **200** и содержит `openapi` (критерий C-03).
3. `EntityMappingIT` — для каждой из 17 сущностей: `findAll()` на seed-данных читает строки без
   исключений; `psswrd`, `startat`, `bookingpercent`, `rentalspot`, `type`, `condition` читаются.
4. `EnumPersistenceIT` — 7 enum-полей: JPA-запись → `flush` → native `SELECT` (lower-case метка) →
   повторное чтение. **Недопустимое значение** проверяется только через raw JDBC
   (`UPDATE inventory SET state='bogus'` → `SQLException`), не через JPA (M-07).
5. `IntervalMappingIT` — `Rent.duration` (`PT4H`), `InventoryType.durability` —
   **жёстко 730 дней** для `INTERVAL '2 years'`, `WriteOff.exploitationDuration` (M-12).
   Fallback при провале `@JdbcTypeCode(INTERVAL_SECOND)` (M-09R, порядок обязателен):
   (a) убрать аннотацию и использовать дефолтный маппинг Hibernate `Duration`;
   (b) если и это не работает — собственный `org.hibernate.usertype.UserType<Duration>`
   (или `AttributeConverter<Duration, String>` с `"PT4H"`/`"730D"` и `columnDefinition="interval"`,
   но **без** `AttributeConverter<Duration, Duration>` — такой вариант технически невозможен);
   (c) зафиксировать выбранный вариант в `STATUS.md`. Критерий приёмки неизменен:
   `durabilityDays == 730`, `durationHours == 4`. Схема БД не меняется.
6. `CompositeKeyIT` — `InStock` и `Pricing`: `findById` по обоим ключам; вставка/удаление;
   `new PricingId(inventoryId, spotId)` работает (M-05).
7. `PlpgsqlGatewayIT` — 5 вызовов на seed-данных:
   `getAvailableInventory(1,1,160,now+3d,now+3d+4h)` содержит `inventoryId=2`;
   `getAvailableStockSummary(null)` непустой; **`issueInventoryForRent` выполняется на
   `inventory 5`** (свободный предмет, `spotId=1`), id созданной аренды берётся из `currval`
   (C-01R: на `inventory 1` вызов запрещён — предмет `rented`);
   `returnInventoryFromRent` переводит `Rent.State='completed'`;
   `registerInventoryPurchase` создаёт `Inventory`+`Purchase` и возвращает оба id.
   Методы вызываются **напрямую** из теста (не через сервис): `@Transactional(REQUIRED)`
   создаёт транзакцию; при `RAISE` она откатывается, тест продолжает работу (C-09).
   `spotPrice` при отсутствии `Pricing` — `null`, не `0.0` (M-04).
8. `ErrorMappingTest`, `PlpgsqlExceptionTranslatorTest` (unit, включая C-06 и M-10R-кейсы).
9. `SecuritySmokeIT` — `GET /api/inventory` без токена → `401 application/problem+json` с
   `code=UNAUTHORIZED`; `GET /api/health` → 200; `OPTIONS` preflight (§AC-CROSS-5);
   `GET /api/error` не даёт 401 (M-14, отдаёт 500/404-проблему, но не редирект на вход).
10. `SeedFixtureIT` — `inventory 1` = `rented`, `inventory 5` = `available` (C-01R);
    `GET /api/v3/api-docs` уже проверен в п.2.
11. `JwtServiceTest` — claims `sub/type/role/position/spotId/iat/exp`, TTL 900, HS256.

**Risks:** версия springdoc 3.x под Boot 4 (C-03 — при нерезолве это **блокер**, версия
не меняется молча); `@JdbcTypeCode(NAMED_ENUM)`/`INTERVAL_SECOND` (fallback — §5.2/§5.3);
`@ConfigurationPropertiesScan` обязателен, иначе `AppProperties` не забиндится (C-05).

---

### M2 — Auth + Employees (create)

**Target files:** `auth/**`, `employee/web/**`, `employee/service/**`, `employee/mapper/**`,
`src/test/java/ru/itmo/is/m2/**`.

**Dependencies:** M1.

**Responsibilities:**

| FR | Логика |
|---|---|
| FR-AUTH-1 | `registerClient`: проверка email по `Client` **и** `Employee` (case-insensitive) → `409 EMAIL_TAKEN`; `password` 8…72 байта UTF-8; BCrypt; создать `Client`; выдать пару токенов; сохранить хэш refresh + срок. `201`. |
| FR-AUTH-2 | `login`: сначала `Employee` (`lower(email)`, `passwordhash IS NOT NULL`), затем `Client`; BCrypt; при провале — всегда `401 INVALID_CREDENTIALS`; успех — перезапись refresh (одна сессия), `expiresIn=900`. |
| FR-AUTH-3 | `refresh`: SHA-256 hex; поиск сначала `Employee`, затем `Client`, `refreshtokenexpiresat > now`; иначе `401 REFRESH_TOKEN_INVALID`; ротация. |
| FR-AUTH-4 | `logout`: access обязателен; если хэш совпал — обнулить `RefreshTokenHash` и `RefreshTokenExpiresAt`; всегда `204` (OQ-2). |
| FR-AUTH-5 | `me`: перечитать по `sub`, удалён → `401 UNAUTHORIZED`; `spotAddress` — адрес точки (для клиента `null`). |
| FR-EMP-1 | `create`: роль MANAGER; проверки §8.3; `position` → `*Db` lower-case; `spotId` существует → иначе `400 VALIDATION_ERROR` (`field=spotId`); email уникален (`409`); BCrypt. `201`. |

Правила:

- Роль/position: `manager → MANAGER`; `cashier|technician → EMPLOYEE`; `null → EMPLOYEE` (A-4).
- `TokenResponse.tokenType = "Bearer"`, `expiresIn = 900`.
- `UserResponse.position` — `EmployeePositionApi` (для клиента `null`).
- Пароль/токены не логируются.

**Verification criteria:** AC-AUTH-1…AC-AUTH-6, AC-EMP-1…AC-EMP-3 (полный список — §10.5).
Дополнительно: `POST /auth/logout` с несовпадающим refresh → `204`, хэш не изменился.

**Risks:** коллизия email клиента/сотрудника (OQ-1 — сотрудник имеет приоритет);
`@Email` не ограничивает длину — нужен `@Size(max=150)`; BCrypt-лимит 72 **байта** —
проверять в сервисе, не только в аннотации.

---

### M3 — Catalog (P0 read) + Availability

**Target files:** `catalog/web/**`, `catalog/service/**`, `catalog/mapper/**`,
`availability/**`, `src/test/java/ru/itmo/is/m3/**`.

**Dependencies:** M1 (репозитории, `PlpgsqlGateway`), M2 (тестовые токены). Формально для
компиляции достаточно M1; модуль выполняется после M2.

**Responsibilities:**

| FR | Логика |
|---|---|
| FR-CAT-1 | `GET /spots`: `findAllByOrderByIdAsc()`, без пагинации. |
| FR-CAT-2 | `GET /spots/{id}`: `404 NOT_FOUND`. |
| FR-CAT-6 | `GET /inventory-types`: `findAllByOrderByNameAsc()`; `durabilityDays` = `duration.toDays()` или `null`. |
| FR-AVL-1 | `findAvailable`: обязательные параметры (400 при отсутствии/невалидном); `start >= end` → `400 VALIDATION_ERROR` (предпроверка до вызова функции, `field="end"`); вызов `getAvailableInventory`; маппинг `condition` → `*Api`, `wearPercent = bookingPercent`, `price` = `spotPrice` (`BigDecimal`, `null` допустим). `404` не возвращается. |
| FR-AVL-2 | `stockSummary`: `getAvailableStockSummary(spotId)`. |
| FR-AVL-3 | `sizes`: сначала `RentalSpotRepository.existsById` → иначе `404`; затем `InventoryRepository.findDistinctSizes(spotId, typeId)`; `typeId` обязателен (`400`). |

**Verification criteria:** AC-CAT-1, AC-CAT-2, AC-AVL-1…AC-AVL-5.

**Risks:** `size` — `REAL`, сравнение `Float` с параметром запроса требует точного совпадения
(в демо-данных 155/160/170/175 — представимы точно); `availability` не возвращает `404`
(пустой массив — норма); исключение функции «конец раньше начала» переводится в `400`.

---

### M4 — Inventory (P0)

**Target files:** `inventory/web/**`, `inventory/service/**`, `inventory/mapper/**`,
`inventory/repository/InventorySpecifications.java`, `src/test/java/ru/itmo/is/m4/**`.

**Dependencies:** M1 (сущности, репозитории, `PlpgsqlGateway`, `RepairRequestResponse` +
`RepairMapper`), M2 (тестовые токены), M3 (данные каталога в тестах). Компиляционно — M1.

**Forward-зависимостей нет:** ответ `POST /inventory/{id}/damage` — `RepairRequestResponse`
из M1 (C-02), а не из M6.

**Responsibilities:**

| FR | Логика |
|---|---|
| FR-INV-1 | `list`: `AccessGuard.requireEmployeeSpot` для не-MANAGER; `spotId` принудительно = `principal.spotId()`; `state/condition` → `*Db`; `search` → ILIKE `InventoryType.Name` (OQ-6) через `exists`-подзапрос; `itemSize` — точное равенство `size`; `sort` — §8.1; `Specification` + `Pageable`. Маппинг: типы (1 запрос на страницу) + `InventoryBatchLoader` (3 запроса). |
| FR-INV-2 | `get`: `404`; не-MANAGER и предмет не на его точке → `403 FORBIDDEN`; `condition=null → GOOD`. |
| FR-INV-3 | `purchase`: MANAGER; валидации §8.3 (включая `typeId` → `400`); для каждого элемента — `registerInventoryPurchase`; порядок результата = порядок запроса; любая ошибка → откат (единая транзакция). |
| FR-INV-4 | `writeOff`: `404`; предпроверка `409 INVENTORY_NOT_AVAILABLE`, если `state ∈ {rented, in_transfer, written_off}` (OQ-8); JPA insert `WriteOff` (`exploitationDuration = days*1 day`, `reason` → `*Db`); триггер `trg_process_writeoff` делает остальное; `204`. |
| FR-INV-5 | `damage`: `404`; не-MANAGER → только своя точка (`403`); `409 REPAIR_INVALID_STATE`, если есть открытая заявка (`pending`/`in_progress`) **или** `state ∈ {rented, in_transfer, written_off}` (OQ-8); `repairCenterId` существует → иначе `400`; эффект: `Inventory.condition=damaged`, `state=needs_repair`, `RepairRequest(price=0, status=pending, description, createdAt=DB now)`. `201` + `refresh` для `createdAt`; ответ маппится `RepairMapper` (M1). |

**Verification criteria:** AC-INV-1…AC-INV-5; AC-CROSS-6 (частично: невалидный второй элемент
purchase не создаёт первый); AC-CROSS-7 для `/inventory` — **постоянное число SQL-запросов
независимо от `size`**: content + count + `inventorytype` + `instock` + `pricing` + `rentalspot`
= **6** (M-06).

**Risks:** `WriteOff` insert должен идти через JPA (триггер обязан сработать);
`exploitationDays=null` → `exploitationduration IS NULL`; `DamageRequest.repairCenterId`
проверяется до вставки (иначе FK → 500); предмет может быть без `InStock` — возвращать `null`-поля.

---

### M5 — Bookings (P0) + компенсации №1, №2

**Target files:** `booking/**`, `src/test/java/ru/itmo/is/m5/**`.

**Dependencies:** M1 (сущности, репозитории, `InventoryBatchLoader`), M2 (principal/токены),
M4 (тестовые данные инвентаря). Компиляционно — M1, M2.

**Responsibilities:**

| FR | Логика |
|---|---|
| FR-BKG-1 | Порядок проверок: (1) `end > start`, иначе `400` (`field=end`); (2) предмет существует → иначе `404`; (3) `state ∈ {needs_repair, in_repair, written_off}` или `condition=damaged` → `409 INVENTORY_NOT_AVAILABLE`; (4) пересечение ±20 мин → `409 BOOKING_CONFLICT`; (5) нет `Pricing` для (предмет, текущая точка) → `400 VALIDATION_ERROR` (`field=inventoryId`, OQ-10); (6) `price = dailyRate * max(1, ceil(часы/24))`, scale 2 HALF_UP; (7) JPA insert `Booking` (`clientId` из JWT) → триггер `trg_validate_booking` ставит `booked`. `201`, `status` вычисляется (`start > now → UPCOMING`, `start <= now < end → ACTIVE`, иначе `FINISHED`). |
| FR-BKG-2 | `my`: только `clientId` из JWT; фильтр по вычисленному `status` — предикаты `BookingSpecifications.statusIs(...)` c SQL `CURRENT_TIMESTAMP`; сортировка `start asc, id asc`. |
| FR-BKG-3 | `get`: `404`; CLIENT — только своя (`403`); EMPLOYEE — только своя точка через `InStock` (`403`); MANAGER — без ограничений. |
| FR-BKG-4 | `cancel`: права как BKG-3; `start <= now` (сравнение в SQL) → `409 BOOKING_CONFLICT`; JPA delete + `flush`; затем компенсация №1 (§6.3): нет броней с `bookingEnd > CURRENT_TIMESTAMP` и `state ∉ {rented, needs_repair, in_repair, in_transfer, written_off}` → `available`; иначе при будущих бронях и `state=booked` — оставить `booked`. |
| FR-BKG-5 | `list`: не-MANAGER — `principal.spotId()` (через `InStock`); `dateFrom/dateTo` — пересечение (`bookingStart < dateTo+1day` и `bookingEnd > dateFrom`); `status` — `BookingSpecifications.statusIs`; `clientId` — точный; сортировка `start asc, id asc`. |
| Компенсация №2 | `BookingExpiryJob.expireBooked()` вызывает `InventoryRepository.releaseOrphanBooked()` (C-08) в отдельной транзакции; `@Scheduled(fixedDelayString="${app.booking.expire-fixed-delay-ms:600000}", initialDelayString="${app.booking.expire-initial-delay-ms:600000}")`. |

**Verification criteria:** AC-BKG-1…AC-BKG-5; **`BookingListIT` — FR-BKG-5** (фильтры
`spotId/dateFrom/dateTo/clientId/status`, ограничение точки для не-MANAGER) (M-16);
AC-CROSS-7 для `/bookings`; `BookingExpiryJobIT` — прямой вызов метода снимает `booked`
только там, где нет будущих броней, и **не трогает** `rented`/`needs_repair`.

**Risks:** предпроверка пересечения должна использовать **ту же** формулу, что триггер
(`±20 минут`), иначе код расходится с БД; `BookingPrice` обязателен до insert;
удаление брони через `deleteById` без `flush` может не пересчитать состояние — явный `flush`
перед компенсацией; `bookingStart` в прошлом не запрещён (OQ-10).

---

### M6 — Rents (P0) + Repairs (P0)

**Target files:** `rent/**`, `repair/web/RepairController.java`, `repair/web/dto/RepairUpdateRequest.java`,
`repair/service/RepairService.java`, `repair/repository/RepairSpecifications.java` (M-02R),
`src/test/java/ru/itmo/is/m6/**`.
(`RepairRequestResponse`/`RepairMapper` созданы в M1, C-02.)

**Dependencies:** M1, M2, M5 (пересчёт состояний, пересечения).

**`RepairSpecifications` (M-02R):** `public final class RepairSpecifications` со статическими
методами:

```java
public static Specification<RepairRequest> statusIs(RequestStatusApi status);
// status == null -> conjunction(); иначе cb.equal(root.get("status"), EnumBridge.toDb(status, RequestStatusDb.class))

public static Specification<RepairRequest> onSpot(Long spotId);
// spotId == null -> conjunction()
// EXISTS (SELECT 1 FROM InStock s WHERE s.id.inventoryId = root.get("inventoryId")
//         AND s.id.spotId = spotId)
```

Комбинируются `Specification.allOf(statusIs(...), onSpot(effectiveSpotId))`; сортировка —
`Sort.by("createdAt").descending().and(Sort.by("id").descending())`.

**Responsibilities:**

| FR | Логика |
|---|---|
| FR-RNT-1 | `issue`: `durationHours >= 1` (`400`); `clientId`, `inventoryId`, `spotId` существуют (`404`); не-MANAGER: `spotId == principal.spotId()` иначе `403`; `employeeId` из JWT; `issueInventoryForRent`; после вызова — прочитать `Rent` по `currval`-id; ответ: `state=ACTIVE`, `startAt` из БД, `dueAt = startAt + duration`. Ошибки процедуры → §7.3. |
| FR-RNT-2 | `list`: не-MANAGER — `spotId = principal.spotId()`; `state` — вычисляемый: `completed → COMPLETED`, `active && now > startAt+duration → OVERDUE`, иначе `ACTIVE`; фильтр в SQL (§5.5 `RentRepository.search`); сортировка `startAt desc, id desc`. |
| FR-RNT-3 | `my`: только `clientId` из JWT; тот же фильтр `state`. |
| FR-RNT-4 | `get`: `404`; CLIENT — только своя (`403`); EMPLOYEE — только своя точка (`403`). |
| FR-RNT-5 | `returnInventory`: `404`; точка аренды = `rent.spotId` (не-MANAGER → `403`); `state=completed` → `409 RENT_ALREADY_CLOSED`; `damaged=true` требует непустой `description` (`400`); вызов `returnInventoryFromRent`; перечитать `Rent`/`Inventory`; при `damaged` создать `RepairRequest(repairCenterId=null, price=0, status=pending, description, createdAt=DB now)` → `repairRequestId`. `200 ReturnResponse`. |
| FR-REP-1 | `list`: не-MANAGER — заявки на предметы своей точки (через `InStock`); `status` фильтр; сортировка `createdAt desc, id desc`. |
| FR-REP-2 | `get`: `404`; `403` вне своей точки. |
| FR-REP-3 | `update`: presence-aware DTO (C-07): `request.isEmpty()` → `400` (`field=body`); явный `null` в `price`/`status` → `400`; `price >= 0`; `repairCenterId` существует; переходы: `PENDING→IN_PROGRESS`, `PENDING→CANCELLED`, `IN_PROGRESS→CANCELLED`; `COMPLETED` и любой другой переход → `409 REPAIR_INVALID_STATE`; при входе в `IN_PROGRESS` — `Inventory.state=in_repair` (OQ-8); `403` вне точки. |
| FR-REP-4 | `complete`: `404`; `403`; `status ∉ {pending, in_progress}` → `409 REPAIR_INVALID_STATE`; `status=completed`, `completedAt=DB now`; `Inventory.condition=good`; `state = booked`, если есть бронь с `bookingEnd > CURRENT_TIMESTAMP`, иначе `available`. |

**Verification criteria:** AC-RNT-1…AC-RNT-6, AC-REP-1…AC-REP-4; `RepairUpdatePresenceIT`
(absent vs `null` по §8.3, пустое тело → `400 field=body`).

**Risks:** `currval` работает только на том же соединении (см. §2.4); после `CALL`
нельзя полагаться на кэш первого уровня — читать `Rent` заново (`findById` + `refresh`);
`return_inventory_from_rent` не создаёт `RepairRequest` — это делает сервис;
`createdAt` заявки приходит из DEFAULT — нужен `refresh`.

---

### M7 — Transfers (P0) + Notifications (P0)

**Target files:** `transfer/**`, `notification/**`, `src/test/java/ru/itmo/is/m7/**`.

**Dependencies:** M1, M2, M4 (размещение), M6 (тестовые данные аренды/ремонта).

**Границы итерации (M-19):** FR-TRF-7 (`DELETE /transfers/{id}/inventory/{inventoryId}`)
и FR-TRF-8 (`POST /transfers/{id}/cancel`) — **P1**, в этой итерации **не реализуются**;
маршруты отсутствуют (404 от контейнера), заглушек нет. `TransferController` содержит только
`list/get/create/addItems/ship/deliver`.

**Responsibilities:**

| FR | Логика |
|---|---|
| FR-TRF-1 | `list`: MANAGER — все; иначе `senderSpotId = principal.spotId OR recipientSpotId = principal.spotId`; `status` фильтр; сортировка `id desc`. |
| FR-TRF-2 | `get`: `404`; `403`, если не-MANAGER не отправитель и не получатель. `items` — из `Package` + `Inventory` + `InventoryType`. |
| FR-TRF-3 | `create`: MANAGER; точки существуют и различаются (`400`); `price >= 0`; `status=CREATED`; дубликаты `inventoryIds` → `400`; при `inventoryIds` — JPA insert в `Package` по одному (триггер `trg_package_add_item` снимает с точки отправителя и ставит `in_transfer`); любая ошибка → откат всего запроса. |
| FR-TRF-4 | `addItems`: `404`; не-MANAGER — только точка-отправитель (`403`); `status != CREATED` → `409 TRANSFER_INVALID_STATE`; предмет существует (`404`); дубликат в запросе или уже в этой посылке → `400`; предмет в другой посылке или не на точке отправителя → `409 INVENTORY_NOT_ON_SPOT`; insert `Package` → триггер. `200`. |
| FR-TRF-5 | `ship`: `status != CREATED` → `409 TRANSFER_INVALID_STATE`; пустая посылка (`countByTransferId == 0`) → `409 TRANSFER_INVALID_STATE` (OQ-8); `403` вне точки отправителя; `status=IN_TRANSIT`. |
| FR-TRF-6 | `deliver`: `status != IN_TRANSIT` → `409`; не-MANAGER — только точка-получатель (`403`); `status=DELIVERED` → триггер переносит `InStock` и ставит `available`. |
| FR-NTF-1 | `list`: только `AddressTo.EmployeeID = principal.id`; `unreadOnly`; сортировка `createdAt desc, id desc`; `isRead/readAt` — из `AddressTo`. |
| FR-NTF-2 | `unread-count`: `countByEmployeeIdAndIsReadFalse`. |
| FR-NTF-3 | `read`: `AddressTo` по (employeeId, notificationId) отсутствует → `404`; иначе `isRead=true`, `readAt=DB now`; повтор — `204` без изменения `readAt`. |

**Verification criteria:** AC-TRF-1…AC-TRF-4, AC-NTF-1…AC-NTF-3.

**Risks:** триггер `trg_package_add_item` удаляет `InStock` — проверка «на точке отправителя»
в сервисе должна выполняться **до** вставки каждой строки (после первой вставки предмет уже не
в `InStock`); `TransferStatus` меняется через JPA-сущность (`dirty checking`), а не native update,
иначе триггер не сработает; `PackageItem` не имеет уникальности — дубликаты ловит сервис.

---

### M8 — Analytics dashboard (P0) + интеграционная полировка

**Target files:** `analytics/**`, `src/test/java/ru/itmo/is/m8/**`, правки `OpenApiConfig`
(при необходимости), `STATUS.md`.

**Dependencies:** M1…M7.

**Responsibilities:**

| FR | Логика |
|---|---|
| FR-ANL-1 | Только MANAGER. `from` default = первый день текущего месяца, `to` default = текущая дата (`DbClock`); `from > to` → `400 VALIDATION_ERROR`. Формулы — §11 D-ANL. Все суммы — `BigDecimal` scale 2 HALF_UP. |
| Сквозное | AC-CROSS-1…AC-CROSS-7: единый формат ошибок, пагинация, форматы дат, UPPERCASE enum, CORS preflight, атомарность, отсутствие N+1. |
| Документация | `/api/v3/api-docs` → 200. **NFR-14 сужен (M-20):** тестами проверяются пути, роли, коды ответов и поля P0-DTO (по §8.2–§8.4); сравнение `openapi.yaml` с сгенерированным документом **не выполняется**. |

**Verification criteria:** AC-ANL-1; AC-CROSS-1…AC-CROSS-7; финальный `clean build` + `test`;
`AtomicityIT` использует `@MockitoSpyBean` — доступен благодаря
`testImplementation 'org.springframework.boot:spring-boot-starter-test'` (C-11).

**Risks:** `SUM(REAL)::numeric` и `COALESCE` обязательны (иначе `null`/`double`);
`transfersCount` не фильтруется по дате (её нет); `utilizationPercent` при нулевом парке — `0.00`;
все суммы — `HALF_UP` scale 2.

---

## 10. Test strategy

### 10.1. Инфраструктура

`src/test/java/ru/itmo/is/support/PostgresSupport.java`:

- `PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16")
   .withDatabaseName("winter_rental").withUsername("test").withPassword("test")`.
- Стартует **один раз на JVM** в статическом инициализаторе (singleton; не `@Container`,
  не `@Testcontainers` — иначе перезапуск на класс).
- **Bootstrap внутри контейнера** (`execInContainer`), НЕ через `/docker-entrypoint-initdb.d`
  (гонка с wait-strategy) и НЕ через `psql` хоста.

Порядок и монтирование (`withCopyFileToContainer(MountableFile.forHostPath(...), "/scripts/NN_...")`):

| Контейнерный путь | Источник (от `step_3/`) | Аргумент psql |
|---|---|---|
| `/scripts/10_ddl.sql` | `../step_2/ddl.sql` | `-f` |
| `/scripts/11_triggers.sql` | `../step_2/triggers.sql` | `-f` |
| `/scripts/12_function_1.sql` … `/scripts/16_function_5.sql` | `../step_2/function_1..5.sql` | `-f` |
| `/scripts/17_index.sql` | `../step_2/index.sql` | `-f` |
| `/scripts/18_dml.sql` | `../step_2/dml.sql` | `-f` |
| `/scripts/20_migration.sql` | `db/01_migration.sql` | `-f` |
| `/scripts/21_seed.sql` | `db/02_seed.sql` | `-f` |

Выполнение каждого файла:

```java
var result = POSTGRES.execInContainer(
    "psql", "-v", "ON_ERROR_STOP=1", "-U", POSTGRES.getUsername(),
    "-d", POSTGRES.getDatabaseName(), "-f", "/scripts/" + name);
if (result.getExitCode() != 0) throw new IllegalStateException(name + " failed: "
    + result.getStderr() + result.getStdout());
```

Поиск файлов: `Path.of("..").resolve("step_2/ddl.sql").toAbsolutePath().normalize()`;
если не существует — `Path.of("..", "..").resolve(...)`; если и там нет — падение с сообщением
«run tests from step_3». Рабочий каталог Gradle-тестов — `step_3` (дефолт).

### 10.2. `AbstractIntegrationTest` (M-13)

Выбор стандарта: **`TestRestTemplate`** с полными URL `/api/...` (`webEnvironment = RANDOM_PORT`).
`MockMvc` не используется (иначе пришлось бы вручную задавать `contextPath("/api")` и терять
проверку реального сервлет-контура).

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public abstract class AbstractIntegrationTest {

    @Autowired protected TestRestTemplate rest;
    @Autowired protected DataSource dataSource;

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", PostgresSupport::jdbcUrl);          // jdbc:postgresql://host:port/winter_rental
        r.add("spring.datasource.username", PostgresSupport::username);
        r.add("spring.datasource.password", PostgresSupport::password);
        r.add("spring.datasource.hikari.connection-init-sql", () -> "SET search_path TO public");
        r.add("spring.jpa.properties.hibernate.default_schema", () -> "public");
    }

    @BeforeEach
    void resetDatabase() { /* ResourceDatabasePopulator: classpath:db/reset.sql */ }

    protected String url(String path) { return "/api" + path; }   // path начинается с '/'
}
```

- **Никакого `@Transactional` на тестах.** Причина: ошибка pl/pgsql (`RAISE EXCEPTION`) переводит
  транзакцию PostgreSQL в состояние aborted — последующие проверки в том же тесте невозможны.
  Каждый HTTP-вызов идёт своей транзакцией, как в продакшене.
- Изоляция — `reset.sql` перед каждым тестом.
- **Прямой вызов `PlpgsqlGateway` из теста разрешён** (C-09): gateway аннотирован
  `@Transactional(REQUIRED)`, поэтому тестовый вызов открывает собственную транзакцию;
  при `RAISE` она откатывается, а тест продолжает работу и может проверять состояние БД.
- `ApiTestClient` — обёртка над `TestRestTemplate`: `login(email,password)`,
  `withToken(role)`, `exchange(method, path, body, status)`, возвращает `ResponseEntity<String>`
  и распарсенный `JsonNode`; все пути — через `url("/...")` → `/api/...`.
- `TestTokens` — константы демо-логинов.

### 10.3. Seed и `src/test/resources/db/reset.sql` (C-01)

#### 10.3.0. Обязательное изменение `db/02_seed.sql` (выполняет engineer в M1)

`architect` не имеет прав на `db/`; ниже — точный фрагмент, который **обязан** добавить
`engineer` в конец `db/02_seed.sql` (перед `COMMIT;`). Назначение: гарантировать в чистом seed
**свободный** предмет для сценариев брони/выдачи (`id=5` на чистой БД), не ломая существующие.

```sql
-- Available item on spot 1 (P0: booking/rent scenarios). Idempotent.
INSERT INTO Inventory (Type, Size, State, Condition, BookingPercent)
SELECT 1, 155.0, 'available', 'good', 5.0
WHERE NOT EXISTS (
    SELECT 1 FROM Inventory i
    WHERE i.Type = 1 AND i.Size = 155.0 AND i.State = 'available'
      AND i.BookingPercent = 5.0
);

INSERT INTO InStock (SpotID, InventoryID)
SELECT 1, i.ID FROM Inventory i
WHERE i.Type = 1 AND i.Size = 155.0 AND i.BookingPercent = 5.0
  AND NOT EXISTS (SELECT 1 FROM InStock s WHERE s.SpotID = 1 AND s.InventoryID = i.ID);

INSERT INTO Pricing (InventoryID, SpotID, Price)
SELECT i.ID, 1, 1500.0 FROM Inventory i
WHERE i.Type = 1 AND i.Size = 155.0 AND i.BookingPercent = 5.0
  AND NOT EXISTS (SELECT 1 FROM Pricing p WHERE p.SpotID = 1 AND p.InventoryID = i.ID);
```

Требования к результату (проверяется `SeedFixtureIT`): после чистого `00_setup.sql`/bootstrap
существует ровно одна строка `Inventory` с `Type=1, Size=155, State='available',
Condition='good', BookingPercent=5.0`, она в `InStock(SpotID=1)` и `Pricing(SpotID=1, Price=1500.0)`.

#### 10.3.1. `reset.sql` — точное содержимое

Выполняется `ResourceDatabasePopulator` перед каждым тестом (одним файлом).

1. Очистка:

```sql
TRUNCATE TABLE addressto, notification, package, transfer, repairrequest, writeoff,
               purchase, rent, booking, pricing, instock, inventory, employee, client,
               repaircenter, rentalspot, inventorytype, demandforecast, opponentprices,
               opponents RESTART IDENTITY CASCADE;
```

2. Вставки — **всегда с явным списком колонок** (M-11). Значения фиксированы:

```sql
INSERT INTO rentalspot (id, address) VALUES
 (1,'ул. Горная, 15 (Курорт Альфа)'),
 (2,'ул. Снежная, 42 (Курорт Бета)'),
 (3,'ул. Ветреная, 7 (Курорт Гамма)');            -- AC-TRF-4: третья точка

INSERT INTO inventorytype (id, name, durability) VALUES
 (1,'Сноуборд жесткий', INTERVAL '2 years'),
 (2,'Лыжи горные',      INTERVAL '3 years'),
 (3,'Шлем защитный',    INTERVAL '5 years');

INSERT INTO client (id, name, email, psswrd) VALUES
 (1,'Иван Иванов',   'ivan.i@example.com', :bcrypt),
 (2,'Анна Смирнова', 'anna.s@example.com', :bcrypt),
 (3,'Демо Клиент',   'client@demo.ru',     :bcrypt);

INSERT INTO repaircenter (id, address) VALUES (1,'Промзона, ангар 4');

INSERT INTO employee (id, name, position, rentalspot, email, passwordhash) VALUES
 (1,'Петр Васильев',  'cashier',    1, 'cashier@demo.ru',    :bcrypt),
 (2,'Елена Морозова', 'manager',    2, 'manager@demo.ru',    :bcrypt),
 (3,'Демо Техник',    'technician', 1, 'technician@demo.ru', :bcrypt);

INSERT INTO inventory (id, type, size, state, condition, bookingpercent) VALUES
 (1, 1, 155.0, 'rented',     'good',    10.0),   -- C-01R: предмет отдан в аренду (rent 1)
 (2, 1, 160.0, 'available',  'good',    15.0),
 (3, 2, 170.0, 'available',  'good',    20.0),
 (4, 2, 175.0, 'needs_repair','damaged', 0.0),
 (5, 1, 155.0, 'available',  'good',     5.0),   -- C-01: свободный предмет
 (6, 2, 170.0, 'rented',     'good',    25.0);   -- AC-RNT-6: overdue-аренда

INSERT INTO instock (spotid, inventoryid) VALUES
 (1,1), (1,2), (2,3), (2,4), (1,5), (1,6);

INSERT INTO pricing (inventoryid, spotid, price) VALUES
 (1,1,1500.0), (2,1,1500.0), (3,2,2000.0), (4,2,2200.0), (5,1,1500.0), (6,1,2000.0);

INSERT INTO booking (id, clientid, inventoryid, bookingstart, bookingend, bookingprice) VALUES
 (1, 2, 2, LOCALTIMESTAMP + INTERVAL '1 day', LOCALTIMESTAMP + INTERVAL '1 day 8 hours', 1500.0),
 (2, 3, 3, LOCALTIMESTAMP + INTERVAL '1 day', LOCALTIMESTAMP + INTERVAL '1 day 8 hours', 2000.0);
-- триггер trg_validate_booking переводит inventory 2 и 3 в 'booked'

INSERT INTO rent (id, clientid, inventoryid, employeeid, spotid, duration, state, startat) VALUES
 (1, 1, 1, 1, 1, INTERVAL '4 hours',  'active', LOCALTIMESTAMP - INTERVAL '2 hours'),
 (2, 3, 6, 1, 1, INTERVAL '4 hours',  'active', LOCALTIMESTAMP - INTERVAL '10 hours');
-- rent 2: now > startat + 4h → вычисляемый state = OVERDUE (AC-RNT-6)

-- C-01R: страховка инварианта — предмет 1 отдан в аренду (даже если INSERT выше изменят)
UPDATE inventory SET state = 'rented' WHERE id = 1;

INSERT INTO repairrequest (id, repaircenterid, inventoryid, price, status, description, createdat) VALUES
 (1, 1, 4, 0.0, 'pending', 'Повреждение канта после возврата', LOCALTIMESTAMP);

INSERT INTO notification (id, message, createdat) VALUES
 (1, 'Проверьте заявку на ремонт инвентаря #4', LOCALTIMESTAMP);

INSERT INTO addressto (id, employeeid, notificationid, isread, readat) VALUES
 (1, 2, 1, FALSE, NULL);                          -- manager@demo.ru
```

В реальном `reset.sql` вместо плейсхолдера `:bcrypt` подставить строковый литерал BCrypt-хэша
`'$2b$10$qNv31XzN47Xqsq3KXR3K6.JMnwmJfT2oopFjfJ8BkrY662QthtNnK'` (пароль `Password1!`).

3. Последовательности — после вставок с явными `id` (иначе следующий `INSERT` получит конфликт PK):

```sql
SELECT setval(pg_get_serial_sequence('rentalspot','id'),      (SELECT MAX(id) FROM rentalspot));
SELECT setval(pg_get_serial_sequence('inventorytype','id'),   (SELECT MAX(id) FROM inventorytype));
SELECT setval(pg_get_serial_sequence('client','id'),          (SELECT MAX(id) FROM client));
SELECT setval(pg_get_serial_sequence('repaircenter','id'),    (SELECT MAX(id) FROM repaircenter));
SELECT setval(pg_get_serial_sequence('employee','id'),        (SELECT MAX(id) FROM employee));
SELECT setval(pg_get_serial_sequence('inventory','id'),       (SELECT MAX(id) FROM inventory));
SELECT setval(pg_get_serial_sequence('booking','id'),         (SELECT MAX(id) FROM booking));
SELECT setval(pg_get_serial_sequence('rent','id'),            (SELECT MAX(id) FROM rent));
SELECT setval(pg_get_serial_sequence('repairrequest','id'),   (SELECT MAX(id) FROM repairrequest));
SELECT setval(pg_get_serial_sequence('notification','id'),    (SELECT MAX(id) FROM notification));
SELECT setval(pg_get_serial_sequence('addressto','id'),       (SELECT MAX(id) FROM addressto));
SELECT setval(pg_get_serial_sequence('purchase','id'),        1, false);
SELECT setval(pg_get_serial_sequence('writeoff','id'),        1, false);
SELECT setval(pg_get_serial_sequence('transfer','id'),        1, false);
SELECT setval(pg_get_serial_sequence('package','id'),         1, false);
```

Итоговые фикстуры (обязательные, проверяются тестами):

| Что | Значение |
|---|---|
| Предмет в аренде (C-01R) | `inventory 1`: `type=1, size=155, state='rented', condition='good', 10.0`; `InStock(1,1)`, `Pricing(1,1,1500.0)`, `rent 1` (active, `startat = now-2h`) |
| Свободный предмет для брони/выдачи | `inventory 5` (`type=1, size=155, available, good, 5.0`, `InStock(1,5)`, `Pricing(5,1,1500.0)`) |
| Overdue-аренда (AC-RNT-6) | `rent 2`: `inventoryid=6`, `spotid=1`, `state='active'`, `duration='4 hours'`, `startat = now-10h` |
| Третья точка (AC-TRF-4) | `rentalspot 3` («Курорт Гамма»); перевозки для проверки создаются через API |
| Повреждённый предмет с открытой заявкой | `inventory 4` + `repairrequest 1` |
| Демо-уведомление менеджера | `notification 1` + `addressto (employee 2)` |

> Инварианты, на которые опираются тесты: `inventory 1` — **`rented`** (не входит в
> `get_available_inventory` и `get_available_stock_summary`), `inventory 5` — **свободен**;
> `inventory 1` и `inventory 5` имеют одинаковые `type=1,size=155` (это проверяет
> `StockSummaryIT`: `availableCount` для `(spot 1, type 1, size 155) = 1`, а не 2).

> Тесты **не должны** опираться на точное число строк или на конкретные `id`, кроме явно
> перечисленных выше фикстур; после добавления точки 3 и предметов 5–6 счётчики изменились.

> `step_2/dml.sql` вставляет `Rent.Date` и не может быть переиспользован после миграции.
> `reset.sql` — самостоятельная адаптированная фикстура (колонка `startat`, явные списки колонок).

### 10.4. Профиль тестов

`application-test.yaml` (§4.4). `hibernate.generate_statistics=true` — для AC-CROSS-7.
Секрет `JWT_SECRET` — только тестовый. `DB_SCHEMA=public` (дефолт).

**Транзакции в тестах (M-07R):** правило D-28 («без ambient-транзакции») относится к
**HTTP-тестам** (`TestRestTemplate`), где важно поведение как в продакшене. Entity-тесты
(`EnumPersistenceIT`, `IntervalMappingIT`, `CompositeKeyIT`, `EntityMappingIT`) **могут**
использовать `@Transactional` на тест-классе/методе либо `TransactionTemplate` и
`repository.flush()` для проверки записи; откат после теста обеспечивает
`TransactionalTestExecutionListener`. В этих тестах допустим и `JdbcTemplate` для контрольных
`SELECT` (read-only), т.к. они не проверяют атомарность HTTP-операций.

### 10.5. Набор тестов по модулям

| Модуль | Класс(ы) | Проверяет |
|---|---|---|
| M1 | `ContextLoadsIT` | AC-SYS-1 (контекст, `/health` → 200, `status="UP"`, ISO-timestamp); `@ConfigurationPropertiesScan` работает (C-05); `/api/v3/api-docs` → 200 (C-03) |
| M1 | `SeedFixtureIT` | C-01/C-01R: `inventory 1` = `rented`; `inventory 5` = свободный (`type=1,size=155,available,good,5.0`) + `InStock(1,5)` + `Pricing(5,1,1500)`; `rent 2` просрочена |
| M1 | `EntityMappingIT` | §5.4: все 17 сущностей на seed |
| M1 | `EnumPersistenceIT` | §5.2, 7 полей; недопустимое значение — только raw JDBC (M-07) |
| M1 | `IntervalMappingIT` | §5.3; `durabilityDays == 730` жёстко (M-12) |
| M1 | `CompositeKeyIT` | `InStock`, `Pricing` (+ all-args `PricingId`, M-05) |
| M1 | `PlpgsqlGatewayIT` | 5 функций/процедур; `issueInventoryForRent` — на `inventory 5` (C-01R); `spotPrice == null` без `Pricing` (M-04); прямые вызовы (C-09) |
| M1 | `ErrorMappingTest`, `PlpgsqlExceptionTranslatorTest`, `JwtServiceTest` | unit (C-06; M-10R: `PSQLException("ERROR: …")`; M-08R: разрешены `@Transactional`/`TransactionTemplate`) |
| M1 | `SecuritySmokeIT` | 401/403, CORS preflight (AC-CROSS-5), `/error` (M-14) |
| M2 | `AuthRegisterIT` | AC-AUTH-1, AC-AUTH-2 |
| M2 | `AuthLoginIT` | AC-AUTH-3, AC-AUTH-4 |
| M2 | `AuthRefreshIT` | AC-AUTH-5 |
| M2 | `AuthMeIT` | AC-AUTH-6 |
| M2 | `EmployeeCreateIT` | AC-EMP-1…AC-EMP-3 |
| M3 | `CatalogIT` | AC-CAT-1, AC-CAT-2 |
| M3 | `AvailabilityIT` | AC-AVL-1…AC-AVL-3 |
| M3 | `StockSummaryIT` | AC-AVL-4; C-01R: для `(spot 1, type 1, size 155)` `availableCount == 1` (`inventory 1` — `rented`, `inventory 5` — `available`) |
| M3 | `SpotSizesIT` | AC-AVL-5 |
| M4 | `InventoryListIT` | AC-INV-1, AC-CROSS-7 (6 запросов, M-06) |
| M4 | `InventoryGetIT` | AC-INV-2 |
| M4 | `PurchaseIT` | AC-INV-3, AC-CROSS-6 |
| M4 | `WriteOffIT` | AC-INV-4 |
| M4 | `DamageIT` | AC-INV-5 |
| M5 | `BookingCreateIT` | AC-BKG-1, AC-BKG-2 |
| M5 | `BookingListIT` | FR-BKG-5: `spotId/dateFrom/dateTo/clientId/status`, ограничение точки (M-16); только `dateFrom`; только `dateTo` (C-10); AC-CROSS-7 — число SQL при `size=5` и `size=20` одинаково (M-11R) |
| M5 | `BookingCancelIT` | AC-BKG-3, AC-BKG-5 |
| M5 | `BookingAccessIT` | AC-BKG-4 |
| M5 | `BookingExpiryJobIT` | компенсация №2 через `releaseOrphanBooked()` (C-08) |
| M6 | `RentIssueIT` | AC-RNT-1…AC-RNT-3 |
| M6 | `RentReturnIT` | AC-RNT-4, AC-RNT-5 |
| M6 | `RentStateIT` | AC-RNT-6 (overdue-фикстура `rent 2`) |
| M6 | `RepairListIT` | AC-REP-1 |
| M6 | `RepairUpdateIT` | AC-REP-2, AC-REP-3 |
| M6 | `RepairUpdatePresenceIT` | C-07: absent vs `null`, пустое тело → `400 field=body` |
| M6 | `RepairCompleteIT` | AC-REP-4 |
| M7 | `TransferCreateIT` | AC-TRF-1 |
| M7 | `TransferItemsIT` | AC-TRF-2 |
| M7 | `TransferFlowIT` | AC-TRF-3 |
| M7 | `TransferAccessIT` | AC-TRF-4 (третья точка `rentalspot 3` из `reset.sql`) |
| M7 | `NotificationIT` | AC-NTF-1…AC-NTF-3 |
| M8 | `DashboardIT` | AC-ANL-1 |
| M8 | `ProblemDetailsIT` | AC-CROSS-1, AC-CROSS-2, AC-CROSS-3, AC-CROSS-4; 405/415: `status` в теле = HTTP (M-01) |
| M8 | `AtomicityIT` | AC-CROSS-6: сбой **второго** вызова `PlpgsqlGateway` (`@MockitoSpyBean`, M-15) — первый откатывается |

### 10.6. Команды приёмки

Из `D:\Projects\Study\IS\IS_Course_work\step_3`:

```
docker info                                             # демон должен быть запущен
.\gradlew.bat clean compileJava
.\gradlew.bat test --tests "ru.itmo.is.m1.*"            # приёмка M1
.\gradlew.bat test --tests "ru.itmo.is.unit.*"          # unit-тесты M1 (M-08)
.\gradlew.bat test --tests "ru.itmo.is.m2.*"            # приёмка M2
.\gradlew.bat test --tests "ru.itmo.is.m3.*"
.\gradlew.bat test --tests "ru.itmo.is.m4.*"
.\gradlew.bat test --tests "ru.itmo.is.m5.*"
.\gradlew.bat test --tests "ru.itmo.is.m6.*"
.\gradlew.bat test --tests "ru.itmo.is.m7.*"
.\gradlew.bat test --tests "ru.itmo.is.m8.*"
.\gradlew.bat clean build                               # финальная приёмка
```

> **Приёмка M1 = `ru.itmo.is.m1.*` + `ru.itmo.is.unit.*`** (M-08, M-14R): unit-тесты
> (`ErrorMappingTest`, `PlpgsqlExceptionTranslatorTest`, `JwtServiceTest`) лежат вне пакета `m1`,
> поэтому обе команды обязательны и в §13 указаны вместе.

### 10.7. Запуск приложения (локально)

PowerShell, из `D:\Projects\Study\IS\IS_Course_work\step_3`:

```powershell
$env:DB_URL="jdbc:postgresql://localhost:5432/postgres"
$env:DB_USER="postgres"
$env:DB_PASSWORD="<пароль>"
$env:DB_SCHEMA="public"
$env:JWT_SECRET="<не менее 32 символов>"
$env:CORS_ALLOWED_ORIGINS="http://localhost:4200"
$env:PORT="28190"
.\gradlew.bat bootRun --args='--spring.profiles.active=dev'
```

Проверка:

```powershell
curl.exe -s http://localhost:28190/api/health
curl.exe -s -H "Accept: application/problem+json" http://localhost:28190/api/inventory
```

Схема БД предварительно должна быть накатана (`db/00_setup.sql` или эквивалент на helios);
приложение схему не создаёт (`ddl-auto: none`).

---

## 11. Решения, риски, конфликт-лог

| ID | Решение | Основание |
|---|---|---|
| D-01 | Context-path `/api`; контроллеры маппятся **без** `/api`; `instance` в ошибке содержит `/api/...` | REQ §1.4, NFR-8, OQ-18 |
| D-02 | `ddl-auto: none` (не `validate`) | PG ENUM/INTERVAL/нижний регистр → ложные ошибки validate |
| D-03 | Java 17 через `options.release = 17`, без toolchain и без foojay | REQ OQ-12, решение пользователя |
| D-04 | Enum: две семьи (`*Db` lower-case для JPA, `*Api` UPPER-case для JSON), `@Enumerated(STRING)` + `@JdbcTypeCode(NAMED_ENUM)` | REQ §8.1; иначе драйвер биндит `varchar` |
| D-05 | `psswrd` — точное имя колонки, `@Column(name="psswrd")` | REQ §8.2 |
| D-06 | `Rent.startedAt` → колонка **`startat`**; `dueAt` не хранится | `db/01_migration.sql`, REQ §8.2 |
| D-07 | `Inventory.condition` nullable; `null` читается как `GOOD` | REQ OQ-15 |
| D-08 | `Pricing` PK = `(inventoryid, spotid)`; `spotid` не «выпрямлять» | REQ OQ-9 |
| D-09 | У `Transfer` нет даты; `transfersCount` в dashboard — все перевозки | REQ §8.2, OQ-3 |
| D-10 | `search` в `GET /inventory` = ILIKE по `InventoryType.Name` | OQ-6 |
| D-11 | Ремонт: `PENDING→IN_PROGRESS→COMPLETED` (только `/complete`) или `→CANCELLED`; `IN_PROGRESS` ставит `in_repair`; отмена не меняет инвентарь | OQ-8 |
| D-12 | Списание запрещено при `rented/in_transfer/written_off`; повреждение — при открытой заявке и `rented/in_transfer/written_off` | OQ-8 |
| D-13 | `ship` с пустой посылкой → `409 TRANSFER_INVALID_STATE` | OQ-8 |
| D-14 | `DELETE /spots/{id}` и прочее P1 — **в итерации P0** не реализуется; реализовано в P1 (M9), правило OQ-9 действует | REQ §5.2 |
| D-15 | Отмена брони с `start <= now` → `409 BOOKING_CONFLICT`; `start` в прошлом не запрещён; без `Pricing` → `400` | OQ-10 |
| D-16 | HS256 + `JWT_SECRET`; `Position IS NULL → EMPLOYEE` без точки (spot-операции → 403) | OQ-11 |
| D-17 | `INTERNAL_ERROR` = 500; сообщения валидации — русские | OQ-13 |
| D-18 | `@Scheduled` снятия `booked`: `fixedDelay` 600000 мс, конфигурируемо | OQ-14 |
| D-19 | `Notification.AddressedToEmployees` не заполняется | OQ-16 |
| D-20 | Клиентские уведомления не создаются (в т.ч. при возврате) | OQ-17 |
| D-21 | Фильтр списков по точке — через текущее размещение (`InStock`); предмет «в перевозке» для сотрудника точки не виден | OQ-20 |
| D-22 | `PlpgsqlGateway` работает на соединении Hibernate-сессии (`doReturningWork`) | REQ §3.3, S-3 |
| D-23 | id созданной аренды/закупки — через `currval(pg_get_serial_sequence(...))` | REQ S-3 |
| D-24 | Плоские сущности (скалярные FK), пакетная подгрузка вместо ассоциаций | NFR-11, отсутствие N+1 |
| D-25 | Бизнес-время в предикатах — SQL `CURRENT_TIMESTAMP`; `DbClock` — только отображение (M-18) | NFR-13 |
| D-26 | Деньги в DTO — `BigDecimal`, scale 2, HALF_UP | REQ §3.1 |
| D-27 | Ошибки 405/415: HTTP-статус в теле равен фактическому, `code=VALIDATION_ERROR` (M-01) | контракт не задаёт код |
| D-28 | Тесты без ambient-транзакции + `reset.sql` перед каждым тестом | aborted-транзакция после `RAISE EXCEPTION` |
| D-29 | Bootstrap БД в тестах — `execInContainer("psql", …)`, не initdb-скрипты | гонка wait-strategy |
| D-30 | Refresh: Base64URL 32 байта, SHA-256 hex, 7 дней, одна сессия, ротация | NFR-5 |
| D-31 | Seed/reset содержат свободный предмет `inventory 5` для P0-сценариев брони/выдачи (C-01) | AC-BKG-1, AC-RNT-1 |
| D-32 | `RepairUpdateRequest` — presence-aware класс; absent ≠ `null` (§8.3); same-status → `409` (C-07, OI-8 закрыт) | контракт PATCH |
| D-33 | `releaseOrphanBooked()` — единственный санкционированный bulk-UPDATE состояния инвентаря (C-08) | REQ §6.3 п.2 |
| D-34 | `RepairRequestResponse` + `RepairMapper` — shared contract в M1 (C-02) | запрет forward-зависимостей |
| D-35 | `PlpgsqlGateway` — `@Transactional(REQUIRED)`; прямые вызовы из тестов допустимы (C-09) | тестируемость |

### D-ANL — формулы `GET /analytics/dashboard` (OQ-3, требуют подтверждения)

Период: `from` default = первое число текущего месяца, `to` default = текущая дата;
`[from 00:00, to+1day 00:00)`. `spotId` — опциональный фильтр.

| Поле | Формула |
|---|---|
| `revenue` | `SUM(booking.bookingprice)` где `bookingstart ∈ [from, to+1d)`; при `spotId` — только брони предметов, числящихся на точке (`EXISTS instock`) |
| `expenses` | `SUM(purchase.price)` где `purchase.date ∈ [from, to]` + `SUM(repairrequest.price)` где `status='completed' AND completedat ∈ [from, to+1d)` |
| `profit` | `revenue - expenses` |
| `rentsCount` | `COUNT(rent)` где `startat ∈ [from, to+1d)`; при `spotId` — `rent.spotid = :spotId` |
| `bookingsCount` | `COUNT(booking)` где `bookingstart ∈ [from, to+1d)` |
| `returnsCount` | `COUNT(rent)` где `startat + duration ∈ [from, to+1d)` |
| `damagesCount` | `COUNT(repairrequest)` где `createdat ∈ [from, to+1d)` |
| `writeOffsCount` | `COUNT(writeoff)` где `date ∈ [from, to]` |
| `purchasesCount` | `COUNT(purchase)` где `date ∈ [from, to]` |
| `repairsCount` | `COUNT(repairrequest)` где `status='completed' AND completedat ∈ [from, to+1d)` |
| `transfersCount` | `COUNT(transfer)` (все; поля даты нет); при `spotId` — `senderspotid = :spotId OR recipientspotid = :spotId` |
| `utilizationPercent` | `100.0 * COUNT(inventory WHERE state='rented') / NULLIF(COUNT(inventory),0)`; `0.0` при пустом множестве |

---

## 12. Open issues

| ID | Вопрос | Что делать сейчас |
|---|---|---|
| OI-4 | `POST /inventory/purchases`: контракт объявляет `409`, источник не назван (OQ-7). | Все проверки входа → `400`; `409` только из `DbConstraintTranslator`; иных `409` нет. Подтвердить. |
| OI-5 | Проверка «пользователь удалён» на каждом запросе (REQ §3.2) требует `SELECT EXISTS` в `JwtFilter`. | Реализуем (1 дешёвый запрос на аутентифицированный запрос). Подтвердить допустимость нагрузки. |
| OI-6 | `from`/`to` в dashboard: часовой пояс и включительность `to`. | Принято `[from 00:00, to+1d 00:00)`; подтвердить. |
| OI-7 | `GET /bookings/{id}` для предмета без `InStock` (в перевозке): точка неизвестна → проверка доступа даёт `403` для EMPLOYEE. | Принято (fail-closed); подтвердить. |
| OI-9 | `POST /transfers/{id}/inventory` при `inventoryIds`, содержащем уже упакованный в этой посылке предмет, → `400` (по FR-TRF-4). | Принято; подтвердить. |
| OI-10 | `POST /auth/logout` с пустым/невалидным телом: контракт перечисляет только `401`, но Bean Validation даёт `400`. | Оставляем `400 VALIDATION_ERROR` (`refreshToken` обязателен); подтвердить. |
| OI-11 | Конвертация UPPERCASE enum из query-параметров зависит от регистрации `StringToEnumIgnoringCaseConverterFactory`. | Если конвертация не работает — добавить `ConverterFactory<String, Enum<?>>` в `WebConfig`; критерий — `GET /inventory?state=AVAILABLE` не даёт 400. |

Закрыты в этом цикле: OI-1 (C-03), OI-2 (M-12, fallback описан), OI-3 (M-01), OI-8 (D-32),
OI-12 (C-04).

### 12.1. Deviation log (отклонения от `Requirements.md`/`ARCHITECTURE.md`)

| ID | Требование | Отклонение | Обоснование |
|---|---|---|---|
| DEV-1 | REQ §2 / ARCHITECTURE: `PlpgsqlGateway` на `JdbcTemplate`/`SimpleJdbcCall` | Используется `Session.doReturningWork(...)` + raw JDBC | `JpaTransactionManager` не связывает соединение `JdbcTemplate` с транзакцией JPA; без этого ломается REQ §3.3 (одна транзакция) и `currval` (S-3) |
| DEV-2 | REQ §8.1 / ARCHITECTURE: конвертация enum через `AttributeConverter` | Две семьи enum (`*Db`/`*Api`) + `@Enumerated(STRING)` + `@JdbcTypeCode(NAMED_ENUM)` | `AttributeConverter` биндит `varchar`, PostgreSQL отвергает запись в enum-колонку без глобального `stringtype=unspecified` |
| DEV-3 | REQ NFR-3: `ddl-auto: none` **или** `validate` | Выбрано `none` | `validate` даёт ложные ошибки на PG ENUM / `interval` / lower-case идентификаторах; схема ведётся SQL-скриптами |
| DEV-4 | `db/*` — «не переписываются» (REQ §5.5, `db/README.md`) | В `db/02_seed.sql` добавляется блок из §10.3.0 (свободный предмет `id=5`) | Санкционировано в цикле 2 (C-01/C-01R): чистый seed **не содержит** ни одного `available`-предмета, пригодного для брони/выдачи (`inventory 1` — `rented`, 2/3 — `booked`, 4 — `needs_repair`). Без этого AC-BKG-1/AC-RNT-1 невыполнимы на демо-данных. Изменение аддитивное и идемпотентное |

### 12.2. Change log (audit cycle 1)

| ID | Что изменено в PLAYBOOK |
|---|---|
| C-01 | §10.3 переписан: добавлен §10.3.0 (точный фрагмент для `db/02_seed.sql` — предмет `id=5`), `reset.sql` — все INSERT с явными колонками, `rent` с `spotid`, `repairrequest` с явными колонками, фикстуры overdue-аренды (`rent 2`, inventory 6) и третьей точки (`rentalspot 3`), `setval` для всех последовательностей |
| C-02 | `RepairRequestResponse`/`RepairMapper` перенесены в M1 (§3.4, §9 M1/M4/M6), forward-зависимость M4→M6 устранена |
| C-03 | §4.1: springdoc `3.0.0`, критерий M1 — `/api/v3/api-docs` = 200; при нерезолве — блокер, версия не меняется молча |
| C-04 | §4.1/§6.2: убран Boot OAuth2-starter; явные `spring-security-oauth2-jose` (+ `spring-security-oauth2-resource-server` — **позже удалён в M-12R**), бины `NimbusJwtDecoder`/`NimbusJwtEncoder`; OI-12 закрыт |
| C-05 | `@ConfigurationPropertiesScan` на `IsApplication` (§3.1, §9 M1), критерий в `ContextLoadsIT` |
| C-06 | §7.3: упорядоченные regex/префиксы, «booked без брони» → `BOOKING_CONFLICT`, unit-тест на это сообщение |
| C-07 | §8.3: `RepairUpdateRequest` — класс с presence-флагами, таблица absent/`null`/значение, пустое тело → `400 field=body`; §9 M6 обновлён |
| C-08 | §5.5: `InventoryRepository.releaseOrphanBooked()` с `@Modifying(clear/flush)`, §9 M5, D-33 (санкционированное исключение) |
| C-09 | §5.6: `@Transactional(REQUIRED)`; §10.1/§10.2: прямые вызовы gateway в тестах разрешены, транзакция откатывается при `RAISE` |
| M-01 | §7.2: перегрузка `ProblemDetailsFactory.create(code, httpStatus, …)`, `status` в теле = фактический HTTP |
| M-02 | §5.5.2: точные предикаты `BookingSpecifications` (UPCOMING/ACTIVE/FINISHED, даты, точка, клиент) |
| M-03 | §8.4: `@JsonProperty("isRead")` на `NotificationResponse` |
| M-04 | §5.6: `spot_price` — `rs.getObject(…, Float.class)`, без `0.0` |
| M-05 | §5.4: `PricingId` — no-arg + all-args конструкторы |
| M-06 | §5.7: `InventoryBatchLoader` — 3 запроса; §9 M4 — 6 запросов на страницу |
| M-07 | §9 M1 п.4: недопустимый enum — только raw JDBC |
| M-08 | §10.6: `--tests "ru.itmo.is.unit.*"` в приёмке M1 |
| M-09 | §6.2: `SecretKey`/`JwtEncoder`/`JwtDecoder` — `@Bean` в `SecurityConfig` |
| M-10 | §5.5: удалены P1-only методы; `PurchaseRepository` обоснован |
| M-11 | §10.3.1: явные списки колонок во всех INSERT |
| M-12 | §9 M1 п.5: `durability == 730` жёстко; описан проверенный fallback |
| M-13 | §10.2: стандарт — `TestRestTemplate` с `/api/...`, `MockMvc` не используется |
| M-14 | §6.1: `/error` → `permitAll()` |
| M-15 | §10.5: `AtomicityIT` — сбой второго вызова gateway (`@MockitoSpyBean`) |
| M-16 | §10.5: добавлен `BookingListIT` (FR-BKG-5) |
| M-17 | §8.1: `sort` — `List<String>` (уточнено в M-01R), `sort=id` = asc |
| M-18 | §5.7/§5.5: бизнес-время — SQL `CURRENT_TIMESTAMP`; `DbClock` — только отображение |
| M-19 | §9 M7: FR-TRF-7/8 — P1, не реализуются |
| M-20 | §9 M8: NFR-14 сужен до проверки путей/ролей/статусов/полей P0-DTO |

### 12.3. Change log (audit cycle 2)

| ID | Что изменено в PLAYBOOK |
|---|---|
| C-01R | §10.3.1: `inventory 1` в INSERT — `state='rented'` + страховочный `UPDATE inventory SET state='rented' WHERE id=1` сразу после `rent 1`; в таблицу «Итоговые фикстуры» добавлен инвариант `inventory 1 = rented`; `SeedFixtureIT` и `StockSummaryIT` (C-01R) проверяют `availableCount=1` для `(spot 1, type 1, size 155)`; `PlpgsqlGatewayIT` — `issueInventoryForRent` выполняется на `inventory 5`, не на 1; §10.3.0 идемпотентен через `NOT EXISTS (SELECT 1 FROM Inventory …)` |
| C-10 | §5.5.2: `overlapsDates` исправлен — `dateFrom → bookingEnd > dateFrom.atStartOfDay()`, `dateTo → bookingStart < dateTo.plusDays(1).atStartOfDay()`; `BookingListIT` дополнен кейсами «только `dateFrom`» и «только `dateTo`» |
| C-11 | §4.1: добавлен `testImplementation 'org.springframework.boot:spring-boot-starter-test'`; §9 M8 и §10.5 (`AtomicityIT`) ссылаются на него (`@MockitoSpyBean`) |
| M-01R | §8.1: `sort` — отсутствие → `defaultSort` (`id,asc`), `?sort=` → `400`, `>1` значений → `400`; убрано противоречие «0 элементов → 400» |
| M-02R | §9 M6: в Target files добавлен `repair/repository/RepairSpecifications.java`, описаны предикаты `statusIs` и `onSpot` (через `InStock`) |
| M-03R | §9 M1: в Target files добавлены `inventory/repository/InventoryBatchLoader.java` и `inventory/repository/PlacementRow.java` |
| M-04R | §5.5: `NotificationRow.isRead()` помечен `@Value("#{target.isRead}")`; альтернатива `getIsRead()` с алиасом `"isRead"` |
| M-05R | §8.1: «все DTO — `record`, кроме `RepairUpdateRequest` (presence-aware)» |
| M-06R | §12.1: добавлен `DEV-4` — изменение `db/02_seed.sql` санкционировано (C-01/C-01R) |
| M-07R | §10.4: entity-тесты могут использовать `@Transactional`/`TransactionTemplate`/`flush()`; D-28 относится только к HTTP-тестам |
| M-08R | §2.4/§5.7: `DbClock` — через `EntityManager.createNativeQuery`; `JdbcTemplate` остаётся только для `/health` и контрольных `SELECT` в entity-тестах |
| M-09R | §9 M1 п.5: некорректный `AttributeConverter<Duration, Duration>` заменён на `UserType<Duration>` либо `AttributeConverter<Duration, String>`; критерий `durabilityDays == 730` сохранён |
| M-10R | §7.3: `getServerErrorMessage().getMessage()` (fallback `getMessage()`), regex без `^` (`find()`); добавлен unit-кейс с реальным `PSQLException("ERROR: …")` |
| M-11R | §10.5: `BookingListIT` проверяет постоянство числа SQL (AC-CROSS-7, `generate_statistics`) |
| M-12R | §4.1/§6.2: убраны `spring-security-oauth2-resource-server` и `JwtAuthenticationConverter`; JWT-проверка — только `spring-security-oauth2-jose` + кастомный `JwtFilter` |
| M-13R | §4.3.1: точная структура `AppProperties` (вложенные record'ы и аксессоры), согласована с §3.2/§4.3/§9 |
| M-14R | §10.6: сноска «приёмка M1 = `m1.*` + `unit.*`» |

---

## 13. Финальный чек-лист модулей (для копирования в `STATUS.md`)

| Модуль | FR | Статус | Приёмочный тест | Коммит |
|---|---|---|---|---|
| M1 | FR-SYS-1; инфраструктура для всех FR (включая shared `RepairRequestResponse`/`RepairMapper`, C-02) | TODO | `.\gradlew.bat test --tests "ru.itmo.is.m1.*"` + `--tests "ru.itmo.is.unit.*"` | `feat(m1): foundation, security, persistence, health` |
| M2 | FR-AUTH-1…5, FR-EMP-1 | TODO | `.\gradlew.bat test --tests "ru.itmo.is.m2.*"` | `feat(m2): auth and employee creation` |
| M3 | FR-CAT-1, FR-CAT-2, FR-CAT-6, FR-AVL-1…3 | TODO | `.\gradlew.bat test --tests "ru.itmo.is.m3.*"` | `feat(m3): catalog and availability` |
| M4 | FR-INV-1…5 | TODO | `.\gradlew.bat test --tests "ru.itmo.is.m4.*"` | `feat(m4): inventory p0` |
| M5 | FR-BKG-1…5 (+ компенсации №1/№2) | TODO | `.\gradlew.bat test --tests "ru.itmo.is.m5.*"` | `feat(m5): bookings and state compensation` |
| M6 | FR-RNT-1…5, FR-REP-1…4 | TODO | `.\gradlew.bat test --tests "ru.itmo.is.m6.*"` | `feat(m6): rents and repairs` |
| M7 | FR-TRF-1…6, FR-NTF-1…3 (FR-TRF-7/8 — P1, не реализуются) | TODO | `.\gradlew.bat test --tests "ru.itmo.is.m7.*"` | `feat(m7): transfers and notifications` |
| M8 | FR-ANL-1 + AC-CROSS-1…7 | TODO | `.\gradlew.bat clean build` | `feat(m8): dashboard and cross-cutting` |

Трассировка «FR → endpoint → модуль» полная: 42 операции распределены по M1–M8, ни одна
P0-операция не осталась без модуля. P1 — §13.1/§14–§16; P2 — §13.2/§19–§21.

### 13.1. P1-модули (append; детали — §14–§16)

> P0-строки выше не меняются. Статус P1 — `PENDING` до приёмки `tester`.
> Приёмочная команда — только новый пакет + полный регресс (`clean build`).

| Модуль | FR | Статус | Приёмочный тест | Коммит |
|---|---|---|---|---|
| M9 Employees admin + Catalog CRUD | FR-EMP-2…6, FR-CAT-3/4/5/7/8/9/10 | PENDING | `.\gradlew.bat test --tests "ru.itmo.is.m9.*"` | `feat(m9): employees admin and catalog crud` |
| M10 Inventory extras | FR-INV-6…9 | PENDING | `.\gradlew.bat test --tests "ru.itmo.is.m10.*"` | `feat(m10): inventory history, pricing, attention, recommendation` |
| M11 Transfers remove/cancel + Notifications read-all/create | FR-TRF-7/8, FR-NTF-4/5 | PENDING | `.\gradlew.bat test --tests "ru.itmo.is.m11.*"` | `feat(m11): transfer compensation and notification admin` |
| M12 Analytics financial/inventory/reports/export | FR-ANL-2/3/4/5 | PENDING | `.\gradlew.bat test --tests "ru.itmo.is.m12.*"` | `feat(m12): financial, inventory, reports, export` |
| M13 Analytics forecast/transfer-advice | FR-ANL-6/7 (+ `DemandForecast`) | PENDING | `.\gradlew.bat test --tests "ru.itmo.is.m13.*"` | `feat(m13): demand forecast and transfer advice` |

Контрольная строка для `STATUS.md`:

```
P1: M9 PENDING, M10 PENDING, M11 PENDING, M12 PENDING, M13 PENDING
```

В P1-итерации приёмка включала `.\gradlew.bat test --tests "ru.itmo.is.scope.*"`
(`P2ScopeIT`, §16.5). В P2 `P2ScopeIT` заменяется на `UnknownRoutesIT` (§21.2); команда
`scope.*` остаётся в приёмке всех модулей.

**P2 (14 endpoint)** — теперь в scope, см. §13.2 и §19–§21. До P2 маршруты отсутствовали
(404 от контейнера); заглушек и DTO не было.

### 13.2. P2-модули (append; детали — §19–§21)

> P0/P1-строки не меняются. P2 — последняя итерация: после неё реализованы все **82 endpoint**.

| Модуль | FR | Статус | Приёмочный тест | Коммит |
|---|---|---|---|---|
| M14 Clients + Opponents + OpponentPrices | FR-CLI-1…3, FR-CAT-14…19 | PENDING | `.\gradlew.bat test --tests "ru.itmo.is.m14.*" --tests "ru.itmo.is.scope.*"` | `feat(m14): clients and opponents` |
| M15 Repair-centers CRUD | FR-CAT-11…13 | PENDING | `.\gradlew.bat test --tests "ru.itmo.is.m15.*"` | `feat(m15): repair center crud` |
| M16 Analytics P2: forecast refresh + pricing recommendation | FR-ANL-8/9 | PENDING | `.\gradlew.bat test --tests "ru.itmo.is.m16.*"` | `feat(m16): forecast refresh and pricing recommendation` |

Контрольная строка для `STATUS.md`:

```
P2: M14 PENDING, M15 PENDING, M16 PENDING; total endpoints = 82
```

**Обязательно в цикле M14:** `scope/P2ScopeIT` удаляется/заменяется на `scope/UnknownRoutesIT`
(§21.2) — иначе `clean build` красный, т.к. P2-маршруты начнут отвечать `200/201`.

---

## 14. P1 — контракты (append к P0)

Раздел только **дополняет** §3–§12. P0-контракты, DTO, коды ошибок и модули M1–M8 не
переписываются. Все P1-эндпоинты используют уже принятую инфраструктуру: `ApiException` /
`ErrorCode` / `ProblemDetailsFactory`, `@PreAuthorize`, `AccessGuard`, `DbClock`, `EnumBridge`,
`PageResponse`, `PaginationSupport`, `SortWhitelist`, `TestRestTemplate` + `ApiTestClient`.

**Реальные отклонения P0, которые P1 обязан учитывать:**

- `DurationIntervalUserType` — 365 дней/год: `INTERVAL '2 years' → 730` дней, `'3 years' → 1095`,
  `'5 years' → 1825`; `InventoryTypeResponse.durabilityDays` считается через `toDays()`.
- `NotificationResponse.isRead` размечен `@JsonProperty("isRead")` — не переименовывать.
- `PlpgsqlGateway` работает через `Session.doReturningWork`; P1 **не добавляет** вызовов pl/pgsql
  (только JPA/native SQL), поэтому gateway не меняется.
- `JwtFilter` зарегистрирован вручную с `FilterRegistrationBean` (disabled) — P1 новых фильтров
  не добавляет; при добавлении следовать этому паттерну.
- Jackson 3, Testcontainers 2.0.5, `TestRestTemplate` в `org.springframework.boot.resttestclient`
  — P1-тесты переиспользуют `AbstractIntegrationTest`/`ApiTestClient` без новых зависимостей
  (кроме POI, §14.11).

### 14.1. Состав P1 (26 операций)

| Область | FR | Endpoint |
|---|---|---|
| Employees | FR-EMP-2 | `GET /employees` |
| | FR-EMP-3 | `GET /employees/{id}` |
| | FR-EMP-4 | `PATCH /employees/{id}` |
| | FR-EMP-5 | `DELETE /employees/{id}` |
| | FR-EMP-6 | `POST /employees/{id}/reset-password` |
| Catalog | FR-CAT-3 | `POST /spots` |
| | FR-CAT-4 | `PATCH /spots/{id}` |
| | FR-CAT-5 | `DELETE /spots/{id}` |
| | FR-CAT-7 | `POST /inventory-types` |
| | FR-CAT-8 | `PATCH /inventory-types/{id}` |
| | FR-CAT-9 | `DELETE /inventory-types/{id}` |
| | FR-CAT-10 | `GET /repair-centers` |
| Inventory | FR-INV-6 | `GET /inventory/{id}/history` |
| | FR-INV-7 | `PUT /inventory/{id}/pricing` |
| | FR-INV-8 | `GET /inventory/attention` |
| | FR-INV-9 | `GET /inventory/{id}/repair-recommendation` |
| Transfers | FR-TRF-7 | `DELETE /transfers/{id}/inventory/{inventoryId}` |
| | FR-TRF-8 | `POST /transfers/{id}/cancel` |
| Notifications | FR-NTF-4 | `POST /notifications/read-all` |
| | FR-NTF-5 | `POST /notifications` |
| Analytics | FR-ANL-2 | `GET /analytics/financial` |
| | FR-ANL-3 | `GET /analytics/inventory` |
| | FR-ANL-4 | `GET /analytics/reports` |
| | FR-ANL-5 | `GET /analytics/reports/export` |
| | FR-ANL-6 | `GET /analytics/forecast` |
| | FR-ANL-7 | `GET /analytics/transfer-advice` |

> P2 (14 endpoint) — отдельная итерация: §13.2, §19–§21. В P1-итерации этих маршрутов не было
> (404 от контейнера); заглушек/DTO не создавалось.

### 14.2. Общие правила и решения P1

| ID | Решение |
|---|---|
| D-P1-01 | Переиспользуются P0-компоненты без изменения их контрактов; новые P1-сервисы добавляются в существующие пакеты. `InventoryController`/`CatalogController`/`EmployeeController`/`TransferController`/`NotificationController`/`AnalyticsController` **дополняются** методами (P0-методы не меняются). |
| D-P1-02 | `GET /inventory/attention` — литеральный маппинг; Spring выбирает его вместо `/inventory/{id}`. Порядок объявления методов в контроллере не важен. |
| D-P1-03 | Для `409` при удалении справочников вводится новый код **`ErrorCode.ENTITY_IN_USE(409)`** (в §3.2 REQ кода нет — расширение, см. `OI-P1-1`). HTTP-статус 409, `title="Conflict"`. |
| D-P1-04 | `EmployeeUpdateRequest` — presence-aware класс (как `RepairUpdateRequest`): absent ≠ `null`. Явный `null` допустим только для `spotId` (снять точку); для `name`/`email`/`position` — `400 VALIDATION_ERROR`. |
| D-P1-05 | Списки P1 — без пагинации (массивы), кроме `GET /employees` (пагинация + `sort`). |
| D-P1-06 | `sort` для `GET /employees`: `@RequestParam` **не использовать**; читать `HttpServletRequest#getParameterValues("sort")` тем же способом, что `InventoryController.rawSortParameters` (P0-метод **не менять**), через новый `common/web/SortParameters.read(request, "sort")`. Белый список — новый `SortWhitelist.EMPLOYEE`: `id→id, name→name, email→email, position→position`, default `Sort.by("id").ascending()`. |
| D-P1-07 | Все P1-деньги — `BigDecimal` scale 2 `HALF_UP` (как P0). Размеры (`size`) — `Float`. |
| D-P1-08 | Все enum в JSON — UPPERCASE. Для P1 добавляются API-only enum'ы без `*Db`-пары: `RepairActionApi`, `ReportTypeApi`, `ExportFormatApi`, `DemandLevelApi` (в БД их нет). |
| D-P1-09 | Бизнес-время — только БД (`CURRENT_TIMESTAMP` / `DbClock` для отображения), как D-25. |
| D-P1-10 | P1 не меняет `step_2/*`, `db/01_migration.sql`; новые таблицы не создаются (используется существующая `demandforecast`). |

**Новый код ошибки** (`common/error/ErrorCode.java`, расширение §7.1):

```java
ENTITY_IN_USE(409)   // удаление справочника, на который ссылаются данные
```

**Новый общий helper** (`common/web/SortParameters.java`):

```java
public final class SortParameters {
    /** null — параметр отсутствует; иначе сырые значения (в т.ч. [""] для ?sort=). */
    public static List<String> read(HttpServletRequest request, String name);
}
```

Реализация повторяет подход `InventoryController.rawSortParameters` (не менять P0-контроллер).

**Аннотации контроллеров P1 (P1-04):**

- `EmployeeController` и `AnalyticsController` — `@Validated` (валидация `@RequestParam`
  `@Min/@Max`: `page/size`, `horizonDays`).
- `@Valid` на новых `@RequestBody`: `ResetPasswordRequest`, `SpotRequest`, `InventoryTypeRequest`,
  `PricingRequest`, `NotificationCreateRequest`.
- `EmployeeUpdateRequest` — presence-aware; `@Valid` не навешивать, валидация в сервисе.
- `InventoryController`/`NotificationController`/`TransferController` уже `@Validated` в P0 —
  сохранить.

### 14.3. Employees admin (FR-EMP-2…6)

| Метод, путь | Роль | Query / Body | Ответ | Коды |
|---|---|---|---|---|
| `GET /employees` | MANAGER | `page`(0,`@Min(0)`), `size`(20,`@Min(1)@Max(100)`), `sort?`, `position?`, `spotId?`, `search?` | `200 PageResponse<EmployeeResponse>` | 400, 401, 403 |
| `GET /employees/{id}` | MANAGER | — | `200 EmployeeResponse` | 401, 403, 404 |
| `PATCH /employees/{id}` | MANAGER | `EmployeeUpdateRequest` | `200 EmployeeResponse` | 400, 401, 403, 404, 409 |
| `DELETE /employees/{id}` | MANAGER | — | `204` | 401, 403, 404 |
| `POST /employees/{id}/reset-password` | MANAGER | `ResetPasswordRequest` | `204` | 400, 401, 403, 404 |

`EmployeeResponse` — существующий P0-DTO (`id, name, email, position, spotId, spotAddress`).

```java
// employee/web/dto/ResetPasswordRequest.java
public record ResetPasswordRequest(@NotBlank String newPassword) {}

// employee/web/dto/EmployeeUpdateRequest.java — КЛАСС, presence-aware (D-P1-04)
public class EmployeeUpdateRequest {
    private String name;                       private boolean namePresent;
    private String email;                      private boolean emailPresent;
    private EmployeePositionApi position;      private boolean positionPresent;
    private Long spotId;                       private boolean spotIdPresent;
    // getters, isXxxPresent(), @JsonSetter(...) setters, boolean isEmpty()
}
```

Правила:

- `GET /employees`: фильтр `position` → `EmployeePositionDb`; `spotId` — точное равенство;
  `search` — `ILIKE` по `Name`/`Email` (`lower(...) like lower(concat('%',:q,'%'))`), пустая
  строка/`blank` = без фильтра. Сортировка — по белому списку (D-P1-06); `spotAddress`
  подгружается **одним** пакетным запросом `RentalSpotRepository.findAllByIdIn(spotIds)`.
  Запросы на страницу: content + count + spots = **3**, независимо от `size`.
- `GET /employees/{id}`: `404 NOT_FOUND`, если нет.
- `PATCH`: порядок — (1) `request.isEmpty()` → `400 VALIDATION_ERROR` (`field=body`);
  (2) `name` present: not blank, ≤150, явный `null` → 400; (3) `email` present: формат,
  ≤150, явный `null` → 400, уникальность по `Employee` (кроме себя: `existsByEmailIgnoreCaseAndIdNot`)
  **и** `Client` (`existsByEmailIgnoreCase`) → `409 EMAIL_TAKEN`; (4) `position` present:
  явный `null` → 400; (5) `spotId` present: `null` — снять точку, иначе точка должна
  существовать → `400` (`field=spotId`). Ответ — `EmployeeResponse` (адрес точки — из
  `RentalSpot`; при `spotId=null` — `null`).
- `DELETE`: физическое удаление; `Rent.EmployeeID` становится `NULL` (`ON DELETE SET NULL`)
  силами БД; `204`. Самого себя удалять разрешено (OQ-19).
- `POST .../reset-password`: `newPassword` 8…72 **байта** UTF-8 (как пароль при создании;
  проверка в сервисе, `field=newPassword`); BCrypt; **обнулить** `RefreshTokenHash` и
  `RefreshTokenExpiresAt`; `204`.
- Транзакции: `list/get` — `readOnly`; `update/delete/resetPassword` — `@Transactional`.

Сигнатуры (`employee/service/EmployeeService.java`, дополнение):

```java
@Transactional(readOnly = true)
public PageResponse<EmployeeResponse> list(EmployeePositionApi position, Long spotId,
                                           String search, Pageable pageable);
@Transactional(readOnly = true) public EmployeeResponse get(long id);
@Transactional public EmployeeResponse update(long id, EmployeeUpdateRequest request);
@Transactional public void delete(long id);
@Transactional public void resetPassword(long id, ResetPasswordRequest request);
```

Репозитории:

```java
public interface EmployeeRepository extends JpaRepository<Employee, Long>,
                                            JpaSpecificationExecutor<Employee> {
    boolean existsByEmailIgnoreCaseAndIdNot(String email, long id);
    // остальные методы P0 сохраняются
}
```

### 14.4. Catalog CRUD (FR-CAT-3/4/5/7/8/9/10)

| Метод, путь | Роль | Body | Ответ | Коды |
|---|---|---|---|---|
| `POST /spots` | MANAGER | `SpotRequest` | `201 SpotResponse` | 400, 401, 403 |
| `PATCH /spots/{id}` | MANAGER | `SpotRequest` | `200 SpotResponse` | 400, 401, 403, 404 |
| `DELETE /spots/{id}` | MANAGER | — | `204` | 401, 403, 404, 409 |
| `POST /inventory-types` | MANAGER | `InventoryTypeRequest` | `201 InventoryTypeResponse` | 400, 401, 403 |
| `PATCH /inventory-types/{id}` | MANAGER | `InventoryTypeRequest` | `200 InventoryTypeResponse` | 400, 401, 403, 404 |
| `DELETE /inventory-types/{id}` | MANAGER | — | `204` | 401, 403, 404, 409 |
| `GET /repair-centers` | EMPLOYEE | — | `200 RepairCenterResponse[]` | 401, 403 |

```java
public record SpotRequest(@NotBlank @Size(max = 255) String address) {}

public record InventoryTypeRequest(
        @NotBlank @Size(max = 50) String name,
        @Min(0) @Max(36500) Integer durabilityDays) {}   // 36500 дн. = 100 лет, защита от переполнения

public record RepairCenterResponse(Long id, String address) {}
```

Правила:

- `address`/`name` тримятся; пустое после trim → `400 VALIDATION_ERROR`.
- `durabilityDays`: `null` → `Durability = NULL`; `0..36500` → `Duration.ofDays(n)`
  (маппинг `DurationIntervalUserType`, 365 дней/год — как в P0). `PATCH` — полная замена
  полей запроса: `durabilityDays=null` **очищает** `Durability` (OI-P1-11).
- `DELETE /spots/{id}`: сначала `404`; затем `409 ENTITY_IN_USE`, если хотя бы одно:
  `InStock` на точке, `Rent.SpotID`, `Transfer.SenderSpotID/RecipientSpotID`, `Pricing.SpotID`
  (OQ-9). `Employee.RentalSpot` и `DemandForecast.SpotID` — `SET NULL`/`CASCADE`, **не** блокируют.
- `DELETE /inventory-types/{id}`: `404`; затем `409 ENTITY_IN_USE`, если есть `Inventory.Type`
  или `Purchase.TypeID` (`ON DELETE RESTRICT`). `DemandForecast`/`OpponentPrices` — `CASCADE`.
- `GET /repair-centers`: сортировка по `id asc`, без пагинации; `EMPLOYEE` (MANAGER тоже
  проходит — у него есть `ROLE_EMPLOYEE`).
- Проверки `409` — предпроверки в сервисе; при гонке возможен `DataIntegrityViolationException`
  → текущий глобальный обработчик отдаст `500` (принято, см. `OI-P1-2`); P0-код не меняется.

Сигнатуры (`catalog/service/CatalogService.java`, дополнение):

```java
@Transactional public SpotResponse createSpot(SpotRequest request);
@Transactional public SpotResponse updateSpot(long id, SpotRequest request);
@Transactional public void deleteSpot(long id);
@Transactional public InventoryTypeResponse createInventoryType(InventoryTypeRequest request);
@Transactional public InventoryTypeResponse updateInventoryType(long id, InventoryTypeRequest request);
@Transactional public void deleteInventoryType(long id);
@Transactional(readOnly = true) public List<RepairCenterResponse> listRepairCenters();
```

Новые методы репозиториев:

```java
InStockRepository:      boolean existsByIdSpotId(long spotId);
RentRepository:         boolean existsBySpotId(long spotId);
TransferRepository:     boolean existsBySenderSpotIdOrRecipientSpotId(long senderSpotId, long recipientSpotId);
PricingRepository:      boolean existsByIdSpotId(long spotId);
InventoryRepository:    boolean existsByTypeId(long typeId);
PurchaseRepository:     boolean existsByTypeId(long typeId);
RepairCenterRepository: List<RepairCenter> findAllByOrderByIdAsc();
```

### 14.5. Inventory extras (FR-INV-6…9)

| Метод, путь | Роль | Query / Body | Ответ | Коды |
|---|---|---|---|---|
| `GET /inventory/{id}/history` | EMPLOYEE | — | `200 HistoryEntryResponse[]` | 401, 403, 404 |
| `PUT /inventory/{id}/pricing` | MANAGER | `PricingRequest` | `204` | 400, 401, 403, 404 |
| `GET /inventory/attention` | MANAGER | `spotId?` | `200 AttentionItemResponse[]` | 401, 403 |
| `GET /inventory/{id}/repair-recommendation` | MANAGER | — | `200 RepairRecommendationResponse` | 401, 403, 404 |

```java
public record HistoryEntryResponse(String type, LocalDateTime date, String description,
                                   BigDecimal amount, Long referenceId) {}

public record PricingRequest(@NotNull Long spotId,
                             @NotNull @DecimalMin("0.0") Float price) {}

public record AttentionItemResponse(Long inventoryId, String typeName, Float size,
                                    Long spotId, String spotAddress,
                                    InventoryStateApi state, InventoryConditionApi condition,
                                    Float wearPercent, String reason) {}

public record RepairRecommendationResponse(Long inventoryId,
                                           RepairActionApi recommendedAction,
                                           BigDecimal repairCost,
                                           BigDecimal newItemPrice,
                                           Integer remainingDurabilityDays,
                                           List<String> reasons) {}
```

**History (FR-INV-6).** Объединение четырёх источников по `inventoryId`:

| `type` | Источник | `date` | `description` | `amount` | `referenceId` |
|---|---|---|---|---|---|
| `PURCHASE` | `Purchase` | `date.atStartOfDay()` | `source` | `price` | `purchase.id` |
| `RENT` | `Rent` | `startat` | `"Аренда #" + id` | `null` (цены аренды нет) | `rent.id` |
| `REPAIR` | `RepairRequest` | `createdat` | `description`, если `null` → `"Заявка на ремонт #" + id` | `price` (`0` = «не оценено») | `repair.id` |
| `WRITE_OFF` | `WriteOff` | `date.atStartOfDay()` | `reason` в UPPERCASE (API) | `null` | `writeoff.id` |

- Сортировка: `date desc`, затем `type asc`, затем `referenceId desc`.
- `404`, если предмета нет. Не-MANAGER: `403`, если текущее размещение отсутствует или
  `spotId != principal.spotId()` (fail-closed, как OI-7).
- Пустой список допустим (`[]`) — если записей нет.
- Запросы (бюджет ≤6, P1-03): `inventory` (404-check) + `placement header` (1 join-запрос
  `InventoryRepository.findPlacementHeader(id)`) + 4 выборки по `inventoryId` = **6**.
  `InventoryBatchLoader` (3 запроса) здесь **не использовать** — выходит за бюджет.
  `PlacementHeaderRow(long spotId, String spotAddress)` — новый record в
  `inventory/repository`; JPQL:
  `select new ru.itmo.is.inventory.repository.PlacementHeaderRow(s.id.spotId, rs.address)
   from InStock s, RentalSpot rs where s.id.spotId = rs.id and s.id.inventoryId = :id
   order by s.id.spotId asc` (берётся первая строка, OQ-20).
  Репозитории: `List<...> findAllByInventoryId(long inventoryId)` (добавить в
  `PurchaseRepository`, `RentRepository`, `RepairRequestRepository`, `WriteOffRepository`).

**Pricing (FR-INV-7).**

- `price >= 0`; `404`, если предмета нет; `404`, если точки нет
  (`RentalSpotRepository.existsById`).
- Upsert: `PricingRepository.findById(new PricingId(inventoryId, spotId))` → обновить `price`,
  иначе создать **через no-arg конструктор + setId/setPrice** (`new Pricing()` — all-args
  конструктора в P0-сущности нет). `204`. Транзакция `@Transactional`.

**Attention (FR-INV-8).**

- Критерии (OR): `condition = 'damaged'`; `state IN ('needs_repair','in_repair')`;
  `bookingpercent >= 70` (порог — OI-P1-4).
- `condition IS NULL` трактуется как `GOOD` (OQ-15): в критерий `DAMAGED` не попадает, в ответе
  `condition` никогда не `null` (`GOOD`). Для damage-проверок используется
  `condition IS NOT NULL AND condition <> 'damaged'` либо `coalesce(condition,'good') <> 'damaged'`.
- `reason` — совпавшие причины через запятую в фиксированном порядке:
  `DAMAGED`, `NEEDS_REPAIR`, `IN_REPAIR`, `HIGH_WEAR` (например `DAMAGED,HIGH_WEAR`).
- `spotId` (MANAGER) — фильтр через `InStock`; без `spotId` — вся сеть. Предмет без `InStock`
  включается (поля `spotId`/`spotAddress` = `null`).
- Сортировка `inventoryId asc`; пагинации нет. `typeName` и адреса — пакетно (≤3 запроса).

**Repair recommendation (FR-INV-9).**

- `404`, если предмета нет.
- `newItemPrice` — `price` последней покупки (`date desc, id desc`; `PurchaseRepository
  .findTopByInventoryIdOrderByDateDescIdDesc`), иначе `null`.
- `durabilityDays` = `InventoryType.durability.toDays()`; `usedDays` = `today - min(purchase.date)`
  (≥0); `remainingDurabilityDays = max(0, durabilityDays - usedDays)`, иначе `null`.
- `repairCost` — последняя заявка с `price > 0` (`findTopByInventoryIdAndPriceGreaterThanOrderByIdDesc(id, 0f)`),
  иначе `null`.
- Действие по первому совпавшему правилу:
  1. `state = written_off` → `WRITE_OFF`;
  2. `repairCost != null && newItemPrice != null && repairCost > 0.6 * newItemPrice` → `WRITE_OFF`;
  3. `remainingDurabilityDays != null && remainingDurabilityDays == 0` → `WRITE_OFF`;
  4. `condition = damaged` (при `condition IS NULL` считается `GOOD`) или
     `state IN (needs_repair, in_repair)` → `REPAIR`;
  5. иначе `DEFER`.
- `reasons[]` — русские строки-обоснования (минимум одна): состояние, статус, износ
  (`wearPercent`), остаток ресурса, сравнение стоимости ремонта с ценой нового, отсутствие
  данных о покупке. Эвристика — OI-P1-5.

Сигнатуры:

```java
// inventory/service/InventoryHistoryService.java
@Transactional(readOnly = true)
public List<HistoryEntryResponse> history(long inventoryId, AppPrincipal principal);

// inventory/service/InventoryInsightsService.java
@Transactional(readOnly = true) public List<AttentionItemResponse> attention(Long spotId);
@Transactional(readOnly = true) public RepairRecommendationResponse repairRecommendation(long inventoryId);

// inventory/service/InventoryService.java (дополнение)
@Transactional public void setPricing(long inventoryId, PricingRequest request);
```

### 14.6. Transfers: remove item / cancel (FR-TRF-7/8)

| Метод, путь | Роль | Ответ | Коды |
|---|---|---|---|
| `DELETE /transfers/{id}/inventory/{inventoryId}` | EMPLOYEE | `200 TransferResponse` | 401, 403, 404, 409 |
| `POST /transfers/{id}/cancel` | MANAGER | `200 TransferResponse` | 401, 403, 404, 409 |

**Remove item (FR-TRF-7).** Порядок проверок:

1. transfer не найден → `404 NOT_FOUND`;
2. не-MANAGER и `principal.spotId != SenderSpotID` → `403 FORBIDDEN`;
3. `status != created` → `409 TRANSFER_INVALID_STATE`;
4. строки `Package(transferId, inventoryId)` нет → `404 NOT_FOUND`;
5. удалить строку `Package` (`findByTransferIdAndInventoryId` → `delete`);
6. компенсация (§6.3 п.3): если `InStock(sender, inventory)` нет — создать **через no-arg
   конструктор + `setId(new InStockId(senderSpotId, inventoryId))`** (all-args конструктора
   в P0-сущности `InStock` нет); `Inventory.state = 'available'`
   (BookingPercent/Condition не менять);
7. вернуть обновлённый `TransferResponse`.

**Cancel (FR-TRF-8).** MANAGER, `404`; `status ∉ (created, in_transit)` → `409`;
`status = cancelled`; для **каждого** предмета посылки — та же компенсация (п.6);
строки `Package` **сохраняются** как история (OQ-8). Ответ — `TransferResponse`.

Сигнатуры (`transfer/service/TransferService.java`, дополнение):

```java
@Transactional
public TransferResponse removeItem(long transferId, long inventoryId, AppPrincipal principal);
@Transactional
public TransferResponse cancel(long transferId);
```

Репозиторий:

```java
PackageItemRepository: Optional<PackageItem> findByTransferIdAndInventoryId(long transferId,
                                                                          long inventoryId);
```

Замечание: `trg_package_add_item` срабатывает только на `INSERT`, поэтому возврат предмета —
явная компенсация в сервисе (P0-подход сохранён). Порядок в транзакции: изменить/удалить
`Package` → `flush()` → компенсация `InStock`/`Inventory` → `flush()` → собрать
`TransferResponse` (иначе ответ покажет устаревший состав).

### 14.7. Notifications: read-all / create (FR-NTF-4/5)

| Метод, путь | Роль | Body | Ответ | Коды |
|---|---|---|---|---|
| `POST /notifications/read-all` | EMPLOYEE | — | `204` | 401, 403 |
| `POST /notifications` | MANAGER | `NotificationCreateRequest` | `201 NotificationResponse` | 400, 401, 403, 404 |

```java
public record NotificationCreateRequest(
        @NotEmpty List<@NotNull Long> employeeIds,
        @NotBlank String message) {}
```

- `read-all`: одним `UPDATE` все `AddressTo` текущего сотрудника с `isRead=false` →
  `isRead=true`, `readAt=DbClock.now()`. Идемпотентно; `204` даже при 0 строк.
  Репозиторий:

```java
@Modifying(clearAutomatically = true, flushAutomatically = true)
@Query("update AddressTo a set a.isRead = true, a.readAt = :readAt " +
       "where a.employeeId = :employeeId and a.isRead = false")
int markAllRead(@Param("employeeId") long employeeId, @Param("readAt") LocalDateTime readAt);
```

  (`AddressTo` — field-access, имя атрибута `isRead`.)
- `create`: `employeeIds` пустой → `400` (`field=employeeIds`); `null`-элемент → `400`;
  дубликаты → `400` (`field=employeeIds`, OI-P1-6); все сотрудники должны существовать →
  `404 NOT_FOUND` (detail содержит отсутствующие id); `message` not blank.
  Создать `Notification`, `saveAndFlush`, `EntityManager.refresh` (получить `createdat`),
  затем `AddressTo` по каждому получателю (`isRead=false`, `readAt=null`).
  Ответ: `NotificationResponse(id, message, createdAt, isRead=false, readAt=null)` —
  семантика «ещё никем не прочитано», `OI-P1-6`.
- `AddressTo.EmployeeID/NotificationID` — NOT NULL; дубликаты `(employeeId, notificationId)`
  исключены проверкой дубликатов входа.

Сигнатуры (`notification/service/NotificationService.java`, дополнение):

```java
@Transactional public void markAllRead(AppPrincipal principal);
@Transactional public NotificationResponse create(NotificationCreateRequest request);
```

### 14.8. Analytics: financial / inventory / reports / export (FR-ANL-2…5)

| Метод, путь | Роль | Query | Ответ | Коды |
|---|---|---|---|---|
| `GET /analytics/financial` | MANAGER | `from?`, `to?`, `spotId?` | `200 FinancialReportResponse` | 400, 401, 403 |
| `GET /analytics/inventory` | MANAGER | `from?`, `to?`, `spotId?`, `typeId?` | `200 InventoryReportResponse` | 400, 401, 403 |
| `GET /analytics/reports` | MANAGER | `type`(обяз.), `from?`, `to?`, `spotId?`, `typeId?` | `200 ReportResponse` | 400, 401, 403 |
| `GET /analytics/reports/export` | MANAGER | `type`(обяз.), `format`(обяз.), `from?`, `to?`, `spotId?` | файл (`text/csv` / `...spreadsheetml.sheet`) | 400, 401, 403 |

```java
public record FinancialRowResponse(String category, BigDecimal amount) {}
public record FinancialReportResponse(LocalDate from, LocalDate to, Long spotId,
                                      List<FinancialRowResponse> rows,
                                      BigDecimal income, BigDecimal expenses, BigDecimal profit) {}

public record InventoryReportRowResponse(Long typeId, String typeName, Float size,
                                         long total, long rented, long available,
                                         long needsRepair, long writtenOff,
                                         BigDecimal utilizationPercent) {}
public record InventoryReportResponse(LocalDate from, LocalDate to, Long spotId,
                                      List<InventoryReportRowResponse> rows) {}

public record ReportResponse(ReportTypeApi type, LocalDate from, LocalDate to, Long spotId,
                             LocalDateTime generatedAt, List<String> columns,
                             List<Map<String, Object>> rows, Map<String, Object> totals) {}

public record ReportFile(String filename, String contentType, byte[] content) {}
```

`ReportTypeApi { FINANCIAL, INVENTORY }`, `ExportFormatApi { CSV, XLSX }` — API-only enum'ы.

**Период и валидация (общие с dashboard).** `from` default = первый день текущего месяца,
`to` default = сегодня (`DbClock.now().toLocalDate()`), `from > to` → `400 VALIDATION_ERROR`
(`field=from`). Период: `[from 00:00, to+1d 00:00)`.

**Financial (FR-ANL-2).** Использует существующие методы `AnalyticsRepository`
(`sumBookingRevenue`, `sumPurchases`, `sumCompletedRepairs`; формулы — D-ANL):

| `rows[].category` | Сумма |
|---|---|
| `rent_income` | `SUM(booking.bookingprice)`, `bookingstart ∈ период` (+`spotId`) |
| `purchases` | `SUM(purchase.price)`, `date ∈ [from, to]` (+`spotId` через `InStock`) |
| `repairs` | `SUM(repairrequest.price)`, `status='completed'`, `completedat ∈ период` (+`spotId`) |

`income = rent_income`; `expenses = purchases + repairs`; `profit = income - expenses`.
Ровно 3 строки в указанном порядке; все суммы — `BigDecimal` scale 2.

**Inventory report (FR-ANL-3).** Текущее состояние парка (не историческое — OI-P1-3):

```sql
SELECT i.type AS "typeId", it.name AS "typeName", i.size AS "size",
       COUNT(*) AS "total",
       COUNT(*) FILTER (WHERE i.state = 'rented')                       AS "rented",
       COUNT(*) FILTER (WHERE i.state = 'available')                    AS "available",
       COUNT(*) FILTER (WHERE i.state IN ('needs_repair','in_repair'))  AS "needsRepair",
       COUNT(*) FILTER (WHERE i.state = 'written_off')                  AS "writtenOff"
FROM inventory i JOIN inventorytype it ON it.id = i.type
WHERE (:spotId IS NULL OR EXISTS (SELECT 1 FROM instock s
        WHERE s.inventoryid = i.id AND s.spotid = :spotId))
  AND (:typeId IS NULL OR i.type = :typeId)
GROUP BY i.type, it.name, i.size
ORDER BY it.name ASC, i.size ASC
```

`utilizationPercent = 100 * rented / total` (0.00 при `total=0`), scale 2.
`booked`/`in_transfer`/`in_repair` входят в `total`, но не в отдельные счётчики (только
`needsRepair` включает `in_repair`). `from`/`to` **только валидируются и возвращаются в ответе**;
счётчики всегда отражают **текущее** состояние `Inventory` и не фильтруются периодом
(P1-10, OI-P1-3).

**Generic report (FR-ANL-4).**

- `FINANCIAL`: `columns = ["category","amount"]`; `rows` — 3 финансовые строки;
  `totals = {"income":…, "expenses":…, "profit":…}`.
- `INVENTORY`: `columns = ["typeId","typeName","size","total","rented","available",
  "needsRepair","writtenOff","utilizationPercent"]`; `rows` — строки inventory-отчёта;
  `totals = {"total":…, "rented":…, "available":…, "needsRepair":…, "writtenOff":…,
  "utilizationPercent":…}` (суммы счётчиков, utilization пересчитан).
- `generatedAt = DbClock.now()`; ключи `rows`/`totals` — `LinkedHashMap` (порядок = `columns`).
- `type` отсутствует → `400` (`MissingServletRequestParameterException`); неизвестное значение →
  `400 VALIDATION_ERROR`.

**Export (FR-ANL-5).** `format ∈ {CSV, XLSX}`; файл строится из того же отчёта, что
`GET /analytics/reports` (для `INVENTORY` — без `typeId`, его нет в контракте экспорта).
Заголовки ответа:

- `Content-Type: text/csv;charset=UTF-8` либо
  `application/vnd.openxmlformats-officedocument.spreadsheetml.sheet`;
- `Content-Disposition: attachment; filename="report-<TYPE>-<from>-<to>.<csv|xlsx>"`;
- тело — `byte[]` (`Content-Length` выставляет Spring).

Контроллер возвращает `ResponseEntity<byte[]>` с этими заголовками; `ReportFile` — внутренний
тип сервисного слоя.

CSV: UTF-8 без BOM, разделитель `,`, перевод строки `\r\n`; первая строка — `columns`;
затем строки; затем пустая строка и блок итогов: `TOTAL,<key>,<value>`.
Экранирование: поле с `,`, `"`, `\r`, `\n` → в кавычках, внутренние `"` удваиваются.
Числа: `BigDecimal.toPlainString()`; `size` — `Float.toString`; даты — ISO.
XLSX: `XSSFWorkbook`, лист `Report`, строка 0 — заголовки, далее данные, затем пустая строка
и блок `TOTAL` (3 колонки). Закрывать workbook в `try-with-resources`; никаких temp-файлов.
`400` при неизвестном `format`/`type`.

Сигнатуры:

```java
// analytics/service/AnalyticsService.java (дополнение)
@Transactional(readOnly = true)
public FinancialReportResponse financial(LocalDate from, LocalDate to, Long spotId);
@Transactional(readOnly = true)
public InventoryReportResponse inventoryReport(LocalDate from, LocalDate to,
                                               Long spotId, Long typeId);

// analytics/service/ReportService.java (новый)
@Transactional(readOnly = true)
public ReportResponse report(ReportTypeApi type, LocalDate from, LocalDate to,
                             Long spotId, Long typeId);
@Transactional(readOnly = true)
public ReportFile export(ReportTypeApi type, ExportFormatApi format,
                         LocalDate from, LocalDate to, Long spotId);
```

`ReportService` переиспользует `AnalyticsService.financial/inventoryReport` (не дублирует SQL).

Писатели файлов (контракт):

```java
// analytics/export/CsvReportWriter.java
public byte[] write(ReportResponse report);

// analytics/export/XlsxReportWriter.java
public byte[] write(ReportResponse report);
```

`ReportService.export(...)` вызывает `report(type, from, to, spotId, null)`, затем соответствующий
writer, и возвращает `ReportFile(filename, contentType, bytes)`.

### 14.9. Analytics: forecast / transfer-advice (FR-ANL-6/7)

| Метод, путь | Роль | Query | Ответ | Коды |
|---|---|---|---|---|
| `GET /analytics/forecast` | MANAGER | `from?`, `to?`, `spotId?` | `200 ForecastItemResponse[]` | 400, 401, 403 |
| `GET /analytics/transfer-advice` | MANAGER | `horizonDays?` (1..30, default 3) | `200 TransferAdviceResponse[]` | 400, 401, 403 |

```java
public record ForecastItemResponse(LocalDate forecastDate, Long spotId, Long typeId,
                                   String typeName, Float size, long amount,
                                   DemandLevelApi demandLevel) {}

public record TransferAdviceResponse(Long senderSpotId, Long recipientSpotId, Long typeId,
                                     String typeName, Float size, long amount,
                                     BigDecimal estimatedTransferCost,
                                     BigDecimal expectedRevenue,
                                     boolean profitable, String reason) {}

public enum DemandLevelApi { LOW, MEDIUM, HIGH, PEAK }
```

**Forecast (FR-ANL-6).**

- `from` default = сегодня, `to` default = сегодня + 3 дня; `from > to` → `400` (`field=from`).
- Источник — таблица `demandforecast` (P1-сущность `DemandForecast`, §14.10). Фильтр
  `forecastdate BETWEEN :from AND :to`, `spotId` опционален.
- Сортировка: `forecastDate asc, spotId asc, typeId asc, size asc`.
- `amount` — `amount` строки (может быть 0).
- `demandLevel` — относительно **максимума `amount` в возвращаемом наборе** (OI-P1-14):
  `PEAK` при `amount >= 0.8*max`, `HIGH` при `>= 0.6*max`, `MEDIUM` при `>= 0.3*max`,
  иначе `LOW`. При `max == 0` или пустом наборе — все `LOW`/пустой массив.
- `typeName` — пакетная подгрузка `InventoryType`.

**Transfer advice (FR-ANL-7).**

- `horizonDays` default 3, `1..30`; вне диапазона → `400 VALIDATION_ERROR`
  (`field=horizonDays`).
- Период: `[today, today + horizonDays]` (включительно).
- `demand(type, size, spot)` = `SUM(demandforecast.amount)` за период.
- `available(type, size, spot)` = `COUNT(inventory)` где `state='available'`,
  `condition IS NULL OR condition <> 'damaged'`, по `InStock`.
- Для каждой пары `(type, size)`:
  1. для точки `r` вычислить `deficit = demand - available`; если `deficit <= 0` — пропустить;
  2. среди точек `s != r` с `surplus = available - demand > 0` выбрать `s` с максимальным
     `surplus` (tie-break: меньший `spotId`);
  3. `amount = min(deficit, surplus)`; если `amount <= 0` — пропустить;
  4. вычесть `amount` из `surplus[s]` и из `deficit[r]` (жадное распределение);
  5. добавить строку.
- Сортировка результата: `typeId asc, size asc, recipientSpotId asc, senderSpotId asc`.
- `estimatedTransferCost = null`, `expectedRevenue = null` (в схеме нет тарифов по паре
  type/size/точка); `profitable = amount > 0` (все выданные строки — `true`);
  `reason` — русская строка вида `"Дефицит на точке 2: спрос 12, доступно 3; излишек на точке 1: 5"`.
  Экономика не определена контрактом — `OI-P1-7`.

### 14.10. Storage: `DemandForecast` и добавления в репозитории

**Сущность** `analytics/domain/DemandForecast.java` (создаётся в M13; P2-сущности
`Opponents`/`OpponentPrices` **не создаются**):

| Поле | Колонка | Java | Прим. |
|---|---|---|---|
| `id` | — | `@EmbeddedId DemandForecastId` | составной PK |
| `id.inventoryTypeId` | `inventorytype` | `Long` | NOT NULL (FK CASCADE) |
| `id.spotId` | `spotid` | `Long` | NOT NULL (FK CASCADE) |
| `id.size` | `size` | `Float` | входит в PK после `01_migration.sql` |
| `id.forecastDate` | `forecastdate` | `LocalDate` | NOT NULL, DEFAULT `CURRENT_DATE` |
| `amount` | `amount` | `Integer` | `CHECK (>=0)`, nullable в DDL |

`DemandForecastId` — `@Embeddable`, `Serializable`, **no-arg + all-args** конструкторы,
`equals/hashCode`; `@Column(name=…)` на каждом поле.

```java
@Entity
@Table(name = "demandforecast")                          // P1-07: явно
public class DemandForecast {
    @EmbeddedId private DemandForecastId id;
    @Column(name = "amount") private Integer amount;
    // getters/setters
}

@Embeddable
public class DemandForecastId implements Serializable {
    @Column(name = "inventorytype") private Long inventoryTypeId;   // P1-07: явно
    @Column(name = "spotid")        private Long spotId;
    @Column(name = "size")          private Float size;
    @Column(name = "forecastdate")  private LocalDate forecastDate;
    // no-arg + all-args, equals/hashCode
}
```

`amount` в DDL nullable: при чтении `null` трактуется как `0` (в сервисе/маппере), в API
`amount` — всегда число.

```java
public interface DemandForecastRepository extends JpaRepository<DemandForecast, DemandForecastId> {
    @Query("""
        select f from DemandForecast f
        where f.id.forecastDate between :from and :to
          and (:spotId is null or f.id.spotId = :spotId)
        order by f.id.forecastDate asc, f.id.spotId asc,
                 f.id.inventoryTypeId asc, f.id.size asc
        """)
    List<DemandForecast> findForecast(@Param("from") LocalDate from,
                                      @Param("to") LocalDate to,
                                      @Param("spotId") Long spotId);
}
```

**Добавления в `AnalyticsRepository`** (M12/M13, native, проекции — интерфейсы с
кавычками в алиасах, как `NotificationRow`):

```java
public interface InventoryReportRow {
    Long getTypeId(); String getTypeName(); Float getSize();
    long getTotal(); long getRented(); long getAvailable();
    long getNeedsRepair(); long getWrittenOff();
}

public interface ForecastAggregateRow {
    Long getTypeId(); Float getSize(); Long getSpotId(); Long getAmount();
}

public interface AvailableStockRow {
    Long getTypeId(); Float getSize(); Long getSpotId(); long getAvailable();
}
```

- `List<InventoryReportRow> inventoryReport(Long spotId, Long typeId)` — SQL из §14.8.
- `List<ForecastAggregateRow> sumForecast(LocalDate fromDate, LocalDate toDate, Long spotId)`:

```sql
SELECT d.inventorytype AS "typeId", d.size AS "size", d.spotid AS "spotId",
       COALESCE(SUM(d.amount), 0) AS "amount"
FROM demandforecast d
WHERE d.forecastdate >= :fromDate AND d.forecastdate <= :toDate
  AND (:spotId IS NULL OR d.spotid = :spotId)
GROUP BY d.inventorytype, d.size, d.spotid
ORDER BY d.inventorytype, d.size, d.spotid
```

- `List<AvailableStockRow> availableStock()`:

```sql
SELECT i.type AS "typeId", i.size AS "size", s.spotid AS "spotId", COUNT(*) AS "available"
FROM inventory i JOIN instock s ON s.inventoryid = i.id
WHERE i.state = 'available'
  AND (i.condition IS NULL OR i.condition <> 'damaged')
GROUP BY i.type, i.size, s.spotid
```

**История** (M10) — методы `findAllByInventoryId(long)` в `PurchaseRepository`,
`RentRepository`, `RepairRequestRepository`, `WriteOffRepository`.

### 14.11. Build: экспорт XLSX

`build.gradle` (M12, дополнение к §4.1):

```groovy
implementation 'org.apache.poi:poi-ooxml:5.4.1'
```

- CSV — вручную, без библиотек.
- Версия фиксирована. Если `poi-ooxml:5.4.1` не резолвится — **блокер**: engineer сообщает
  координатору, версию молча не меняет (`OI-P1-8`).
- POI тянет транзитивные зависимости; `bootJar` вырастет. Ограничение по времени сборки не
  меняется. Никаких `poi-scratchpad`/`poi-examples`.

**Precheck до начала M12 (P1-09):**

```
.\gradlew.bat dependencies --configuration runtimeClasspath | Select-String "poi-ooxml"
```

Если координата не найдена — **не начинать M12**. План B (только с согласования координатора):
XLSX собирается вручную через `java.util.zip.ZipOutputStream` и минимальный OOXML
(`[Content_Types].xml`, `_rels/.rels`, `xl/workbook.xml`, `xl/_rels/workbook.xml.rels`,
`xl/worksheets/sheet1.xml` с inline-строками; без стилей), данные — те же, что CSV. В этом
режиме тест XLSX читает ZIP/XML напрямую (без POI). Без плана B модуль блокируется.

---

## 15. P1-модули (M9…M13)

> Правила те же, что §9: модуль компилируется и тестируется отдельно, зависимости — только
> назад. P0-файлы правятся **только** добавлением методов/полей, перечисленных ниже.

### M9 — Employees admin + Catalog CRUD

**Target files:**

- `employee/web/EmployeeController.java` [M] (`@Validated`, 5 P1-эндпоинтов), `employee/service/EmployeeService.java` [M],
  `employee/mapper/EmployeeMapper.java` [M], `employee/repository/EmployeeRepository.java` [M],
  `employee/repository/EmployeeSpecifications.java` [+],
  `employee/web/dto/EmployeeUpdateRequest.java` [+], `employee/web/dto/ResetPasswordRequest.java` [+]
- `catalog/web/CatalogController.java` [M], `catalog/service/CatalogService.java` [M],
  `catalog/mapper/CatalogMapper.java` [M],
  `catalog/web/dto/SpotRequest.java` [+], `catalog/web/dto/InventoryTypeRequest.java` [+],
  `catalog/web/dto/RepairCenterResponse.java` [+]
- `common/error/ErrorCode.java` [M] (`ENTITY_IN_USE`), `common/web/SortParameters.java` [+],
  `common/web/SortWhitelist.java` [M] (`SortWhitelist.EMPLOYEE`)
- репозитории: `InStockRepository`, `RentRepository`, `TransferRepository`, `PricingRepository`,
  `InventoryRepository`, `PurchaseRepository`, `RepairCenterRepository` [M] — методы из §14.4
- тесты: `src/test/java/ru/itmo/is/m9/**` (owner — `test-designer`)

**Dependencies:** P0 M1–M3 (сущности, security, errors), M2 (employees).

**Responsibilities:** FR-EMP-2…6, FR-CAT-3/4/5/7/8/9/10 — по §14.3/§14.4.

**Verification criteria:**

1. `.\gradlew.bat test --tests "ru.itmo.is.m9.*"` — зелёный.
2. `GET /api/employees` MANAGER: пагинация/фильтры/`search`/`sort`; CLIENT/EMPLOYEE → `403`;
   без токена → `401`.
3. `PATCH /employees/{id}`: absent vs `null` (в т.ч. снятие точки), `EMAIL_TAKEN` (409),
   `404`, пустое тело → `400 field=body`.
4. `DELETE /employees/{id}`: `204`; `Rent.EmployeeID` стал `NULL` (проверка SQL).
5. `reset-password`: вход с новым паролем работает, старый refresh отозван (`401 REFRESH_TOKEN_INVALID`).
6. `POST/PATCH /spots`, `/inventory-types`: `201/200`, `400` на пустые/длинные значения,
   `durabilityDays` round-trip (730), `PATCH` с `null` очищает `Durability`.
7. `DELETE /spots/{id}`: `409 ENTITY_IN_USE` при `InStock`/`Rent`/`Transfer`/`Pricing`;
   `DELETE /inventory-types/{id}`: `409` при `Inventory`/`Purchase`.
8. `GET /api/repair-centers` EMPLOYEE → `200`, отсортировано по `id`; CLIENT → `403`.
9. `EmployeeListIT` — число SQL не зависит от `size` (3).
10. Регресс P0 (`clean build`) не сломан.

**Risks:** pre-check + гонка FK (см. `OI-P1-2`); `sort` через raw-параметры тем же способом, что
`InventoryController.rawSortParameters`;
`email` уникальность в двух таблицах (гонка с регистрацией клиента — OQ-1).

---

### M10 — Inventory extras

**Target files:**

- `inventory/web/InventoryController.java` [M] (4 эндпоинта),
  `inventory/service/InventoryService.java` [M] (`setPricing`),
  `inventory/service/InventoryHistoryService.java` [+],
  `inventory/service/InventoryInsightsService.java` [+],
  `inventory/mapper/InventoryExtrasMapper.java` [+],
  `inventory/web/dto/HistoryEntryResponse.java` [+],
  `inventory/web/dto/PricingRequest.java` [+],
  `inventory/web/dto/AttentionItemResponse.java` [+],
  `inventory/web/dto/RepairRecommendationResponse.java` [+],
  `common/api/RepairActionApi.java` [+]
- репозитории: `PurchaseRepository`, `RentRepository`, `RepairRequestRepository`,
  `WriteOffRepository` [M] (`findAllByInventoryId`, `findTopBy...`);
  `InventoryRepository` [M] (`findPlacementHeader`), `inventory/repository/PlacementHeaderRow.java` [+]
- тесты: `src/test/java/ru/itmo/is/m10/**`

**Dependencies:** P0 M1, M4, M6 (entities/repos, `InventoryBatchLoader`, `AccessGuard`).

**Responsibilities:** FR-INV-6/7/8/9 — по §14.5.

**Verification criteria:**

1. `.\gradlew.bat test --tests "ru.itmo.is.m10.*"`.
2. History: 4 типа записей, сортировка `date desc,type asc,ref desc`; `404`; `403`
   для чужой точки; пустой массив при отсутствии записей.
3. Pricing upsert: вставка и обновление существующей `(inventoryId, spotId)`; `404`
   на предмет/точку; `400` на `price<0`.
4. Attention: попадают `damaged`, `needs_repair`, `in_repair`, `bookingpercent>=70`;
   `reason` в фиксированном порядке; `spotId`-фильтр; MANAGER-only.
5. Recommendation: все 5 правил (включая `WRITE_OFF` по цене/ресурсу и `DEFER`),
   `reasons[]` непуст; `404`.
6. Число SQL: history ≤6, attention ≤5, recommendation ≤6 (P1-03).
7. Регресс P0 зелёный.

**Risks:** route `/inventory/attention` vs `/inventory/{id}` (D-P1-02 — проверить тестом);
`Purchase.date`/`WriteOff.date` — `LocalDate`, время 00:00; `0` в `RepairRequest.price` —
не «бесплатно», а «не оценено».

---

### M11 — Transfers remove/cancel + Notifications read-all/create

**Target files:**

- `transfer/web/TransferController.java` [M], `transfer/service/TransferService.java` [M],
  `transfer/repository/PackageItemRepository.java` [M]
- `notification/web/NotificationController.java` [M],
  `notification/service/NotificationService.java` [M] (+ `EntityManager` для
  `refresh(notification)` после `saveAndFlush`: `createdAt` — `insertable=false`),
  `notification/mapper/NotificationMapper.java` [M],
  `notification/web/dto/NotificationCreateRequest.java` [+],
  `notification/repository/AddressToRepository.java` [M]
- тесты: `src/test/java/ru/itmo/is/m11/**`

**Dependencies:** P0 M7 (transfers/notifications) + `EmployeeRepository` из M1 (проверка
существования получателей). M9 **не требуется** (модуль не зависит от employees admin).

**Responsibilities:** FR-TRF-7/8, FR-NTF-4/5 — по §14.6/§14.7.

**Verification criteria:**

1. `.\gradlew.bat test --tests "ru.itmo.is.m11.*"`.
2. removeItem: `200`; `Package` удалён; `InStock(sender, inv)` восстановлен;
   `Inventory.state='available'`; `404` (transfer/строка), `403`, `409` вне `created`.
3. cancel: `200` из `created` и `in_transit`; `409` из `delivered/cancelled`;
   все предметы возвращены на точку-отправителя; строки `Package` сохранены.
4. read-all: `204`, все `isRead=true`, `readAt` заполнен; повтор идемпотентен.
5. create: `201`, `AddressTo` для каждого получателя, `createdAt` заполнен, `isRead=false`;
   `404` при несуществующем сотруднике; `400` при пустом/дублирующемся `employeeIds`.
6. Компенсации атомарны: сбой на середине списка не оставляет частичных изменений.
7. Регресс P0 зелёный.

**Risks:** `trg_package_add_item` не срабатывает на DELETE — только явная компенсация;
`InStock` может уже существовать (проверять перед вставкой); `Transfer.status` менять
через JPA-сущность + `saveAndFlush`.

---

### M12 — Analytics financial/inventory/reports/export

**Target files:**

- `analytics/web/AnalyticsController.java` [M] (`@Validated`; 4 P1-эндпоинта),
  `analytics/service/AnalyticsService.java` [M],
  `analytics/service/ReportService.java` [+],
  `analytics/export/CsvReportWriter.java` [+],
  `analytics/export/XlsxReportWriter.java` [+],
  `analytics/repository/AnalyticsRepository.java` [M],
  `analytics/repository/InventoryReportRow.java` [+],
  `analytics/web/dto/FinancialRowResponse.java` [+],
  `analytics/web/dto/FinancialReportResponse.java` [+],
  `analytics/web/dto/InventoryReportRowResponse.java` [+],
  `analytics/web/dto/InventoryReportResponse.java` [+],
  `analytics/web/dto/ReportResponse.java` [+],
  `analytics/export/ReportFile.java` [+]
- `common/api/ReportTypeApi.java` [+], `common/api/ExportFormatApi.java` [+]
- `build.gradle` [M] (POI)
- тесты: `src/test/java/ru/itmo/is/m12/**`

**Dependencies:** P0 M8 (`AnalyticsRepository`, `AnalyticsService`, `DbClock`).

**Responsibilities:** FR-ANL-2/3/4/5 — по §14.8.

**Verification criteria:**

1. `.\gradlew.bat test --tests "ru.itmo.is.m12.*"`.
2. Financial: 3 строки в порядке, `profit = income - expenses`, `from>to` → `400`,
   EMPLOYEE/CLIENT → `403`.
3. Inventory: строки по (type,size), корректные счётчики на seed; `typeId`/`spotId`
   фильтры; `utilizationPercent` scale 2; пустой результат допустим.
4. Reports: `FINANCIAL`/`INVENTORY` — точные `columns`, `rows`, `totals`; `generatedAt`
   заполнен; отсутствие `type` → `400`.
5. Export CSV: `Content-Type text/csv`, `Content-Disposition` с именем, парсинг строк,
   экранирование `,`/`"`/перевода строки; XLSX читается POI (заголовки + данные + итоги).
6. Неизвестный `format`/`type` → `400`; `403` для не-MANAGER.
7. Число SQL на отчёт фиксировано (без роста от числа строк).
8. Регресс P0 зелёный.

**Risks:** POI-версия (`OI-P1-8`); `byte[]` в памяти (объём данных мал); `Content-Disposition`
не экспонируется CORS (клиент может игнорировать имя файла) — `OI-P1-9`.

---

### M13 — Analytics forecast / transfer-advice (+ `DemandForecast`)

**Target files:**

- `analytics/domain/DemandForecast.java` [+], `analytics/domain/DemandForecastId.java` [+]
- `analytics/repository/DemandForecastRepository.java` [+],
  `analytics/repository/ForecastAggregateRow.java` [+],
  `analytics/repository/AvailableStockRow.java` [+],
  `analytics/repository/AnalyticsRepository.java` [M]
- `analytics/service/ForecastService.java` [+],
  `analytics/service/TransferAdviceService.java` [+],
  `analytics/web/AnalyticsController.java` [M],
  `analytics/web/dto/ForecastItemResponse.java` [+],
  `analytics/web/dto/TransferAdviceResponse.java` [+],
  `common/api/DemandLevelApi.java` [+]
- тесты: `src/test/java/ru/itmo/is/m13/**`

**Dependencies:** M12 (аналитика, `AnalyticsRepository`), P0 M1 (маппинг, ошибки).

**Responsibilities:** FR-ANL-6/7 — по §14.9/§14.10.

**Verification criteria:**

1. `.\gradlew.bat test --tests "ru.itmo.is.m13.*"`.
2. `DemandForecast` читается/пишется (composite key), `forecastDate` — `LocalDate`.
3. Forecast: фильтры `from/to/spotId`, сортировка, `demandLevel` по правилам OI-P1-14;
   `from>to` → `400`; пустой набор → `[]`.
4. Transfer advice: `horizonDays` 1..30, `400` вне диапазона; жадное распределение
   (детерминированный порядок, `amount = min(deficit, surplus)`), `profitable=true`,
   `estimatedTransferCost/expectedRevenue = null`.
5. `reset.sql` содержит forecast-строки (см. §16.2), иначе тесты создают данные через API/SQL.
6. Регресс P0 + M9–M12 зелёный.

**Risks:** эвристика `demandLevel`/advice не определена контрактом (`OI-P1-5`, `OI-P1-7`);
`Size` в PK — `Float`, сравнение точное; `DemandForecast` seed есть только в `db/02_seed.sql`.

---

## 16. P1 test plan

### 16.1. Инфраструктура

- Переиспользуются `AbstractIntegrationTest`, `PostgresSupport`, `ApiTestClient`,
  `TestTokens`, `ProblemAssertions`; HTTP — `TestRestTemplate` на `/api/...` (без MockMvc).
- Пакеты тестов: `ru.itmo.is.m9.*` … `ru.itmo.is.m13.*` (по модулю).
- `@Min/@Max` на `page/size` и enum UPPERCASE — как в P0.
- Ошибки проверяются как `application/problem+json` с `code`/`instance`/`errors[]`.

### 16.2. Изменение `src/test/resources/db/reset.sql` (owner — `test-designer`)

Добавить **после** `setval`-блока (не меняя P0-строки):

```sql
INSERT INTO demandforecast (inventorytype, spotid, size, amount, forecastdate) VALUES
 (1,1,155,5,CURRENT_DATE + 1), (1,1,160,4,CURRENT_DATE + 1),
 (2,1,170,3,CURRENT_DATE + 1), (1,2,155,2,CURRENT_DATE + 1), (2,2,170,6,CURRENT_DATE + 1),
 (1,1,155,7,CURRENT_DATE + 2), (1,1,160,6,CURRENT_DATE + 2),
 (2,1,170,4,CURRENT_DATE + 2), (1,2,155,3,CURRENT_DATE + 2), (2,2,170,5,CURRENT_DATE + 2),
 (1,1,155,4,CURRENT_DATE + 3), (1,1,160,3,CURRENT_DATE + 3),
 (2,1,170,2,CURRENT_DATE + 3), (1,2,155,2,CURRENT_DATE + 3), (2,2,170,4,CURRENT_DATE + 3)
ON CONFLICT (inventorytype, spotid, size, forecastdate) DO UPDATE SET amount = EXCLUDED.amount;
```

Значения идентичны `db/02_seed.sql` (15 строк). `TRUNCATE` уже очищает `demandforecast`.

**P1-06: фикстуры для M10/M12/M13 (owner — `test-designer`).** Базовый `reset.sql` **не
расширяется** бизнес-строками (кроме forecast выше), чтобы не менять ожидания P0; данные
создаются внутри теста и изолируются следующим `reset.sql`.

| Тест | Как создать данные (точные шаги) |
|---|---|
| `InventoryAttentionIT` (bp ≥ 70) | `POST /inventory/purchases` под MANAGER: `{items:[{typeId:1,size:160,bookingPercent:85,purchasePrice:20000,source:"TestShop",spotId:1,rentalPrice:1500}]}` → новый `inventoryId`; при необходимости `POST /inventory/{id}/damage` (для `DAMAGED`) |
| `InventoryRecommendationIT` (`newItemPrice`, `repairCost`) | тот же purchase (`purchasePrice` = 20000); затем `POST /inventory/{id}/damage` + `PATCH /repair-requests/{rid}` `{price: 15000, status:"IN_PROGRESS"}` (15000 > 0.6·20000) → ожидать `WRITE_OFF`; для `REPAIR` — `price: 1000` |
| `AnalyticsFinancialIT` (purchase) | purchase из строки выше в периоде `[from,to]` (`Purchase.Date = CURRENT_DATE`) |
| `AnalyticsFinancialIT`/`AnalyticsReportsIT` (completed repair) | `POST /inventory/{id}/damage` → `PATCH /repair-requests/{rid}` `{price: 3000, status:"IN_PROGRESS"}` → `POST /repair-requests/{rid}/complete`; заявка попадает в `repairs`/`expenses` |
| `TransferAdviceIT` (surplus) | 12× `POST /inventory/purchases` `{typeId:2,size:170,bookingPercent:10,purchasePrice:20000,source:"TestShop",spotId:1,rentalPrice:2000}` (surplus на точке 1; demand `(2,170)` из forecast: spot1=9, spot2=15) → ожидать совет `1→2`, `amount=3` |

Все созданные `Inventory/Purchase/RepairRequest` остаются в БД до конца теста; следующий
`@BeforeEach reset.sql` их удаляет. P0-инварианты (`inventory 1 = rented`,
`inventory 5 = available`, три точки) не затрагиваются.

### 16.3. Новые тест-классы

| Модуль | Классы | Покрытие |
|---|---|---|
| M9 | `EmployeeListIT` (6) | пагинация, фильтры `position/spotId/search`, `sort`, 403 |
| | `EmployeeGetIT` (3) | 200/404/403 |
| | `EmployeeUpdateIT` (8) | presence-aware, `null`-семантика, `EMAIL_TAKEN`, 404 |
| | `EmployeeDeleteIT` (3) | 204, 404, `Rent.EmployeeID=NULL` |
| | `EmployeeResetPasswordIT` (4) | новый пароль, отзыв refresh, 400/404 |
| | `CatalogSpotCrudIT` (8) | create/patch/delete, 400, 404, 409 (`InStock`/`Rent`/`Transfer`/`Pricing`) |
| | `CatalogTypeCrudIT` (7) | create/patch (`durabilityDays` null/730), delete 409 |
| | `RepairCenterListIT` (3) | 200/403, сортировка |
| | `EmployeeQueryCountIT` (1) | SQL не растёт от `size` (3) |
| M10 | `InventoryHistoryIT` (6) | 4 типа, сортировка, пустой список, 404 |
| | `InventoryHistoryAccessIT` (3) | 403 чужая точка / нет `InStock` |
| | `InventoryPricingIT` (5) | upsert, 400, 404 (предмет/точка) |
| | `InventoryAttentionIT` (6) | критерии, `reason`, `spotId`, 403 |
| | `InventoryRecommendationIT` (6) | 5 правил + `404` |
| | `InventoryExtrasQueryCountIT` (2) | history ≤6, attention ≤5, recommendation ≤6 |
| M11 | `TransferRemoveItemIT` (6) | 200/404/403/409, компенсация |
| | `TransferCancelIT` (6) | оба статуса, 409, возврат всех предметов, `Package` сохранён |
| | `NotificationReadAllIT` (4) | 204, `isRead`/`readAt`, идемпотентность |
| | `NotificationCreateIT` (7) | 201, несколько `AddressTo`, 400 (пусто/дубликаты), 404, 403 |
| M12 | `AnalyticsFinancialIT` (5) | 3 строки, totals, 400, 403 |
| | `AnalyticsInventoryIT` (6) | счётчики, фильтры, utilization |
| | `AnalyticsReportsIT` (6) | columns/rows/totals, `type` отсутствует → 400 |
| | `AnalyticsExportCsvIT` (4) | Content-Type/Disposition, парсинг, экранирование |
| | `AnalyticsExportXlsxIT` (4) | POI-чтение, заголовки/данные/итоги |
| | `AnalyticsExportValidationIT` (3) | неизвестный `format`/`type` → 400, 403 |
| M13 | `DemandForecastMappingIT` (2) | composite key, `forecastDate` |
| | `ForecastIT` (6) | фильтры, сортировка, `demandLevel`, 400 |
| | `TransferAdviceIT` (6) | `horizonDays` 1..30, распределение, порядок, `400` |
| | `AnalyticsQueryCountIT` (2) | forecast ≤3, advice ≤4 |

### 16.4. Регрессия и приёмка

```
docker info
.\gradlew.bat clean compileJava
.\gradlew.bat test --tests "ru.itmo.is.m9.*"
.\gradlew.bat test --tests "ru.itmo.is.m10.*"
.\gradlew.bat test --tests "ru.itmo.is.m11.*"
.\gradlew.bat test --tests "ru.itmo.is.m12.*"
.\gradlew.bat test --tests "ru.itmo.is.m13.*"
.\gradlew.bat test --tests "ru.itmo.is.scope.*"     # scope (P2: P2ScopeIT → UnknownRoutesIT)
.\gradlew.bat clean build          # P1 + полный регресс P0 (371+)
```

Приёмка модуля = новый пакет (`mN.*`) + `ru.itmo.is.scope.*` + `clean build`.

**Правила миграции P0-тестов (P1-01):**

- **P0 business/contract-тесты не меняются** (auth, catalog read, availability, inventory P0,
  bookings, rents, repairs, transfers P0, notifications P0, dashboard, AC-CROSS).
- P0 **scope-тесты**, проверявшие отсутствие **P1-путей**, переводятся в P1: ассерты удаляются
  из P0-классов; соответствующие позитивные проверки появляются в P1-тестах.
- **P2-ассерты сохраняются** и переносятся в единый `P2ScopeIT`.
- Владелец миграции — **`test-designer`** (единственный владелец `src/test/**`); `engineer`
  тесты не правит.
- При конфликте фикстур — правка только `reset.sql` с сохранением P0-инвариантов
  (`inventory 1 = rented`, `inventory 5 = available`, три точки).

### 16.5. Миграция P0 scope-тестов (P1-01, owner — `test-designer`)

| Файл (P0) | Что делать |
|---|---|
| `src/test/java/ru/itmo/is/m3/CatalogIT.java` | Удалить метод `absentCatalogOperationsAreNotImplemented` (или все ассерты P1-путей в нём): `POST/PATCH/DELETE /spots`, `POST/PATCH/DELETE /inventory-types`, `GET /repair-centers`. P0-проверки `spotsArePublicAndSortedById`, `spotByIdIsReturned`, `unknownSpotIsNotFound`, `inventoryTypesArePublicAndSortedByName`, `invalidAuthorizationOnPublicCatalogEndpointsIsIgnored` **не менять**. |
| `src/test/java/ru/itmo/is/m4/InventoryScopeIT.java` | Удалить класс целиком (все его ассерты — P1: `history`, `pricing`, `attention`, `repair-recommendation`). Замена — позитивные тесты `m10/*`. |
| `src/test/java/ru/itmo/is/m7/NotificationScopeIT.java` | Удалить `p1NotificationOperationsAreAbsent`. Метод `p1OperationsDoNotChangeNotificationState` перенести в `m11/NotificationReadAllIT` и **инвертировать** (после `POST /notifications/read-all` `isRead=true`, `readAt` заполнен, счётчик уменьшился). |
| `src/test/java/ru/itmo/is/scope/P2ScopeIT.java` (новый) | Единый P2-scope: `/clients*`, `/opponents*`, repair-centers CRUD, `forecast/refresh`, `pricing-recommendation` → `404/405`. P1-пути здесь **не** проверяются как отсутствующие. **В P2 заменяется на `UnknownRoutesIT` (§21.2).** |

`P2ScopeIT` (MANAGER-токен, `TestRestTemplate`, пакет `ru.itmo.is.scope`):

```text
GET    /clients                          -> 404/405
GET    /clients/1                        -> 404/405
GET    /clients/1/history                -> 404/405
GET    /opponents                        -> 404/405
POST   /opponents                        -> 404/405
PATCH  /opponents/1                      -> 404/405
DELETE /opponents/1                      -> 404/405
GET    /opponents/1/prices               -> 404/405
PUT    /opponents/1/prices               -> 404/405
POST   /repair-centers                   -> 404/405
PATCH  /repair-centers/1                 -> 404/405
DELETE /repair-centers/1                 -> 404/405
POST   /analytics/forecast/refresh       -> 404/405
GET    /analytics/pricing-recommendation -> 404/405
```

Контроль: `GET /repair-centers` (P1) должен вернуть `200` в `m9/RepairCenterListIT`, а не `404`.

### 16.6. Миграция P0 unit-теста (P1-02, owner — `test-designer`)

`src/test/java/ru/itmo/is/unit/ErrorMappingTest.java`, метод
`errorCodeTableMatchesContract`:

- добавить `assertMapping(ErrorCode.ENTITY_IN_USE, 409);`
- заменить `assertThat(ErrorCode.values()).hasSize(15)` на `hasSize(16)`.

Это **расширение контракта** (OI-P1-1), а не ослабление: количество кодов растёт на один,
все прежние маппинги сохраняются. Другие P0-unit-тесты не меняются.

---

## 17. P1 Open Issues

| ID | Вопрос | Временное правило (в документе) |
|---|---|---|
| OI-P1-1 | Контракт не задаёт `code` для `409` при удалении справочников (REQ FR-CAT-5/9, OQ-9). | Введён `ErrorCode.ENTITY_IN_USE(409)`. Требует подтверждения. |
| OI-P1-2 | Гонка между предпроверкой и `DELETE` (FK `RESTRICT`) даёт `DataIntegrityViolationException` → `500`. | Принято: предпроверки в сервисе; `500` при гонке. Альтернатива — расширить `DbConstraintTranslator` (меняет P0). |
| OI-P1-3 | `GET /analytics/inventory`: `from/to` не влияют на счётчики (нет истории состояний). | Считается текущее состояние; `from/to` валидируются и возвращаются. |
| OI-P1-4 | `GET /inventory/attention`: критерии/порог не определены. | `damaged` ИЛИ `needs_repair`/`in_repair` ИЛИ `bookingpercent >= 70`; `reason` — фиксированный список. |
| OI-P1-5 | `GET /inventory/{id}/repair-recommendation`: эвристика не определена. | Правила §14.5 (0.6 от цены нового, остаток ресурса, состояние). |
| OI-P1-6 | `POST /notifications`: `isRead/readAt` в ответе для созданного уведомления. | `isRead=false`, `readAt=null` («никем не прочитано»); дубликаты `employeeIds` → `400`. |
| OI-P1-7 | `transfer-advice`: экономика (`estimatedTransferCost`, `expectedRevenue`, `profitable`) не определена. | `null`/`null`, `profitable = amount > 0`, жадное распределение deficit/surplus. |
| OI-P1-8 | `poi-ooxml:5.4.1` может не резолвиться в среде. | Блокер: engineer сообщает координатору; версия молча не меняется. |
| OI-P1-9 | `Content-Disposition` не входит в `Access-Control-Expose-Headers` P0-CORS. | Клиент может не увидеть имя файла; менять P0-CORS не требуется. Подтвердить при необходимости. |
| OI-P1-10 | `GET /inventory/{id}/history`: доступ для предмета без `InStock` (в перевозке) и строковые значения `type`/`description`/`amount`. | `403` для не-MANAGER (fail-closed); `type ∈ {PURCHASE,RENT,REPAIR,WRITE_OFF}`; `description/amount` — по таблице §14.5. |
| OI-P1-11 | `PATCH /inventory-types/{id}` с `durabilityDays=null` — очистка или «не менять»? | Полная замена: `null` очищает `Durability` (схема `InventoryTypeRequest` не имеет presence-флагов). |
| OI-P1-12 | `GET /employees` `sort`-поля не перечислены в контракте. | Белый список `id,name,email,position`, default `id,asc`. |
| OI-P1-13 | `POST /spots`/`PATCH`: тримминг адреса/названия. | Тримминг; пустое после trim → `400`. |
| OI-P1-14 | `GET /analytics/forecast`: пороги `demandLevel` не определены. | Относительно максимума набора: `PEAK ≥0.8·max`, `HIGH ≥0.6·max`, `MEDIUM ≥0.3·max`, иначе `LOW`. |

---

## 18. P1 Change log (audit cycle 1)

| ID | Что изменено в PLAYBOOK |
|---|---|
| P1-01 | §16.4 переписан: P0 business/contract-тесты не меняются; P0 scope-тесты для P1-путей мигрируют в P1; P2-ассерты сохраняются. Добавлен §16.5 с точными файлами/методами (`m3/CatalogIT.absentCatalogOperationsAreNotImplemented`, `m4/InventoryScopeIT` — удалить, `m7/NotificationScopeIT` — удалить/перенести, новый `scope/P2ScopeIT`) и перечнем P2-маршрутов. Владелец — `test-designer`. |
| P1-02 | Добавлен §16.6: `ErrorMappingTest.errorCodeTableMatchesContract` → `hasSize(16)` + `assertMapping(ErrorCode.ENTITY_IN_USE, 409)`; это расширение контракта (OI-P1-1), не ослабление. Владелец — `test-designer`. |
| P1-03 | §14.5: history — 1 запрос заголовка (`InventoryRepository.findPlacementHeader`, JPQL `PlacementHeaderRow`) + 4 источника = 6 (бюджет ≤6); attention — ≤5; §M10 и §16.3 обновлены. `InventoryBatchLoader` в history не используется. |
| P1-04 | §14.2: `@Validated` на `EmployeeController`/`AnalyticsController`; `@Valid` на `ResetPasswordRequest`, `SpotRequest`, `InventoryTypeRequest`, `PricingRequest`, `NotificationCreateRequest`. Отражено в target-файлах M9/M12. |
| P1-05 | §14.5/§14.6: убраны несуществующие all-args конструкторы; `Pricing`/`InStock` создаются через no-arg + `setId`/`setPrice` (подтверждено кодом P0). |
| P1-06 | §16.2: точные рецепты фикстур для M10/M12/M13 (bp≥70, purchase+repair с `price>0`, completed repair, surplus 12×purchase) через API внутри теста; глобальный `reset.sql` расширяется только forecast-строками (без изменения P0-ожиданий). Owner — `test-designer`. |
| P1-07 | §14.10: явные `@Table(name="demandforecast")` и `@Column` для `DemandForecast`/`DemandForecastId` (`inventorytype`, `spotid`, `size`, `forecastdate`, `amount`). |
| P1-08 | §14.2 D-P1-06 и §M9 Risks: ссылка на подход `InventoryController.rawSortParameters` вместо «D-01». |
| P1-09 | §14.11: precheck `gradlew dependencies` + `Select-String poi-ooxml` до начала M12; план B (XLSX через `ZipOutputStream` + минимальный OOXML, тест читает ZIP/XML) только по согласованию; иначе блокер. |
| P1-10 | §14.8: `GET /analytics/inventory` — `from/to` только валидируются и эхо-возвращаются; счётчики всегда текущие (P1-10, OI-P1-3). |
| P1-11 | §M11 target files: `NotificationService` + `EntityManager.refresh(notification)` после `saveAndFlush` (`createdAt` — `insertable=false`). |
| P1-12 | §14.5: `condition IS NULL → GOOD`; в attention `DAMAGED` не срабатывает на `null`; в recommendation правило 4 учитывает `null` как `GOOD`. |

---

## 19. P2 — контракты (append к P0/P1)

Раздел только дополняет §3–§18. P0/P1-контракты, DTO, модули и тесты не переписываются.
P2 закрывает контракт полностью: **68 + 14 = 82 endpoint**.

### 19.1. Состав P2 (14 операций)

| Область | FR | Endpoint |
|---|---|---|
| Clients | FR-CLI-1 | `GET /clients` |
| | FR-CLI-2 | `GET /clients/{id}` |
| | FR-CLI-3 | `GET /clients/{id}/history` |
| Opponents | FR-CAT-14 | `GET /opponents` |
| | FR-CAT-15 | `POST /opponents` |
| | FR-CAT-16 | `PATCH /opponents/{id}` |
| | FR-CAT-17 | `DELETE /opponents/{id}` |
| | FR-CAT-18 | `GET /opponents/{id}/prices` |
| | FR-CAT-19 | `PUT /opponents/{id}/prices` |
| Repair centers | FR-CAT-11 | `POST /repair-centers` |
| | FR-CAT-12 | `PATCH /repair-centers/{id}` |
| | FR-CAT-13 | `DELETE /repair-centers/{id}` |
| Analytics | FR-ANL-8 | `POST /analytics/forecast/refresh` |
| | FR-ANL-9 | `GET /analytics/pricing-recommendation` |

`GET /repair-centers` — уже P1 (M9), в P2 не меняется.

### 19.2. Правила и решения P2

| ID | Решение |
|---|---|
| D-P2-01 | Классы сущностей — в единственном числе (`Opponent`, `OpponentPrice`), таблицы — как в DDL (`opponents`, `opponentprices`). |
| D-P2-02 | `scope/P2ScopeIT` удаляется, вместо него — `scope/UnknownRoutesIT` (реально неизвестные пути). Обязательно в том же change-set, что M14 (иначе `clean build` красный). Владелец — `test-designer`. |
| D-P2-03 | `ClientHistory` — формулы §19.3 (OQ-4; `OI-P2-1`). |
| D-P2-04 | `POST /analytics/forecast/refresh` — детерминированный пересчёт §19.6 (`OI-P2-2`), не заглушка. |
| D-P2-05 | `GET /analytics/pricing-recommendation` — правило §19.6 (`OI-P2-3`). |
| D-P2-06 | `OpponentPrice.amount` в БД — `INT`; API принимает число, требует целое `>= 0` (иначе `400`), в ответе — `BigDecimal` scale 2 (`OI-P2-4`). |
| D-P2-07 | `DELETE /opponents/{id}` — `204`; FK на цены — `CASCADE`, поэтому `409` в P2 не продуцируется (сохраняется в контракте как «на будущее», `OI-P2-5`). |
| D-P2-08 | `DELETE /repair-centers/{id}` — `409 ENTITY_IN_USE`, если есть `RepairRequest.RepairCenterID` (хотя FK `SET NULL`), по контракту; предпроверка в сервисе (`OI-P2-6`). |
| D-P2-09 | `PUT /opponents/{id}/prices` — полная замена списка в одной транзакции; дубликаты `(inventoryTypeId,size)` → `400`. |
| D-P2-10 | `PATCH /opponents/{id}` — полная замена полей запроса (оба поля nullable; отсутствующее/`null` очищает). |
| D-P2-11 | Новых зависимостей нет (POI уже в P1). `build.gradle` не меняется. |
| D-P2-12 | `GET /clients` — без `sort` (в контракте его нет), фиксированный `id asc`. |
| D-P2-13 | `@Validated` на новых контроллерах с `@RequestParam` (`ClientController`); `@Valid` на всех новых `@RequestBody`. |

### 19.3. Clients (FR-CLI-1…3)

| Метод, путь | Роль | Query | Ответ | Коды |
|---|---|---|---|---|
| `GET /clients` | MANAGER | `page`(0,`@Min(0)`), `size`(20,`@Min(1)@Max(100)`), `search?` | `200 PageResponse<ClientResponse>` | 400, 401, 403 |
| `GET /clients/{id}` | MANAGER | — | `200 ClientResponse` | 401, 403, 404 |
| `GET /clients/{id}/history` | MANAGER | — | `200 ClientHistoryResponse` | 401, 403, 404 |

```java
public record ClientResponse(Long id, String name, String email) {}

public record ClientHistoryResponse(Long clientId,
                                    int rentsCount, int completedRents, int overdueRents,
                                    int damagesCount, BigDecimal totalSpent,
                                    LocalDateTime lastRentAt, int reliabilityScore) {}
```

- `GET /clients`: `search` — `ILIKE` по `Name`/`Email` (пустой/blank = без фильтра),
  `lower(...) like lower(concat('%',:q,'%'))`; сортировка `id asc` (D-P2-12); пагинация.
  Пароль/refresh-хэш в ответ не попадают. Запросы: content + count = 2.
- `GET /clients/{id}`: `404 NOT_FOUND`.
- `GET /clients/{id}/history`: `404`, если клиента нет.

**Формулы `ClientHistory` (D-P2-03, OI-P2-1)** — один native-запрос (`ClientHistoryRow`),
`reliabilityScore` считается в Java:

```sql
SELECT
  (SELECT COUNT(*) FROM rent r WHERE r.clientid = :clientId)                       AS "rentsCount",
  (SELECT COUNT(*) FROM rent r WHERE r.clientid = :clientId
       AND r.state = 'completed')                                                  AS "completedRents",
  (SELECT COUNT(*) FROM rent r WHERE r.clientid = :clientId AND r.state = 'active'
       AND r.startat + r.duration < CURRENT_TIMESTAMP)                             AS "overdueRents",
  (SELECT COUNT(DISTINCT rr.id) FROM repairrequest rr
       JOIN rent r ON r.inventoryid = rr.inventoryid
       WHERE r.clientid = :clientId)                                               AS "damagesCount",
  (SELECT COALESCE(SUM(b.bookingprice), 0)::numeric FROM booking b
       WHERE b.clientid = :clientId AND b.bookingstart <= CURRENT_TIMESTAMP)        AS "totalSpent",
  (SELECT MAX(r.startat) FROM rent r WHERE r.clientid = :clientId)                  AS "lastRentAt"
```

| Поле | Правило |
|---|---|
| `rentsCount` | все аренды клиента |
| `completedRents` | `state='completed'` |
| `overdueRents` | `state='active' AND startat + duration < CURRENT_TIMESTAMP` |
| `damagesCount` | `COUNT(DISTINCT repairrequest.id)` по предметам, которые клиент когда-либо арендовал (join по `inventoryid`); приближение — `OI-P2-1` |
| `totalSpent` | `SUM(booking.bookingprice)` по броням клиента с `bookingstart <= CURRENT_TIMESTAMP`; `0.00`, если нет. Приближение: выдача аренды удаляет подходящую бронь, поэтому сумма может занижаться (`OI-P2-1`) |
| `lastRentAt` | `MAX(rent.startat)`, nullable |
| `reliabilityScore` | `clamp(0, 100, 100 - 15*overdueRents - 10*damagesCount)`; новый клиент = `100` (`OI-P2-1`) |

Сигнатуры (`client/service/ClientService.java`):

```java
@Transactional(readOnly = true)
public PageResponse<ClientResponse> list(String search, Pageable pageable);
@Transactional(readOnly = true) public ClientResponse get(long id);
@Transactional(readOnly = true) public ClientHistoryResponse history(long clientId);
```

### 19.4. Opponents + prices (FR-CAT-14…19)

| Метод, путь | Роль | Body | Ответ | Коды |
|---|---|---|---|---|
| `GET /opponents` | MANAGER | — | `200 OpponentResponse[]` | 401, 403 |
| `POST /opponents` | MANAGER | `OpponentRequest` | `201 OpponentResponse` | 400, 401, 403 |
| `PATCH /opponents/{id}` | MANAGER | `OpponentRequest` | `200 OpponentResponse` | 400, 401, 403, 404 |
| `DELETE /opponents/{id}` | MANAGER | — | `204` | 401, 403, 404, 409* |
| `GET /opponents/{id}/prices` | MANAGER | — | `200 OpponentPriceResponse[]` | 401, 403, 404 |
| `PUT /opponents/{id}/prices` | MANAGER | `OpponentPriceRequest[]` | `200 OpponentPriceResponse[]` | 400, 401, 403, 404 |

`*` `409` в P2 не продуцируется (D-P2-07).

```java
public record OpponentResponse(Long id, String orgName, String address) {}

public record OpponentRequest(@Size(max = 150) String orgName,
                              @Size(max = 255) String address) {}

public record OpponentPriceResponse(Long id, Long inventoryTypeId, Float size, BigDecimal amount) {}

public record OpponentPriceRequest(
        @NotNull Long inventoryTypeId,
        @NotNull @DecimalMin(value = "0.0", inclusive = false) Float size,
        @NotNull @DecimalMin("0.0") BigDecimal amount) {}
```

Правила:

- `POST`: хотя бы одно из `orgName`/`address` не blank после trim, иначе `400`
  (`field=body`, `OI-P2-7`); тримминг; `201`.
- `PATCH`: `404`; полная замена (D-P2-10): `orgName`/`address` устанавливаются как пришли
  (`null` очищает); проверка «хотя бы одно не blank» — как в POST.
- `DELETE`: `404`, иначе `204`; цены удаляются каскадом БД; `409` не используется.
- `GET /opponents/{id}/prices`: `404`, если оппонент не найден; сортировка `id asc`.
- `PUT .../prices` (P2-04): `404`, если оппонент не найден; контроллер принимает
  `@Valid @RequestBody List<@Valid OpponentPriceRequest>` (element-level validation), сервис
  дополнительно проверяет `null`-элементы → `400` (`field=items[i]`); далее: `inventoryTypeId`
  существует (`400`, `field=items[i].inventoryTypeId`), `size > 0` (`field=items[i].size`),
  `amount` целое `>= 0` и `<= 2_147_483_647` (`field=items[i].amount`, D-P2-06); дубликаты
  `(inventoryTypeId,size)` → `400` (`field=items`); полная замена: `deleteByOpponentId` →
  вставка → `flush` → ответ `id asc`. Пустой массив допустим → очищает все цены и возвращает `[]`.
- Транзакции: `GET` — `readOnly`; `POST/PATCH/DELETE/PUT` — `@Transactional`.

Сигнатуры (`catalog/service/OpponentService.java`):

```java
@Transactional(readOnly = true) public List<OpponentResponse> list();
@Transactional public OpponentResponse create(OpponentRequest request);
@Transactional public OpponentResponse update(long id, OpponentRequest request);
@Transactional public void delete(long id);
@Transactional(readOnly = true) public List<OpponentPriceResponse> listPrices(long opponentId);
@Transactional public List<OpponentPriceResponse> replacePrices(long opponentId,
                                                               List<OpponentPriceRequest> prices);
```

### 19.5. Repair-centers CRUD (FR-CAT-11…13)

| Метод, путь | Роль | Body | Ответ | Коды |
|---|---|---|---|---|
| `POST /repair-centers` | MANAGER | `RepairCenterRequest` | `201 RepairCenterResponse` | 400, 401, 403 |
| `PATCH /repair-centers/{id}` | MANAGER | `RepairCenterRequest` | `200 RepairCenterResponse` | 400, 401, 403, 404 |
| `DELETE /repair-centers/{id}` | MANAGER | — | `204` | 401, 403, 404, 409 |

```java
public record RepairCenterRequest(@NotBlank @Size(max = 255) String address) {}
```

- `POST`: `address` not blank ≤255, тримминг; `201`.
- `PATCH`: `404`; полная замена `address`; `200`.
- `DELETE`: `404`; `409 ENTITY_IN_USE`, если `RepairRequestRepository
  .existsByRepairCenterId(id)` (D-P2-08); иначе `204`.
- `GET /repair-centers` (P1) не меняется.
- `@Valid` на `@RequestBody`; `CatalogController` в P1 **не** аннотирован `@Validated` — для P2
  это не требуется (нет `@Min/@Max` на параметрах).

Сигнатуры (`catalog/service/CatalogService.java`, дополнение):

```java
@Transactional public RepairCenterResponse createRepairCenter(RepairCenterRequest request);
@Transactional public RepairCenterResponse updateRepairCenter(long id, RepairCenterRequest request);
@Transactional public void deleteRepairCenter(long id);
```

### 19.6. Analytics P2 (FR-ANL-8/9)

| Метод, путь | Роль | Query | Ответ | Коды |
|---|---|---|---|---|
| `POST /analytics/forecast/refresh` | MANAGER | — | `204` | 401, 403 |
| `GET /analytics/pricing-recommendation` | MANAGER | `spotId`(обяз.), `typeId`(обяз.), `size?` | `200 PricingRecommendationResponse` | 400, 401, 403, 404 |

```java
public record PricingRecommendationResponse(Long spotId, Long typeId, Float size,
                                            BigDecimal currentPrice,
                                            BigDecimal recommendedPrice,
                                            BigDecimal minPrice, BigDecimal maxPrice,
                                            String reason) {}
```

#### 19.6.1. `POST /analytics/forecast/refresh` (D-P2-04, OI-P2-2)

Детерминированный пересчёт `DemandForecast` в одной транзакции:

1. `now = DbClock.now()` — **один** снимок времени на вызов (P2-14); `today = now.toLocalDate()`.
2. `DELETE FROM demandforecast WHERE forecastdate >= today` (включая сегодня).
3. Историческое окно — `[from, to)`, где `from = now.minusDays(28)`, `to = now` (те же значения
   передаются в `demandHistory`; `CURRENT_TIMESTAMP` внутри SQL не используется, чтобы не
   расходиться на границе суток). Агрегат по `(type, size, spot, ISODOW)`:

```sql
SELECT i.type AS "typeId", i.size AS "size", r.spotid AS "spotId",
       EXTRACT(ISODOW FROM r.startat)::int AS "isoDow", COUNT(*) AS "rents"
FROM rent r JOIN inventory i ON i.id = r.inventoryid
WHERE r.startat >= :from
  AND r.startat <  :to
GROUP BY i.type, i.size, r.spotid, EXTRACT(ISODOW FROM r.startat)
```

   Проекция `DemandHistoryRow` — **interface-projection** (quoted aliases, P2-03):
   `Long getTypeId(); Float getSize(); Long getSpotId(); Integer getIsoDow(); Long getRents();`

   Владелец запроса (P2-01): **`AnalyticsRepository.demandHistory(
   @Param("from") LocalDateTime from, @Param("to") LocalDateTime to)`** →
   `List<DemandHistoryRow>`. `ForecastRefreshService` вызывает именно его (окно:
   `from = now - 28d`, `to = now`). Отдельный `DemandHistoryRepository` **не создаётся**.

4. Для каждого `d ∈ {today+1, today+2, today+3}` и каждой строки истории с
   `isoDow == d.getDayOfWeek().getValue()`:
   `amount = (int) Math.round(rents / 4.0)` (HALF_UP).
   **Явно:** `rents` — суммарное число аренд `(type,size,spot)` за 28 дней с этим `ISODOW`;
   деление на 4 — намеренное приближение «среднее за 4 недели», а не точный прогноз
   (D-P2-04, `OI-P2-2`). Строки с `amount == 0` **не вставляются**.
5. Вставка: для каждой строки создать `new DemandForecast()` (no-arg) + `setId(new
   DemandForecastId(typeId, spotId, size, d))` + `setAmount(amount)`; `saveAll`.
6. `204`.

Свойства: идемпотентно (повторный вызов даёт тот же набор строк), использует только БД-время,
не читает JVM-часы. Тесты создают историю аренд с `startat = d - 28 days` (см. §21.1).

#### 19.6.2. `GET /analytics/pricing-recommendation` (D-P2-05, OI-P2-3)

Вход: `spotId`, `typeId` обязательны; `size` — `@RequestParam(required = false) @Positive Float`
в `AnalyticsController` (P2-13); при `size <= 0` → `400 VALIDATION_ERROR`, `field = "size"`
(дублирующая проверка в сервисе).

1. `404`, если точка не существует (`RentalSpotRepository.existsById`); `detail =
   "Точка проката не найдена"`. Тип отдельно не проверяется: `Pricing`/`OpponentPrices` имеют
   FK на `InventoryType`, поэтому для несуществующего типа `base` будет `null` → `404`
   (проверено тестом).

2. `currentPrice/minPrice/maxPrice` — статистика `Pricing` по предметам типа на точке
   (и размеру, если задан):

```sql
SELECT AVG(p.price)::numeric AS "avgPrice",
       MIN(p.price)::numeric AS "minPrice",
       MAX(p.price)::numeric AS "maxPrice"
FROM pricing p JOIN inventory i ON i.id = p.inventoryid
WHERE p.spotid = :spotId AND i.type = :typeId
  AND (:size IS NULL OR i.size = :size)
```

3. `competitorAvg` — `AVG(opponentprices.amount)` по `inventorytype = :typeId`
   (и `size`, если задан); `null`, если нет.
4. `base = currentPrice ?? competitorAvg`; если `base == null` → `404 NOT_FOUND` с
   `detail = "Нет данных для рекомендации цены"` (нет ни `Pricing`, ни `OpponentPrices`).
   **Важно (P2-09/P2-15):** `404` для существующих `spot 3`/`type 3` — это именно `base == null`,
   а не «точка не найдена» (точки 1–3 и типы 1–3 есть в `reset.sql`); тесты различают два `404`
   по `detail`.
5. `demand` = `SUM(demandforecast.amount)` за `[CURRENT_DATE, CURRENT_DATE + 3]` для
   `(type,size?,spot)` — `AnalyticsRepository.sumForecastCurrent(spotId)` (БД-время, без
   `DbClock`; P2-10).
6. `total`/`rented` — из `AnalyticsRepository.inventoryReport(spotId, typeId)` (у метода **нет**
   параметра `size`, P2-02): сервис фильтрует строки **по значению**, а не по ссылке (P2-11):
   `Objects.equals(row.getSize(), size)` для `Float`-объектов (или
   `Float.compare(row.getSize(), size) == 0` после unbox; `row.getSize() == size` запрещён);
   затем суммирует `getTotal()`/`getRented()` по оставшимся строкам;
   `utilization = total == 0 ? 0 : rented / total`.
7. `multiplier`:
   - `demand >= 2*total && total > 0` → `1.15`;
   - иначе `demand > 0 && utilization >= 0.7` → `1.10`;
   - иначе `demand == 0` → `0.95`;
   - иначе `1.00`.
8. `recommendedPrice = round2(base * multiplier)`; `currentPrice/minPrice/maxPrice` — scale 2
   (`null` сохраняется).
9. `reason` — русская строка: спрос за 3 дня, загрузка (%), применённый коэффициент.

Пример (seed): `spotId=1,typeId=1,size=160` → `currentPrice=1500.00`, demand=13, total=1 →
`recommendedPrice=1725.00`.

Сигнатуры:

```java
// analytics/service/ForecastRefreshService.java
@Transactional public void refresh();

// analytics/service/PricingRecommendationService.java
@Transactional(readOnly = true)
public PricingRecommendationResponse recommend(long spotId, long typeId, Float size);
```

### 19.7. Storage P2

**`Opponent`** → `catalog/domain/Opponent.java`, `@Table(name="opponents")`:

| Поле | Колонка | Java | Прим. |
|---|---|---|---|
| `id` | `id` | `Long` | PK, IDENTITY |
| `orgName` | `orgname` | `String` | 150, nullable |
| `address` | `address` | `String` | 255, nullable |

**`OpponentPrice`** → `catalog/domain/OpponentPrice.java`, `@Table(name="opponentprices")`:

| Поле | Колонка | Java | Прим. |
|---|---|---|---|
| `id` | `id` | `Long` | PK, IDENTITY |
| `inventoryTypeId` | `inventorytype` | `Long` | FK CASCADE, nullable в DDL |
| `opponentId` | `opspotid` | `Long` | FK CASCADE, nullable в DDL |
| `size` | `size` | `Float` | CHECK > 0 |
| `amount` | `amount` | `Integer` | CHECK >= 0 |

Репозитории:

```java
// P2-сущности создаются через no-arg конструктор + setters (конвенция P0/P1).
public interface OpponentRepository extends JpaRepository<Opponent, Long> {
    List<Opponent> findAllByOrderByIdAsc();
}

public interface OpponentPriceRepository extends JpaRepository<OpponentPrice, Long> {
    List<OpponentPrice> findAllByOpponentIdOrderByIdAsc(long opponentId);
    void deleteByOpponentId(long opponentId);

    @Query(value = """
        SELECT AVG(op.amount)::numeric FROM opponentprices op
        WHERE op.inventorytype = :typeId AND (:size IS NULL OR op.size = :size)
        """, nativeQuery = true)
    BigDecimal averageAmount(@Param("typeId") long typeId, @Param("size") Float size);
}

// client/repository/ClientHistoryRepository.java [+]
public interface ClientHistoryRepository extends Repository<Client, Long> {
    /** SQL — §19.3 (шесть скалярных подзапросов, алиасы в кавычках). */
    @Query(value = "…см. §19.3…", nativeQuery = true)
    ClientHistoryRow history(@Param("clientId") long clientId);
}

// Все проекции — interface-projection с quoted aliases (P2-03/P2-18, как NotificationRow/InventoryReportRow):
// P2-18: PriceStatsRow — "avgPrice"/"minPrice"/"maxPrice";
//        DemandHistoryRow — "typeId"/"size"/"spotId"/"isoDow"/"rents".
// Без кавычек PostgreSQL вернёт lower-case alias и проекция не свяжется. Record-проекции запрещены.
public interface ClientHistoryRow {
    long getRentsCount(); long getCompletedRents(); long getOverdueRents();
    long getDamagesCount(); BigDecimal getTotalSpent(); LocalDateTime getLastRentAt();
}

public interface DemandHistoryRow {
    Long getTypeId(); Float getSize(); Long getSpotId(); Integer getIsoDow(); Long getRents();
}

public interface PriceStatsRow {
    BigDecimal getAvgPrice(); BigDecimal getMinPrice(); BigDecimal getMaxPrice();
}

// AnalyticsRepository [M] (M16, P2-01/P2-10)
@Query(value = """
    SELECT i.type AS "typeId", i.size AS "size", r.spotid AS "spotId",
           EXTRACT(ISODOW FROM r.startat)::int AS "isoDow", COUNT(*) AS "rents"
    FROM rent r JOIN inventory i ON i.id = r.inventoryid
    WHERE r.startat >= :from AND r.startat < :to
    GROUP BY i.type, i.size, r.spotid, EXTRACT(ISODOW FROM r.startat)
    """, nativeQuery = true)
List<DemandHistoryRow> demandHistory(@Param("from") LocalDateTime from,
                                     @Param("to") LocalDateTime to);

@Query(value = """
    SELECT d.inventorytype AS "typeId", d.size AS "size", d.spotid AS "spotId",
           COALESCE(SUM(d.amount), 0) AS "amount"
    FROM demandforecast d
    WHERE d.forecastdate >= CURRENT_DATE AND d.forecastdate <= CURRENT_DATE + 3
      AND (:spotId IS NULL OR d.spotid = :spotId)
    GROUP BY d.inventorytype, d.size, d.spotid
    ORDER BY d.inventorytype, d.size, d.spotid
    """, nativeQuery = true)
List<ForecastAggregateRow> sumForecastCurrent(@Param("spotId") Long spotId);

// ClientRepository [M]
@Query("""
    select c from Client c
    where (:q is null or lower(c.name) like lower(concat('%', :q, '%'))
           or lower(c.email) like lower(concat('%', :q, '%')))
    """)
Page<Client> search(@Param("q") String q, Pageable pageable);

// RepairRequestRepository [M]
boolean existsByRepairCenterId(long repairCenterId);

// PricingRepository [M]
@Query(value = """
    SELECT AVG(p.price)::numeric AS "avgPrice",
           MIN(p.price)::numeric AS "minPrice",
           MAX(p.price)::numeric AS "maxPrice"
    FROM pricing p JOIN inventory i ON i.id = p.inventoryid
    WHERE p.spotid = :spotId AND i.type = :typeId
      AND (:size IS NULL OR i.size = :size)
    """, nativeQuery = true)
PriceStatsRow priceStats(@Param("spotId") long spotId, @Param("typeId") long typeId,
                         @Param("size") Float size);

// DemandForecastRepository [M]
@Modifying(clearAutomatically = true, flushAutomatically = true)
@Query("delete from DemandForecast f where f.id.forecastDate >= :fromDate")
int deleteFromDate(@Param("fromDate") LocalDate fromDate);
```

Новые **interface-проекции** (getters, quoted aliases — как `NotificationRow`/`InventoryReportRow`):
`client/repository/ClientHistoryRow`, `analytics/repository/DemandHistoryRow`,
`inventory/repository/PriceStatsRow`.

---

## 20. P2-модули (M14…M16)

### M14 — Clients + Opponents + OpponentPrices

**Target files:**

- `client/web/ClientController.java` [+], `client/service/ClientService.java` [+],
  `client/mapper/ClientMapper.java` [+], `client/repository/ClientHistoryRepository.java` [+],
  `client/repository/ClientHistoryRow.java` [+],
  `client/web/dto/ClientResponse.java` [+], `client/web/dto/ClientHistoryResponse.java` [+]
- `catalog/domain/Opponent.java` [+], `catalog/domain/OpponentPrice.java` [+],
  `catalog/repository/OpponentRepository.java` [+], `catalog/repository/OpponentPriceRepository.java` [+],
  `catalog/web/OpponentController.java` [+], `catalog/service/OpponentService.java` [+],
  `catalog/mapper/OpponentMapper.java` [+],
  `catalog/web/dto/OpponentResponse.java` [+], `catalog/web/dto/OpponentRequest.java` [+],
  `catalog/web/dto/OpponentPriceResponse.java` [+], `catalog/web/dto/OpponentPriceRequest.java` [+]
- `employee/repository/ClientRepository.java` [M] (`search`)
- тесты: `src/test/java/ru/itmo/is/m14/**`; миграция `scope/*` (§21.2)

**Dependencies:** P0 (Client, Rent, Pricing) + P1 (ErrorCode, `SortParameters`).

**Responsibilities:** FR-CLI-1…3, FR-CAT-14…19 — по §19.3/§19.4.

**Verification criteria:**

1. `.\gradlew.bat test --tests "ru.itmo.is.m14.*" --tests "ru.itmo.is.scope.*"`.
2. `GET /clients`: пагинация, `search` (регистронезависимый), `id asc`; EMPLOYEE/CLIENT → `403`.
3. `GET /clients/{id}`: `200/404`; `GET .../history` — точные значения на seed (P2-06):
   - `client 3`: `rentsCount=1`, `completedRents=0`, `overdueRents=1`, `damagesCount=0`,
     `totalSpent=0.00`, `reliabilityScore=85`;
   - `client 1`: `overdueRents=0`, `damagesCount=0`, `totalSpent=0.00`, `reliabilityScore=100`;
   - `client 2`: `lastRentAt=null`, `totalSpent=0.00`, `reliabilityScore=100`.
4. Opponents CRUD: `201/200/204/404`, валидации `400`; `409` не возвращается.
5. Prices: `GET` сортировка, `PUT` полная замена, дубликаты → `400`, пустой список → `[]`.
6. `P2ScopeIT` удалён, `UnknownRoutesIT` зелёный; P1/P0 регресс зелёный.
7. Число SQL: clients list = 2; history = 1.

**Risks:** `ClientHistory` приближения (`OI-P2-1`); `OpponentPrice.amount` INT
(`OI-P2-4`); `opponents`/`opponentprices` пусты в `reset.sql` без фикстур (§21.1).

---

### M15 — Repair-centers CRUD

**Target files:**

- `catalog/web/CatalogController.java` [M] (3 эндпоинта),
  `catalog/service/CatalogService.java` [M],
  `catalog/mapper/CatalogMapper.java` [M],
  `catalog/web/dto/RepairCenterRequest.java` [+]
- `repair/repository/RepairRequestRepository.java` [M] (`existsByRepairCenterId`)
- тесты: `src/test/java/ru/itmo/is/m15/**`

**Dependencies:** M9 (P1: `CatalogService`, `ENTITY_IN_USE`).

**Responsibilities:** FR-CAT-11…13 — по §19.5.

**Verification criteria:**

1. `.\gradlew.bat test --tests "ru.itmo.is.m15.*"`.
2. `POST` `201`; `PATCH` `200/404`; `DELETE` `204/404`; `409 ENTITY_IN_USE` при заявке на ремонте
   (seed: `repairrequest 1 → repaircenter 1`).
3. Валидации `400` (пустой/длинный адрес); MANAGER-only (`403` для EMPLOYEE/CLIENT).
4. `GET /repair-centers` (P1) не сломан.
5. Регресс P0/P1/M14 зелёный.

**Risks:** FK `SET NULL` vs контрактный `409` (D-P2-08); `CatalogService` constructor получает
`RepairRequestRepository`.

---

### M16 — Analytics P2: forecast refresh + pricing recommendation

**Target files:**

- `analytics/web/AnalyticsController.java` [M] (2 эндпоинта),
  `analytics/service/ForecastRefreshService.java` [+],
  `analytics/service/PricingRecommendationService.java` [+],
  `analytics/web/dto/PricingRecommendationResponse.java` [+],
  `analytics/repository/AnalyticsRepository.java` [M] (`demandHistory`, `sumForecastCurrent`),
  `analytics/repository/DemandHistoryRow.java` [+] (interface-projection),
  `analytics/repository/DemandForecastRepository.java` [M],
  `inventory/repository/PricingRepository.java` [M], `inventory/repository/PriceStatsRow.java` [+] (interface-projection),
  `catalog/repository/OpponentPriceRepository.java` [M] (`averageAmount`)
- тесты: `src/test/java/ru/itmo/is/m16/**`

**Dependencies:** M13 (`DemandForecast`, `AnalyticsRepository`), M14 (`OpponentPrice`),
P0 (`Pricing`).

**Responsibilities:** FR-ANL-8/9 — по §19.6.

**Verification criteria:**

1. `.\gradlew.bat test --tests "ru.itmo.is.m16.*"`.
2. Refresh: `204`; строки `today+1..+3` пересчитаны; `amount = round(rents/4)`; идемпотентность;
   `forecastdate >= today` предварительно удалены.
3. Refresh: только MANAGER (`403` иначе).
4. Pricing recommendation: seed `spot 1, type 1, size 160` → `recommendedPrice=1725.00`,
   `currentPrice=1500.00`, `min/max=1500.00`; `404` при отсутствии данных; `400` при
   `size<=0`/отсутствии `spotId`/`typeId`.
5. Число SQL — **полный HTTP** (JwtFilter включён; логин не входит; P2-12): refresh =
   JwtFilter (1) + `DbClock` (1) + delete (1) + `demandHistory` (1) + N вставок;
   recommendation ≤6 = JwtFilter (1) + 5 сервисных (spot exists, priceStats, competitorAvg,
   inventoryReport, `sumForecastCurrent`). Service-only бюджет — **5**.
6. Регресс P0/P1/M14/M15 зелёный; `clean build` зелёный.

**Risks:** алгоритм пересчёта/рекомендации — допущения (`OI-P2-2`, `OI-P2-3`); `size` в PK
`Float` — точное сравнение; пустая история → forecast пуст после refresh (ожидаемо).

---

## 21. P2 test plan

### 21.1. Инфраструктура и фикстуры

- Переиспользуются `AbstractIntegrationTest`, `ApiTestClient`, `TestRestTemplate`, `TestTokens`,
  `ProblemAssertions`; пакеты `ru.itmo.is.m14.*`, `m15.*`, `m16.*`.
- `@Min/@Max`, enum UPPERCASE, деньги scale 2 — как в P0/P1.
- `reset.sql` (owner — `test-designer`) расширяется **аддитивно** (не ломая P0/P1-инварианты):

```sql
INSERT INTO opponents (id, orgname, address) VALUES
 (1, 'SnowRent Competitor', 'ул. Горная, 17');

INSERT INTO opponentprices (id, inventorytype, opspotid, size, amount) VALUES
 (1, 1, 1, 160, 2000),
 (2, 2, 1, 170, 3000);

SELECT setval(pg_get_serial_sequence('opponents','id'),      (SELECT MAX(id) FROM opponents));
SELECT setval(pg_get_serial_sequence('opponentprices','id'), (SELECT MAX(id) FROM opponentprices));
```

  P0/P1-инварианты (`inventory 1 = rented`, `inventory 5 = available`, три точки, 15 forecast-строк)
  сохраняются.
- Для `ForecastRefreshIT` (P2-07) история аренд создаётся прямым SQL **до** `POST /refresh`:

```sql
-- 4 аренды предмета inventory 2 (type 1, size 160, spot 1) с датой d = today + 1,
-- сдвинутой на 28 дней назад (тот же ISODOW) → amount = round(4/4) = 1.
INSERT INTO rent (clientid, inventoryid, employeeid, spotid, duration, state, startat)
SELECT 1, 2, 1, 1, INTERVAL '1 hour', 'active', (CURRENT_DATE + 1) - INTERVAL '28 days'
FROM generate_series(1, 4);
```

  После `POST /analytics/forecast/refresh` ожидается ровно одна строка
  `(inventorytype=1, spotid=1, size=160, forecastdate=today+1, amount=1)`; строки `today+2/+3`
  для этого `ISODOW` не создаются.
  **P2-14:** все даты теста берутся из БД (`CURRENT_DATE`, `LOCALTIMESTAMP`,
  `date_trunc('day', LOCALTIMESTAMP)`), не из JVM (`LocalDate.now()` запрещён); ожидаемая
  `forecastdate` вычисляется SQL-запросом `date_trunc('day', LOCALTIMESTAMP) + 1`, чтобы не
  расходиться на границе суток.
- Для `PricingRecommendationIT` (P2-09): `404` на `spotId=3&typeId=3` — это `base == null`
  (точка 3 и тип 3 существуют, но нет ни `Pricing`, ни `OpponentPrices`); «точка не найдена»
  проверяется отдельно `spotId=999999`.
- Для `ClientHistoryIT` (P2-16) значения фиксированы seed-фикстурами:
  `booking 1`/`booking 2` имеют `startat = +1 day` (`> now`) → `totalSpent=0.00` у client 2/3;
  `rent 2` (`inventory 6`, `startat=-10h`, `duration=4h`) → `overdueRents=1` у client 3;
  `repairrequest 1` — на `inventory 4`, который не арендовали client 1/3 → `damagesCount=0`.
  **Нельзя** добавлять в `reset.sql` брони с `startat <= now` или ремонты на `inventory 1/6`,
  иначе значения «поплывут».

### 21.2. Миграция scope-теста (D-P2-02, owner — `test-designer`)

- Удалить `src/test/java/ru/itmo/is/scope/P2ScopeIT.java`.
- Добавить `src/test/java/ru/itmo/is/scope/UnknownRoutesIT.java` — только реально неизвестные
  маршруты (MANAGER-токен), ожидание `404/405`:
  `GET /nope`, `GET /analytics/nope`, `GET /clients-extra`, `GET /opponents/1/unknown`,
  `GET /repair-centers/1/unknown`, `POST /health`.
- Выполнить **в том же change-set, что M14**: после появления `/clients*`, `/opponents*`
  старый `P2ScopeIT` начнёт падать.

### 21.3. Новые тест-классы

| Модуль | Классы | Покрытие |
|---|---|---|
| M14 | `ClientsListIT` (5) | пагинация, `search`, 403, `id asc` |
| | `ClientGetIT` (3) | 200/404/403 |
| | `ClientHistoryIT` (6) | P2-06: `client 3` → `rentsCount=1, completedRents=0, overdueRents=1, damagesCount=0, totalSpent=0.00, reliabilityScore=85`; `client 1` → `overdueRents=0, damagesCount=0, totalSpent=0.00, reliabilityScore=100`; `client 2` → `lastRentAt=null, totalSpent=0.00, reliabilityScore=100` |
| | `OpponentsCrudIT` (8) | CRUD, валидации, `204/404` |
| | `OpponentPricesIT` (7) | GET/PUT, полная замена, дубликаты, `[]`; P2-17: `[null]` и `{"inventoryTypeId":null}` → `400`, `field=items[i]` |
| | `OpponentAccessIT` (2) | EMPLOYEE/CLIENT → 403 |
| M15 | `RepairCenterCrudIT` (7) | POST/PATCH/DELETE, `409`, 400/404 |
| | `RepairCenterAccessIT` (2) | EMPLOYEE/CLIENT → 403 |
| M16 | `ForecastRefreshIT` (6) | 204, пересчёт, окно 28 дней, `amount=round`, 403 |
| | `ForecastRefreshIdempotencyIT` (2) | два вызова → одинаковые строки |
| | `PricingRecommendationIT` (7) | seed-пример (`spot1,type1,size160` → `1725.00`), множители, `min/max`; два `404` различаются по `detail`: (a) `spotId=3&typeId=3` → `"Нет данных для рекомендации цены"`, (b) `spotId=999999` → `"Точка проката не найдена"` (P2-09/P2-15) |
| | `PricingRecommendationValidationIT` (4) | `400` (size, missing params), 403 |
| | `P2QueryCountIT` (2) | P2-12: полный HTTP (вариант B): warm-up + `getPrepareStatementCount()` до/после одного запроса; логин не входит, JwtFilter **входит** (+1). refresh = JwtFilter+DbClock+delete+history+N; recommendation ≤6 (= JwtFilter + 5 сервисных); service-only бюджет = 5 |

### 21.4. Приёмка и регресс

```
docker info
.\gradlew.bat clean compileJava
.\gradlew.bat test --tests "ru.itmo.is.m14.*" --tests "ru.itmo.is.scope.*"
.\gradlew.bat test --tests "ru.itmo.is.m15.*"
.\gradlew.bat test --tests "ru.itmo.is.m16.*"
.\gradlew.bat clean build          # P2 + полный регресс P0/P1 (510+)
```

**Приёмка (P2-05):**

- `M14` — обязательны `.\gradlew.bat test --tests "ru.itmo.is.m14.*" --tests "ru.itmo.is.scope.*"`
  (в этом же цикле удаляется `P2ScopeIT` и добавляется `UnknownRoutesIT`).
- `M15`, `M16` — приёмка = только свой пакет (`m15.*`, `m16.*`); `scope.*` отдельно **не
  обязателен**, но входит в финальный `clean build`.
- Финальная приёмка P2 — `clean build`: все пакеты `m1.*`…`m16.*`, `unit.*`, `scope.*`.
  После M16 суммарно доступны **82 endpoint** (68 + 14), `P2ScopeIT` отсутствует.

---

## 22. P2 Open Issues

| ID | Вопрос | Временное правило (в документе) |
|---|---|---|
| OI-P2-1 | `ClientHistory` (OQ-4): у `Rent` нет цены/`ReturnedAt`; `damagesCount` не привязан к клиенту напрямую. | Формулы §19.3: `totalSpent` по состоявшимся броням, `damagesCount` по предметам клиента, `score=clamp(100-15*overdue-10*damages)`. Требует подтверждения. |
| OI-P2-2 | Алгоритм пересчёта `DemandForecast` не определён (FR-ANL-8: «алгоритм не определён, OQ-3»). | Среднее за 4 недели по тому же `ISODOW`, `round(rents/4)`, горизонт `today+1..+3`, нули не вставляются. |
| OI-P2-3 | Формула `pricing-recommendation` не определена. | §19.6.2: `base = avg Pricing ?? avg OpponentPrices`, множители `1.15/1.10/0.95/1.00` по спросу и загрузке, `404` без базы. |
| OI-P2-4 | `OpponentPrice.amount` — `INT` в DDL, `number/float` в контракте. | Принимается только целое `>= 0`; ответ — `BigDecimal` scale 2. |
| OI-P2-5 | `DELETE /opponents/{id}` объявляет `409`, но FK на цены — `CASCADE`. | `409` не продуцируется; код сохранён в контракте «на будущее». |
| OI-P2-6 | `DELETE /repair-centers/{id}`: FK `SET NULL`, контракт требует `409`. | Предпроверка `existsByRepairCenterId` → `409 ENTITY_IN_USE`. |
| OI-P2-7 | `POST/PATCH /opponents`: оба поля nullable, не сказано, можно ли создать «пустого» оппонента. | Хотя бы одно поле не blank после trim → иначе `400 field=body`; `PATCH` — полная замена. |
| OI-P2-8 | Дубликаты `(inventoryTypeId,size)` в `PUT /opponents/{id}/prices` (в БД уникальности нет). | `400 VALIDATION_ERROR`, `field=items`. |
| OI-P2-9 | `GET /clients` без `sort` в контракте. | Фиксированный `id asc`. |
| OI-P2-10 | Критерий `404` в `pricing-recommendation`. | Два разных `404`: (a) `spotId` не существует → `detail="Точка проката не найдена"`; (b) `base == null` (нет `Pricing`/`OpponentPrices`) → `detail="Нет данных для рекомендации цены"`; несуществующий `typeId` попадает в (b), т.к. FK не позволит иметь для него цены. Тесты различают по `detail` (P2-15). |
| OI-P2-11 | `P2ScopeIT` → `UnknownRoutesIT`: перечень «реально неизвестных» путей. | §21.2; владелец — `test-designer`, в цикле M14. |

---

## 23. P2 Change log (audit cycle 1)

| ID | Что изменено в PLAYBOOK |
|---|---|
| P2-01 | §19.6.1/§19.7/M16: владелец истории — `AnalyticsRepository.demandHistory(from,to)` → `List<DemandHistoryRow>`; `DemandHistoryRow` — interface-projection с quoted aliases; `AnalyticsRepository.java [M]` добавлен в target-файлы M16; `ForecastRefreshService` вызывает его явно, отдельный `DemandHistoryRepository` не создаётся. |
| P2-02 | §19.6.2 п.6: `inventoryReport(spotId,typeId)` не имеет `size`; сервис фильтрует `InventoryReportRow` **по значению** (`Objects.equals(getSize(), size)` / `Float.compare(...) == 0`, P2-11) и суммирует `total/rented`. |
| P2-03 | §19.7: `ClientHistoryRow`, `DemandHistoryRow`, `PriceStatsRow` — все interface-projections с quoted aliases (как `NotificationRow`/`InventoryReportRow`); record-проекции не используются. |
| P2-04 | §19.4: `PUT .../prices` — `@Valid @RequestBody List<@Valid OpponentPriceRequest>` + сервисная проверка `null`-элементов → `400 field=items[i]`. |
| P2-05 | §21.4: `scope.*` обязателен только для M14 (миграция `P2ScopeIT`); M15/M16 принимаются своим пакетом; `scope.*` входит в финальный `clean build`. |
| P2-06 | §20/M14 и §21.3: точные значения `ClientHistoryIT` (`client 3` — `overdue=1, damages=0, totalSpent=0.00, score=85`; `client 1` — `score=100`; `client 2` — `lastRentAt=null, score=100`). |
| P2-07 | §21.1: точный SQL — 4 `rent` для `inventoryid=2` (`clientid=1, employeeid=1, spotid=1`, `startat=(CURRENT_DATE+1)-28 days`, `duration='1 hour'`) → `amount=1` после refresh. |
| P2-08 | §19.6.1 п.4: явно зафиксировано, что `rents` — суммарный count за 28 дней, `/4` — намеренное приближение (D-P2-04, OI-P2-2), а не точный прогноз. |
| P2-09 | §19.6.2 п.4, §21.1, §21.3: `404` на `spot3/type3` — это `base == null`, а не «точка не найдена»; отдельный кейс — `spotId=999999`. |
| P2-10 | §19.6.2 п.1/п.5, §19.7, M16, §21.3: recommendation использует `RentalSpotRepository.existsById` + `sumForecastCurrent` (БД-время), без `DbClock`; порог ≤6 = JwtFilter + 5 сервисных; замер — полный HTTP (warm-up + дельта одного запроса, логин не входит). **Уточнено в P2-12.** |

---

## 24. P2 Change log (audit cycle 2)

| ID | Что изменено в PLAYBOOK |
|---|---|
| P2-11 | §19.6.2 п.6 и §23/P2-02: сравнение `size` — по значению (`Objects.equals(row.getSize(), size)` или `Float.compare(...) == 0` после unbox); `==` по ссылке запрещён. |
| P2-12 | §20/M16 п.5 и §21.3: методика query-count явно зафиксирована как **полный HTTP** (вариант B): warm-up + дельта одного запроса, логин не входит, JwtFilter входит; recommendation ≤6 (= JwtFilter + 5 сервисных), service-only бюджет = 5; refresh = JwtFilter+DbClock+delete+history+N. |
| P2-13 | §19.6.2 вход: `size` — `@RequestParam(required=false) @Positive Float` в `AnalyticsController`; `size<=0` → `400 VALIDATION_ERROR`, `field="size"`; дублирующая проверка в сервисе. |
| P2-14 | §19.6.1 п.1/п.3: один снимок `now = DbClock.now()`; `today=now.toLocalDate()`, `from=now-28d`, `to=now`; SQL `demandHistory` использует `:from/:to` (без `CURRENT_TIMESTAMP`). §21.1: тест берёт даты из БД (`CURRENT_DATE`/`LOCALTIMESTAMP`), не из JVM. |
| P2-15 | §19.6.2 п.1/п.4, §21.3, OI-P2-10: два `404` различаются `detail` — `"Точка проката не найдена"` vs `"Нет данных для рекомендации цены"`; тест проверяет `detail`. |
| P2-16 | §21.1: зафиксированы причины стабильности `ClientHistoryIT` (`booking 1/2` в будущем → `totalSpent=0.00`; `rent 2` → `overdue=1`; `repairrequest 1` вне аренд client 1/3) и запрет менять эти фикстуры. |
| P2-17 | §21.3 `OpponentPricesIT`: кейсы `[null]` и `{"inventoryTypeId":null}` → `400`, `field=items[i]`. |
| P2-18 | §19.7: quoted aliases обязательны — `PriceStatsRow` (`"avgPrice"`,`"minPrice"`,`"maxPrice"`) и `DemandHistoryRow` (`"typeId"`,`"size"`,`"spotId"`,`"isoDow"`,`"rents"`); только interface-projections, record-проекции запрещены. |
