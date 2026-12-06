# Курсовая работа по информационным системам

## Этап 3. Уровень хранения и уровень бизнес-логики ИС проката горнолыжного инвентаря

**Авторы:** Ануфриев Андрей, Торопов Павел  
**Репозиторий:** `IS_Course_work`  
**Стек:** Java 17, Spring Boot 4.2, Spring Data JPA, Spring Security, PostgreSQL 16/18, Gradle, Testcontainers, Apache POI  
**Дата:** декабрь 2026

---

## 1. Введение

### 1.1. Предметная область

Информационная система сети пунктов проката горнолыжного инвентаря. Система
обслуживает клиентов, кассиров, техников и менеджеров: ведёт справочники точек,
типов инвентаря и ремонтных пунктов, учитывает экземпляры инвентаря и их
состояние, оформляет брони, выдачу и возврат, ремонт, перевозки между точками,
уведомления сотрудников и управленческую аналитику.

### 1.2. Цель этапа 3

В соответствии с заданием на третьем этапе необходимо:

1. изобразить диаграмму классов, представляющую общую архитектуру системы;
2. реализовать **уровень хранения** на основе БД, разработанной на этапе 2;
3. использовать созданные на этапе 2 функции/процедуры pl/pgsql и **не заменять**
   их альтернативной реализацией в Java;
4. реализовать **уровень бизнес-логики** на основе бизнес-процессов этапа 1 и
   построенного уровня хранения.

### 1.3. Результат

- **68 endpoint** реализовано: 42 операции P0 + 26 операций P1.
- Остальные **14 операций P2** зафиксированы контрактом, но в текущую итерацию не
  входят.
- **510 автоматических тестов**, полный `clean build` зелёный.
- Исполняемый bootJar (Java 17), готовый к запуску на helios/локально.

---

## 2. Архитектура

### 2.1. Слои

```mermaid
flowchart TB
    A["Angular SPA (этап 4)"] -->|"REST /api + JWT"| B["Controllers (web)"]
    B --> C["Services (business logic)"]
    C --> D["Repositories (JPA)"]
    C --> E["PlpgsqlGateway"]
    D --> F[("PostgreSQL: схема step-2 + step-3")]
    E --> F
    F --> G["pl/pgsql functions / procedures / triggers"]
    E -.-> G
```

Правила:

- контроллеры не ходят в репозитории и не содержат бизнес-логику;
- сервисы — единственное место вызова репозиториев и `PlpgsqlGateway`;
- изменения выполняются в транзакциях `@Transactional`;
- `PlpgsqlGateway` работает на том же соединении, что и JPA, чтобы `currval`,
  триггеры и компенсации были атомарны.

### 2.2. Пакеты

```text
ru.itmo.is
├── IsApplication
├── common
│   ├── config        SecurityConfig, OpenApiConfig, SchedulingConfig, WebConfig
│   ├── error         ErrorCode, ApiException, GlobalExceptionHandler, ProblemDetailsFactory
│   ├── security      JwtService, JwtFilter, AppPrincipal, UserDirectory, AccessGuard
│   ├── persistence   PlpgsqlGateway, DbClock
│   └── web           PageResponse, SortParameters, SortWhitelist
├── auth
├── employee
├── catalog           RentalSpot, InventoryType, RepairCenter
├── inventory         Inventory, InStock, Pricing, Purchase, WriteOff
├── booking
├── rent
├── repair
├── transfer
├── analytics         Dashboard, financial, inventory reports, export, forecast, advice
└── notification
```

### 2.3. Технологии

| Слой | Технология |
|---|---|
| Язык / runtime | Java 17 (сборка JDK 21 с `--release 17`) |
| Web | Spring Boot 4.2, Spring Web MVC, Jakarta Bean Validation |
| Хранение | Spring Data JPA/Hibernate 7, PostgreSQL 16/18 |
| Вызовы pl/pgsql | `JdbcTemplate`/`Session.doReturningWork`, `SimpleJdbcCall`-эквивалент |
| Безопасность | Spring Security, JWT HS256, opaque refresh (SHA-256), BCrypt |
| Документация | springdoc-openapi 3.0.0 |
| Тесты | JUnit 5, Spring Boot Test, Testcontainers PostgreSQL 16 |
| Отчёты | ручной CSV (RFC 4180), Apache POI 5.4.1 для XLSX |

