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

### 1.3. Вне scope (не реализуется, заглушек не создаётся)

- **P1:** FR-EMP-2…FR-EMP-6; FR-CAT-3, FR-CAT-4, FR-CAT-5, FR-CAT-7, FR-CAT-8, FR-CAT-9,
  FR-CAT-10; FR-INV-6, FR-INV-7, FR-INV-8, FR-INV-9; FR-TRF-7, FR-TRF-8; FR-ANL-2…FR-ANL-7;
  FR-NTF-4, FR-NTF-5.
- **P2:** FR-CLI-1…FR-CLI-3; FR-CAT-11…FR-CAT-19; FR-ANL-8, FR-ANL-9.
- Frontend (Angular), миграции Flyway/Liquibase, изменение `step_2/*` и `db/*`, клиентские
  уведомления, invite-flow, версионирование API, rate limiting, аудит.

Сущности, нужные только для P1/P2 (`Opponents`, `OpponentPrices`, `DemandForecast`),
**не создаются** (REQ §5.4).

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
| D-14 | `DELETE /spots/{id}` и прочее P1 — не реализуется; правило OQ-9 зафиксировано на будущее | REQ §5.2 |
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
P0-операция не осталась без модуля; P1/P2 не реализуются.