---

## 3. Диаграмма классов

Полная диаграмма — в [`docs/CLASS_DIAGRAM.md`](./docs/CLASS_DIAGRAM.md). Она
уточняет эскиз `class_diagram.drawio`:

- фронтенд — **Angular**, не Vue;
- `RentalController` разделён на `BookingController` и `RentController`;
- `ServiceActionsController` разделён на `TransferController` и `RepairController`;
- добавлен `NotificationController` (только сотрудники);
- `AnalyticsController` включает dashboard, отчёты, экспорт, прогноз и советы;
- `UserService` разделён на `AuthService`, `EmployeeService`, `ClientService`;
- DTO — records/классы в `web.dto`, а не отдельная «облачная» сущность.

Ключевая цепочка зависимостей:

```text
Controller → Service → Repository / PlpgsqlGateway → PostgreSQL
```

---

## 4. Уровень хранения

### 4.1. Схема БД

Используется схема этапа 2 (20 таблиц, enum-типы, ограничения, индексы) и
аддитивная миграция этапа 3:

| Изменение | Назначение |
|---|---|
| `Employee.Email`, `Employee.PasswordHash` | вход сотрудника по email/паролю |
| `Client.RefreshTokenHash/ExpiresAt`, `Employee.RefreshTokenHash/ExpiresAt` | refresh-сессии |
| `RepairRequest.Description/CreatedAt/CompletedAt` | жизненный цикл ремонта |
| `Rent.Date` → `Rent.StartAt TIMESTAMP` | точное время выдачи; `dueAt = StartAt + Duration` |
| `DemandForecast.ForecastDate`, PK `(InventoryType, SpotID, Size, ForecastDate)` | прогноз на 3 дня по размерам |
| `Notification.CreatedAt`, `AddressTo.IsRead/ReadAt` | уведомления сотрудников |
| `ux_employee_email_lower`, `idx_demandforecast_date_spot` | регистронезависимый email, выборка прогноза |

### 4.2. JPA-сущности

Смэппировано **18 сущностей**: `Client`, `Employee`, `RentalSpot`, `InventoryType`,
`RepairCenter`, `Inventory`, `InStock`, `Pricing`, `Purchase`, `WriteOff`,
`Booking`, `Rent`, `RepairRequest`, `Transfer`, `PackageItem`, `Notification`,
`AddressTo`, `DemandForecast`.

Особенности маппинга:

- точные имена колонок PostgreSQL: `psswrd`, `startat`, `bookingpercent`,
  `rentalspot`, `type`, `forecastdate` и т.д.;
- PostgreSQL ENUM ↔ UPPERCASE API (`available` ↔ `AVAILABLE`);
- составные ключи `InStock(spotid, inventoryid)`, `Pricing(inventoryid, spotid)`,
  `DemandForecast(inventorytype, spotid, size, forecastdate)`;
- `Inventory.Condition` nullable, при чтении `NULL → GOOD`;
- `Rent.Duration`/`InventoryType.Durability` — `Duration`/`INTERVAL`, год считается
  как 365 дней;
- `Notification.CreatedAt` — `insertable=false`, заполняется БД.

`Opponents`/`OpponentPrices` (P2) в JPA не маппировались: в текущей итерации они
не используются.

### 4.3. Обязательные вызовы pl/pgsql

| Функция/процедура | Endpoint |
|---|---|
| `get_available_inventory` | `GET /spots/{spotId}/availability` |
| `get_available_stock_summary` | `GET /stock-summary` |
| `issue_inventory_for_rent` | `POST /rents` |
| `return_inventory_from_rent` | `POST /rents/{id}/return` |
| `register_inventory_purchase` | `POST /inventory/purchases` |

Вызовы выполняются через `PlpgsqlGateway`. Альтернативная реализация этих
запросов на Java/JPA не используется.

### 4.4. Триггеры этапа 2

| Триггер | Как вызывается |
|---|---|
| `trg_validate_booking` | JPA insert `Booking` |
| `trg_process_writeoff` | JPA insert `WriteOff` |
| `trg_package_add_item` | JPA insert `Package` |
| `trg_transfer_status_change` | JPA update `Transfer.Status` (deliver) |

Триггеры не отключаются; предпроверки в сервисах нужны только для выбора кода
ошибки и не заменяют триггер.

### 4.5. Компенсации на бэкенде

Так как триггеры этапа 2 не меняются, часть правил реализована в сервисах:

1. после отмены брони пересчитывается `Inventory.State`;
2. `@Scheduled` снимает `booked` с предметов без будущих броней
   (`releaseOrphanBooked`);
3. при удалении предмета из перевозки/отмене перевозки предмет возвращается в
   `InStock` отправителя и в `available`; `Package` сохраняется как история;
4. при возврате с повреждением создаётся `RepairRequest` (`price=0`, `pending`);
5. для «доступно на даты» используется `get_available_inventory`, а не summary;
6. `RepairRequest.Price=0` трактуется как «цена ещё не оценена».

---

## 5. Уровень бизнес-логики

### 5.1. Модули реализации

| Модуль | Содержание | Endpoint’ов | Тестов |
|---|---|---:|---:|
| M1 Foundation | config, security, ошибки, 18 сущностей, `PlpgsqlGateway`, `/health` | 1 | 43 |
| M2 Auth + Employees | register/login/refresh/logout/me, создание сотрудника | 6 | 38 |
| M3 Catalog + Availability | spots, inventory-types, availability, stock-summary, sizes | 6 | 22 |
| M4 Inventory | list/get, закупка, списание, повреждение | 5 | 50 |
| M5 Bookings | create/my/get/list/cancel + компенсации | 5 | 45 |
| M6 Rents + Repairs | issue/return, list/my/get, repair list/get/update/complete | 9 | 82 |
| M7 Transfers + Notifications | create/add/ship/deliver, notifications list/count/read | 9 | 53 |
| M8 Dashboard + AC-CROSS | dashboard, единый формат ошибок, 405/415, атомарность | 1 | 17 |
| M9 Employees admin + Catalog CRUD | employees list/get/patch/delete/reset, spots/types CRUD, repair-centers GET | 12 | 59 |
| M10 Inventory extras | history, pricing, attention, repair-recommendation | 4 | 26 |
| M11 Transfers + Notifications extras | remove/cancel, read-all/create | 4 | 22 |
| M12 Analytics reports | financial, inventory, reports, CSV/XLSX export | 4 | 22 |
| M13 Forecast + advice | forecast, transfer-advice + `DemandForecast` | 2 | 12 |
| scope / unit / context | P2-scope, unit, context | — | 19 |

Итого: **68 endpoint**, **510 тестов**.

### 5.2. Ключевые сценарии

- **Авторизация.** Регистрация клиента, вход сотрудника/клиента, refresh-ротация,
  logout, `/auth/me`. Access JWT — 15 минут, refresh — 7 дней, в БД SHA-256.
- **Поиск и бронирование.** Клиент ищет доступный инвентарь на даты, создаёт
  бронь; триггер проверяет пересечение ±20 минут и переводит предмет в `booked`;
  отмена пересчитывает состояние.
- **Выдача и возврат.** Кассир выдаёт инвентарь через процедуру
  `issue_inventory_for_rent`; возврат — через `return_inventory_from_rent`;
  повреждение создаёт заявку на ремонт.
- **Ремонт.** Техник/менеджер ведёт заявку: `PENDING → IN_PROGRESS → COMPLETED`
  (или `CANCELLED`), при завершении предмет снова `available`/`booked`.
- **Перевозка.** Менеджер создаёт перевозку, сотрудник упаковывает/отправляет,
  получатель принимает; триггеры переносят предметы между точками.
- **Уведомления.** Только сотрудники: список, счётчик, прочтение, read-all,
  создание менеджером.
- **Аналитика.** Dashboard, financial, inventory, отчёты, CSV/XLSX, прогноз,
  рекомендации по перевозке.

### 5.3. Безопасность

- роли `CLIENT`, `EMPLOYEE`, `MANAGER`; `MANAGER ⊇ EMPLOYEE`;
- `EMPLOYEE` ограничен `spotId` из JWT; `MANAGER` — все точки;
- `@PreAuthorize` на методах + `AccessGuard` в сервисах;
- `JwtFilter` строит `AppPrincipal`; `UserDirectory` проверяет, что пользователь
  ещё существует;
- публичные: `/auth/login`, `/auth/client/register`, `/auth/refresh`, `/spots`,
  `/inventory-types`, `/spots/{id}/availability`, `/stock-summary`,
  `/spots/{id}/sizes`, `/health`.

### 5.4. Ошибки и сквозные правила

- RFC 7807 `application/problem+json` + `code`, `instance=/api/...`;
- `errors[]` только для 400;
- `405`/`415` возвращают фактический HTTP-статус в теле;
- пагинация `page` с 0, `size` 20 (max 100);
- enum в API — UPPERCASE, в БД — lowercase;
- деньги — `BigDecimal` scale 2;
- CORS для `http://localhost:4200`, `Content-Disposition` экспонируется.

---

## 6. Тестирование

Тесты — интеграционные, на **Testcontainers PostgreSQL 16**. Схема накатывается
скриптами этапа 2 + миграцией + seed; `reset.sql` изолирует данные перед каждым
тестом.

- Полный `clean build`: **510 passed / 0 failed / 0 skipped**.
- Пакеты `m1.* … m13.*`, `scope.*`, `unit.*`, `IsApplicationTests`.
- Покрыты: роли, 401/403/404/409, пагинация, сортировка, валидации, D-ANL,
  компенсации, N+1-бюджеты, CSV/XLSX, P2-scope.
- `scope.P2ScopeIT` гарантирует, что P2-маршруты отсутствуют (404/405).

Запуск:

```powershell
cd step_3
docker info
.\gradlew.bat clean build
```

---

## 7. Развёртывание и запуск

### 7.1. База данных

```powershell
cd D:\Projects\Study\IS\IS_Course_work
$env:DB_SCHEMA="s467742"
psql $env:DB_URL -v ON_ERROR_STOP=1 -f step_3/db/00_setup.sql
```

Если схема этапа 2 уже есть:

```powershell
$env:DB_SCHEMA="s467742"
psql $env:DB_URL -v ON_ERROR_STOP=1 -f step_3/db/01_migration.sql
psql $env:DB_URL -v ON_ERROR_STOP=1 -f step_3/db/02_seed.sql
```

### 7.2. Приложение

```powershell
$env:DB_URL="jdbc:postgresql://localhost:5432/studs?currentSchema=s467742"
$env:DB_USER="<user>"
$env:DB_PASSWORD="<password>"
$env:DB_SCHEMA="s467742"
$env:JWT_SECRET="<>=32 символов>"
$env:CORS_ALLOWED_ORIGINS="http://localhost:4200"
$env:PORT="28190"

cd step_3
.\gradlew.bat bootRun
```

- Swagger: `http://localhost:28190/api/swagger-ui/index.html`
- OpenAPI JSON: `http://localhost:28190/api/v3/api-docs`
- Health: `http://localhost:28190/api/health`

### 7.3. Демо-аккаунты

Пароль у всех: `Password1!`.

| Роль | Email |
|---|---|
| Клиент | `client@demo.ru` |
| Клиент | `ivan.i@example.com` |
| Клиент | `anna.s@example.com` |
| Кассир (точка 1) | `cashier@demo.ru` |
| Менеджер (точка 2) | `manager@demo.ru` |
| Техник (точка 1) | `technician@demo.ru` |

---

## 8. Ограничения и дальнейшая работа

### 8.1. Не реализовано (P2, 14 endpoint)

- `GET /clients`, `GET /clients/{id}`, `GET /clients/{id}/history`;
- `GET/POST/PATCH/DELETE /opponents`, `GET/PUT /opponents/{id}/prices`;
- `POST/PATCH/DELETE /repair-centers` (чтение `GET /repair-centers` уже есть);
- `POST /analytics/forecast/refresh`;
- `GET /analytics/pricing-recommendation`.

### 8.2. Принятые допущения

- формулы dashboard/financial/inventory/forecast/advice — D-ANL/OI-P1, требуют
  согласования с преподавателем;
- `ddl-auto=none`: схема ведётся SQL-скриптами;
- год в `Duration` считается как 365 дней (2/3/5 years → 730/1095/1825);
- `transfersCount` не фильтруется по дате (у `Transfer` нет даты);
- `TransferService.create` → 409 при повторной упаковке уже перемещённого
  предмета;
- lowercase enum в query → 400 (контракт требует UPPERCASE).

### 8.3. Технический долг

- убрать комментарную правку в `step_2/dml.sql` и `.bkp` (сделано в финальной
  гигиене);
- deprecated `TestRestTemplate`/`UserType` — не блокирует;
- тестовые пробелы: изоляция Pricing-блокировки spot, Purchase.TypeID,
  `sort=position`, отдельный `DemandForecastMappingIT`, null-путь `amount`,
  мульти-строчный transfer-advice.

---

## 9. Заключение

На третьем этапе реализованы уровень хранения и уровень бизнес-логики ИС проката
горнолыжного инвентаря. Уровень хранения использует согласованную схему
PostgreSQL, JPA-сущности, репозитории и обязательные pl/pgsql-функции/процедуры
и триггеры этапа 2. Уровень бизнес-логики реализует 68 операций, роли и
ограничения, транзакции и компенсации, единый формат ошибок и полный набор
автоматических тестов. Система готова к демонстрации на helios и к разработке
уровня представления (Angular) на четвёртом этапе.

---

## Приложение A. История коммитов

| Модуль | Commit |
|---|---|
| M1 Foundation | `49bfaf1` |
| db/docs | `68f0a64` |
| M2 Auth/Employees | `fbc106f` |
| M3 Catalog/Availability | `5c24aaf` |
| M4 Inventory | `0039039` |
| M5 Bookings | `70ad481` |
| M6 Rents/Repairs | `792996a` |
| M7 Transfers/Notifications | `13a59e9` |
| M8 Dashboard/AC-CROSS | `e875ac2` |
| P0 STATUS | `2d68f97` |
| M9 Employees admin/Catalog CRUD | `25326ac` |
| M10 Inventory extras | `5d5361a` |
| M11 Transfers/Notifications extras | `0f88d03` |
| M12 Analytics reports/export | `a9e9417` |
| M13 Forecast/advice | `215e310` |
| P1 STATUS | `4c5eb40` |

## Приложение B. Трассировка pl/pgsql → endpoint

| pl/pgsql / триггер | Endpoint |
|---|---|
| `get_available_inventory` | `GET /spots/{spotId}/availability` |
| `get_available_stock_summary` | `GET /stock-summary` |
| `issue_inventory_for_rent` | `POST /rents` |
| `return_inventory_from_rent` | `POST /rents/{id}/return` |
| `register_inventory_purchase` | `POST /inventory/purchases` |
| `trg_validate_booking` | `POST /bookings` |
| `trg_process_writeoff` | `POST /inventory/{id}/write-off` |
| `trg_package_add_item` | `POST /transfers`, `POST /transfers/{id}/inventory` |
| `trg_transfer_status_change` | `POST /transfers/{id}/deliver` |

## Приложение C. Демо-сценарий

Пошаговый сценарий на 5–7 минут — в [`docs/DEMO.md`](./docs/DEMO.md).
