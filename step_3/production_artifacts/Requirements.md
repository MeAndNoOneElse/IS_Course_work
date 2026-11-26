# Requirements — этап 3 (backend), ИС проката горнолыжного инвентаря

Документ фиксирует требования к **серверной части** (уровень хранения + уровень бизнес-логики)
итерации P0. Источники истины (не переписываются):

- `docs/API_CONTRACT.md`, `docs/openapi.yaml` — контракт API (endpoints, роли, DTO, ошибки, приоритеты);
- `docs/ARCHITECTURE.md` — слои, пакеты, привязка к pl/pgsql;
- `db/README.md`, `db/00_setup.sql`, `db/01_migration.sql`, `db/02_seed.sql` — схема и данные этапа 3;
- `step_2/ddl.sql`, `triggers.sql`, `function_1..5.sql`, `index.sql`, `dml.sql` — схема, функции, триггеры этапа 2.

Приоритеты (`P0`/`P1`/`P2`) взяты из `API_CONTRACT.md` §4 без изменений. Если документ-источник
чего-то не определяет, это вынесено в §12 «Открытые вопросы / конфликты», а не решено молча.

---

## 1. Назначение, границы, контекст

### 1.1. Назначение

Backend ИС проката горнолыжного инвентаря: REST API для сети пунктов проката
(точки `RentalSpot`), учёта инвентаря, бронирования, выдачи/возврата, ремонта,
перевозок между точками, справочников, уведомлений сотрудников и управленческой аналитики.

Реализуются два уровня (этап 3 курсовой): **уровень хранения** (JPA-сущности/репозитории
+ обёртка над pl/pgsql этапа 2) и **уровень бизнес-логики** (сервисы, транзакции,
компенсации, безопасность). Уровень представления (Angular) — этап 4, в границы не входит.

### 1.2. Границы итерации

| В scope сейчас (P0) | Вне scope (P1/P2 — зафиксированы в §5, не реализуются в этой итерации) |
|---|---|
| Auth: register/login/refresh/logout/me | Управление сотрудниками кроме создания |
| `POST /employees` | Клиенты (поиск/карточка/история), CRUD справочников |
| Чтение справочников: spots, inventory-types | Ремонтные пункты (кроме чтения), конкуренты |
| Доступность и остатки | История инвентаря, тарифы, внимание, рекомендация ремонта |
| Инвентарь: список/карточка/закупка/списание/повреждение | Отмена перевозки и удаление предмета из посылки |
| Брони: создание/мои/детали/отмена/список | Расширенная аналитика, отчёты, экспорт, прогноз |
| Аренды: выдача/список/мои/детали/возврат | read-all и создание уведомлений |
| Ремонт: список/детали/решение/завершение | `GET /health` (P2, реализуется тривиально) |
| Перевозки: список/детали/создание/упаковка/отправка/приём | |
| Аналитика: `GET /analytics/dashboard` | |
| Уведомления: список/счётчик/прочтение | |
| `GET /health` (P2, тривиально) | |

### 1.3. Акторы и роли

| Роль в API | Носитель | Правила доступа |
|---|---|---|
| `CLIENT` | запись `Client` | регистрация, вход, поиск доступности, создание брони, свои брони/аренды. Любой доступ к чужим объектам → `403 FORBIDDEN`. |
| `EMPLOYEE` | `Employee.Position ∈ {cashier, technician}` | операции **своей** точки: `Inventory`, брони, выдачи/возвраты, ремонт, перевозки, уведомления. `spotId` берётся из JWT, из тела/query не принимается как источник полномочий. |
| `MANAGER` | `Employee.Position = manager` | все права `EMPLOYEE` + все точки, справочники, закупки, списание, отчёты, уведомления сотрудникам. |

Правила:

- **A-1.** `MANAGER ⊇ EMPLOYEE` (по `API_CONTRACT` §2). Проверка ролей — на уровне метода
  (`@PreAuthorize`), проверка точки — в сервисе.
- **A-2.** Для `EMPLOYEE` (не manager) любой объект, привязанный к другой точке, даёт
  `403 FORBIDDEN`; отсутствующий объект — `404 NOT_FOUND`.
- **A-3.** Для `CLIENT` идентификатор клиента всегда берётся из JWT; `clientId` из тела запроса
  для клиентских операций не используется.
- **A-4.** Роль выводится из `Employee.Position`: `manager → MANAGER`, `cashier|technician → EMPLOYEE`,
  `Position IS NULL → EMPLOYEE` (допущение, см. OQ-11).
- **A-5.** «Публично» (`security: []`): `POST /auth/*` (кроме `/auth/logout`, `/auth/me`),
  `GET /spots`, `GET /spots/{id}`, `GET /inventory-types`, `GET /spots/{spotId}/availability`,
  `GET /stock-summary`, `GET /spots/{spotId}/sizes`, `GET /health`. Заголовок `Authorization`
  на публичных операциях игнорируется и не приводит к `401`.

### 1.4. Базовые технические параметры

| Параметр | Значение |
|---|---|
| Base URL | `http://localhost:28190/api`, на helios `http://<host>:28190/api` |
| Порт | 28190 (`PORT` из окружения, дефолт 28190) |
| Контекстный путь | `/api` (`server.servlet.context-path=/api`), контроллеры маппятся без `/api` |
| Swagger UI | `<base>/swagger-ui/index.html`, OpenAPI JSON `<base>/v3/api-docs` |
| Content-Type | `application/json`; ошибки — `application/problem+json` |

---

## 2. Целевой технологический стек

| Слой | Технология |
|---|---|
| Язык / runtime | Java 17 (toolchain в `build.gradle`; фактическое окружение — JDK 21, см. OQ-12), JVM на helios |
| Фреймворк | Spring Boot 4.2.0, Spring Web MVC, Spring Data JPA (Hibernate), Spring Security |
| JWT | `spring-boot-starter-oauth2-resource-server` (JWT decode/verify), `JwtEncoder`/`JwtDecoder` |
| БД | PostgreSQL 16; схема этапов 2+3 (одна схема, имя из `DB_SCHEMA`) |
| Доступ к pl/pgsql | `JdbcTemplate` / `SimpleJdbcCall` в тонкой обёртке `PlpgsqlGateway`; native query для set-returning functions |
| Маппинг | MapStruct/ручные мапперы (на выбор реализации), Lombok |
| Валидация | Jakarta Bean Validation |
| Документация API | `springdoc-openapi` (Swagger UI) |
| Тесты | JUnit 5, Spring Boot Test, Testcontainers PostgreSQL 16 |
| Сборка | Gradle (wrapper), артефакт — исполняемый jar |

Обязательные зависимости, которых нет в текущем `build.gradle` и которые нужно добавить:
spring-boot-starter-security, oauth2-resource-server/jose, springdoc-openapi, testcontainers
(postgresql, junit-jupiter).

---

## 3. Общие правила API

### 3.1. Форматы

| Аспект | Правило |
|---|---|
| Даты/время | ISO-8601 без таймзоны: `2026-12-10T10:00:00` (`LocalDateTime`), дата `2026-12-10` (`LocalDate`). Таймзона не передаётся и не конвертируется. |
| Деньги | JSON number, ровно 2 знака после запятой (`1500.00`); хранение — `REAL`, ответ — округление HALF_UP до 2 знаков. |
| ID | JSON number (`Long`, BIGSERIAL). |
| Enum | В API — UPPERCASE, в БД — lowercase (§8.1). |
| Пагинация | `page` с 0 (default 0, min 0), `size` (default 20, min 1, max 100). Ответ: `{content, page, size, totalElements, totalPages}`. `size > 100` или `page < 0` → `400 VALIDATION_ERROR`. |
| Сортировка | `sort=field,asc` или `sort=field,desc`; поле — из белого списка эндпоинта; иначе `400 VALIDATION_ERROR`. |
| Ошибки | RFC 7807 (`type`, `title`, `status`, `detail`, `instance`, `code`, `errors[]`), `errors` — для 400: `[{field, message}]`. |
| Null-поля | Присутствуют в JSON со значением `null` (не опускаются), кроме `errors`, который опускается для не-400. |

### 3.2. Коды ошибок и HTTP-статусы

| `code` | HTTP | Когда |
|---|---|---|
| `VALIDATION_ERROR` | 400 | невалидные path/query/body, нарушение формата, неизвестный enum, неверный `sort` |
| `INVALID_CREDENTIALS` | 401 | неверный email/пароль |
| `TOKEN_EXPIRED` | 401 | истёкший/невалидный access JWT (по `exp`), повтор запроса после refresh |
| `REFRESH_TOKEN_INVALID` | 401 | refresh не найден, истёк, не совпал хэш |
| `UNAUTHORIZED` | 401 | нет/битый `Authorization`, пользователь удалён, неверная подпись |
| `FORBIDDEN` | 403 | роль не позволяет или объект вне `spotId` |
| `NOT_FOUND` | 404 | объект не существует |
| `EMAIL_TAKEN` | 409 | email занят (регистронезависимо) |
| `BOOKING_CONFLICT` | 409 | пересечение интервалов брони (±20 мин), бронь уже началась при отмене, нет подходящей брони при выдаче |
| `INVENTORY_NOT_AVAILABLE` | 409 | состояние/повреждение не допускают операцию |
| `INVENTORY_NOT_ON_SPOT` | 409 | предмет не числится на нужной точке |
| `RENT_ALREADY_CLOSED` | 409 | аренда уже `completed` |
| `TRANSFER_INVALID_STATE` | 409 | недопустимый переход статуса перевозки |
| `REPAIR_INVALID_STATE` | 409 | недопустимый переход статуса заявки на ремонт |
| `INTERNAL_ERROR` | 500 | непредвиденная ошибка (в контракте отсутствует, см. OQ-13) |

Правило: одна и та же семантическая ошибка возвращает один и тот же `code` независимо от эндпоинта.

### 3.3. Транзакции

- Любая операция записи — одна транзакция БД (`@Transactional`), включая вызовы pl/pgsql.
- Вызов pl/pgsql выполняется на том же соединении/в той же транзакции, что и JPA-операции
  сервиса (иначе компенсации и проверки теряют атомарность).
- Компенсации (§6.3) выполняются в той же транзакции, что и основная операция.
- Ошибки БД (исключения pl/pgsql, нарушения ограничений) маппятся в `code` по §3.2;
  немаркированные — `500 INTERNAL_ERROR`.

---

## 4. Функциональные требования

Обозначения: **П** — публично, **К** — `CLIENT`, **С** — `EMPLOYEE` (включая `MANAGER`),
**М** — только `MANAGER`. В колонке «Хранимка» — обязательный вызов pl/pgsql/триггер этапа 2.

### 4.1. Auth

| FR | Метод и путь | Роль | P | Вход → Выход | Валидации и ошибки | Хранимка |
|---|---|---|---|---|---|---|
| FR-AUTH-1 | `POST /auth/client/register` | П | P0 | `{name, email, password}` → `201 TokenResponse` | `name` not blank ≤150; `email` формат, ≤150, уникален регистронезависимо (проверка по `Client` и `Employee` → `409 EMAIL_TAKEN`); `password` ≥8 и ≤72 байт; иначе `400 VALIDATION_ERROR`. Пароль → BCrypt. Создаётся `Client`, выдаётся пара токенов. | — |
| FR-AUTH-2 | `POST /auth/login` | П | P0 | `{email, password}` → `200 TokenResponse` | Поиск: `Employee` по `LOWER(Email)` (при `PasswordHash IS NOT NULL`), затем `Client` по email. Пароль проверяется BCrypt. Ошибка всегда `401 INVALID_CREDENTIALS` без раскрытия, что именно неверно. `400 VALIDATION_ERROR` при пустом/невалидном теле. Успех: `expiresIn=900`, refresh перезаписывается (одна активная сессия). | — |
| FR-AUTH-3 | `POST /auth/refresh` | П | P0 | `{refreshToken}` → `200 TokenResponse` | SHA-256 hex токена сравнивается с `RefreshTokenHash` (сначала `Employee`, затем `Client`) и `RefreshTokenExpiresAt > now`; иначе `401 REFRESH_TOKEN_INVALID`. Успех: ротация (новый opaque refresh, новый хэш, срок 7 дней), новый access. `400` при пустом теле. | — |
| FR-AUTH-4 | `POST /auth/logout` | auth | P0 | `{refreshToken}` → `204` | Требуется валидный access. Если хэш совпал с текущим — обнулить `RefreshTokenHash` и `RefreshTokenExpiresAt`; иначе `204` (идемпотентно, OQ-2). Нет/битый access → `401 UNAUTHORIZED`. | — |
| FR-AUTH-5 | `GET /auth/me` | auth | P0 | — → `200 User` | Пользователь перечитывается из БД по `sub` (`CLIENT:<id>` / `EMPLOYEE:<id>`). Удалён/не найден → `401 UNAUTHORIZED`. `spotAddress` — адрес точки сотрудника (для клиента `null`). | — |

`TokenResponse` = `{accessToken, refreshToken, tokenType:"Bearer", expiresIn:900, user}`;
`User` = `{id, type:CLIENT|EMPLOYEE, name, email, role:CLIENT|EMPLOYEE|MANAGER, position, spotId, spotAddress}`.

### 4.2. Employees

| FR | Метод и путь | Роль | P | Вход → Выход | Валидации и ошибки | Хранимка |
|---|---|---|---|---|---|---|
| FR-EMP-1 | `POST /employees` | М | P0 | `{name, email, password, position, spotId}` → `201 Employee` | Все поля обязательны: `name` not blank ≤150; `email` формат ≤150 и уникален регистронезависимо (индекс `ux_employee_email_lower`) → `409 EMAIL_TAKEN`; `password` ≥8/≤72 байта → BCrypt; `position ∈ {MANAGER,CASHIER,TECHNICIAN}`; `spotId` обязателен и должен существовать → иначе `400 VALIDATION_ERROR`. Создаётся сотрудник сразу с паролем (без invite-flow). | — |
| FR-EMP-2 | `GET /employees` | М | P1 | `page,size,sort,position,spotId,search` → `EmployeePage` | `search` — по `Name`/`Email` (ILIKE). | — |
| FR-EMP-3 | `GET /employees/{id}` | М | P1 | — → `Employee` | `404`. | — |
| FR-EMP-4 | `PATCH /employees/{id}` | М | P1 | `{name?, email?, position?, spotId?}` → `Employee` | Частичное обновление; `email` — та же уникальность (`409`); `spotId: null` допустим. | — |
| FR-EMP-5 | `DELETE /employees/{id}` | М | P1 | — → `204` | Физическое удаление; `Rent.EmployeeID` станет `NULL` (`ON DELETE SET NULL`). `404`. | — |
| FR-EMP-6 | `POST /employees/{id}/reset-password` | М | P1 | `{newPassword}` → `204` | `newPassword` ≥8/≤72 байта; BCrypt; текущий refresh сотрудника обнуляется. `404`. | — |

### 4.3. Clients (P2)

| FR | Метод и путь | Роль | P | Вход → Выход | Примечание |
|---|---|---|---|---|---|---|
| FR-CLI-1 | `GET /clients` | М | P2 | `page,size,search` → `ClientPage` | поиск по `Name`/`Email` (ILIKE) |
| FR-CLI-2 | `GET /clients/{id}` | М | P2 | — → `Client` | `404` |
| FR-CLI-3 | `GET /clients/{id}/history` | М | P2 | — → `ClientHistory` | `rentsCount, completedRents, overdueRents, damagesCount, totalSpent, lastRentAt, reliabilityScore`; формулы не зафиксированы (OQ-4) |

### 4.4. Catalog

| FR | Метод и путь | Роль | P | Вход → Выход | Валидации и ошибки | Хранимка |
|---|---|---|---|---|---|---|
| FR-CAT-1 | `GET /spots` | П | P0 | — → `Spot[]` | без пагинации; сортировка по `id` | — |
| FR-CAT-2 | `GET /spots/{id}` | П | P0 | — → `Spot` | `404 NOT_FOUND` | — |
| FR-CAT-3 | `POST /spots` | М | P1 | `{address}` → `201 Spot` | `address` not blank ≤255 | — |
| FR-CAT-4 | `PATCH /spots/{id}` | М | P1 | `{address}` → `Spot` | `404` | — |
| FR-CAT-5 | `DELETE /spots/{id}` | М | P1 | — → `204` | `404`; `409`, если на точке есть `InStock` (`ON DELETE RESTRICT`) или `Rent`/`Transfer` (`RESTRICT`); отдельно: `Pricing.SpotID` входит в PK и `ON DELETE SET NULL` — при наличии тарифов удаление падает, отдавать `409` (OQ-9) | — |
| FR-CAT-6 | `GET /inventory-types` | П | P0 | — → `InventoryType[]` | `durabilityDays` = `Durability` в днях (`null`, если `NULL`); без пагинации, сортировка по `name` | — |
| FR-CAT-7 | `POST /inventory-types` | М | P1 | `{name, durabilityDays?}` → `201 InventoryType` | `name` not blank ≤50; `durabilityDays ≥ 0` → `INTERVAL 'n days'` | — |
| FR-CAT-8 | `PATCH /inventory-types/{id}` | М | P1 | `{name, durabilityDays?}` → `InventoryType` | `404` | — |
| FR-CAT-9 | `DELETE /inventory-types/{id}` | М | P1 | — → `204` | `404`; `409` при `ON DELETE RESTRICT` (есть инвентарь/закупки) | — |
| FR-CAT-10 | `GET /repair-centers` | С | P1 | — → `RepairCenter[]` | сортировка по `id` | — |
| FR-CAT-11 | `POST /repair-centers` | М | P2 | `{address}` → `201 RepairCenter` | `address` not blank ≤255 | — |
| FR-CAT-12 | `PATCH /repair-centers/{id}` | М | P2 | `{address}` → `RepairCenter` | `404` | — |
| FR-CAT-13 | `DELETE /repair-centers/{id}` | М | P2 | — → `204` | `404`; `RepairRequest.RepairCenterID` обнулится (`SET NULL`) | — |
| FR-CAT-14 | `GET /opponents` | М | P2 | — → `Opponent[]` | — | — |
| FR-CAT-15 | `POST /opponents` | М | P2 | `{orgName?, address?}` → `201 Opponent` | поля ≤150/≤255 | — |
| FR-CAT-16 | `PATCH /opponents/{id}` | М | P2 | `{orgName?, address?}` → `Opponent` | `404` | — |
| FR-CAT-17 | `DELETE /opponents/{id}` | М | P2 | — → `204` | `404`; каскадное удаление цен | — |
| FR-CAT-18 | `GET /opponents/{id}/prices` | М | P2 | — → `OpponentPrice[]` | `404` | — |
| FR-CAT-19 | `PUT /opponents/{id}/prices` | М | P2 | `[{inventoryTypeId,size,amount}]` → `OpponentPrice[]` | полная замена списка; `amount ≥ 0`, `size > 0`; `404` | — |

### 4.5. Availability

| FR | Метод и путь | Роль | P | Вход → Выход | Валидации и ошибки | Хранимка |
|---|---|---|---|---|---|---|
| FR-AVL-1 | `GET /spots/{spotId}/availability` | П | P0 | `typeId`(required), `size`(required), `start`,`end`(required, date-time) → `AvailabilityItem[]` | Все параметры обязательны → `400`. `end <= start` → `400 VALIDATION_ERROR` (в т.ч. маппинг исключения функции). `404` не возвращается: неизвестная точка/тип/размер → пустой массив. `price` может быть `null`, если нет `Pricing`. Ответ: `{inventoryId, condition, wearPercent, price}`; `wearPercent = Inventory.BookingPercent`. | `get_available_inventory(spotId, typeId, size, start, end)`; буфер 20 минут — дефолт функции, клиентом не управляется |
| FR-AVL-2 | `GET /stock-summary` | П | P0 | `spotId`(optional) → `StockSummaryItem[]` | Без `spotId` — вся сеть. Считает только `state='available'` и `condition <> 'damaged'`; для «доступно на даты» не используется. | `get_available_stock_summary(spotId)` |
| FR-AVL-3 | `GET /spots/{spotId}/sizes` | П | P0 | `typeId`(required) → `number[]` | `404`, если точка не найдена (OQ-5); иначе — отсортированный по возрастанию список различных `Inventory.Size` на точке для типа; пустой массив допустим. | JPA-запрос по `InStock ⋈ Inventory` (без pl/pgsql) |

`StockSummaryItem` = `{spotId, spotAddress, typeId, typeName, size, availableCount}`.

### 4.6. Inventory

| FR | Метод и путь | Роль | P | Вход → Выход | Валидации и ошибки | Хранимка |
|---|---|---|---|---|---|---|
| FR-INV-1 | `GET /inventory` | С | P0 | `page,size,sort,spotId,typeId,itemSize,state,condition,search` → `InventoryPage` | Не-`MANAGER`: `spotId` принудительно = `principal.spotId` (переданный чужой `spotId` игнорируется, объекты других точек не возвращаются). `search` — по `InventoryType.Name` (ILIKE), см. OQ-6. `sort` ∈ `{id,size,state,condition,wearPercent}`, default `id,asc`. `state`/`condition` — UPPERCASE (§8.1). `400` при неизвестном enum/сортировке. | JPA (Specification) |
| FR-INV-2 | `GET /inventory/{id}` | С | P0 | — → `InventoryItem` | `404`; не-`MANAGER` и предмет не на его точке → `403 FORBIDDEN`. `spotId/spotAddress/price` — из текущего `InStock`/`Pricing` (если предмет в перевозке — `null`). | JPA |
| FR-INV-3 | `POST /inventory/purchases` | М | P0 | `{items:[{typeId,size,bookingPercent,purchasePrice,source,spotId?,rentalPrice?}]}` (`minItems=1`) → `201 {items:[{inventoryId,purchaseId}]}` | `typeId` существует (`400` иначе), `size > 0`, `0 ≤ bookingPercent ≤ 100`, `purchasePrice ≥ 0`, `source` not blank ≤255, `spotId` существует, `rentalPrice ≥ 0`; `rentalPrice` без `spotId` → `400` (процедура иначе проигнорирует тариф). Каждый элемент — отдельный вызов процедуры; результат в порядке элементов запроса; любой сбой → откат всей транзакции. `409` — только при конфликте ограничений БД (OQ-7). | `register_inventory_purchase(...)` для каждого элемента |
| FR-INV-4 | `POST /inventory/{id}/write-off` | М | P0 | `{reason, exploitationDays?}` → `204` | `reason ∈ {OVER_WORN,BROKEN_BEYOND_REPAIR,LOST,EXPIRED}` → lowercase; `exploitationDays ≥ 0` → `ExploitationDuration = n * INTERVAL '1 day'` (`null` допустим). `404`. `409 INVENTORY_NOT_AVAILABLE`, если `State='written_off'` или `State ∈ ('rented','in_transfer')` (OQ-8). После вставки `WriteOff` триггер чистит `InStock`, будущие брони, ставит `written_off`. | JPA insert `WriteOff` → триггер `trg_process_writeoff` |
| FR-INV-5 | `POST /inventory/{id}/damage` | С | P0 | `{description, repairCenterId?}` → `201 RepairRequest` | `description` not blank (TEXT); `repairCenterId` существует, если задан. `404`. `409 REPAIR_INVALID_STATE`, если у предмета уже есть открытая заявка (`pending` или `in_progress`) или `State ∈ ('rented','in_transfer','written_off')` (OQ-8). Эффект: `Inventory.Condition='damaged'`, `Inventory.State='needs_repair'`, создаётся `RepairRequest(Price=0, Status=pending, Description, CreatedAt=now)`. Не-`MANAGER` — только своя точка (`403`). | JPA (триггеров нет; логика в сервисе) |
| FR-INV-6 | `GET /inventory/{id}/history` | С | P1 | — → `HistoryEntry[]` | объединение `Purchase`, `Rent`, `RepairRequest`, `WriteOff`; сортировка по дате desc | — |
| FR-INV-7 | `PUT /inventory/{id}/pricing` | М | P1 | `{spotId, price}` → `204` | `price ≥ 0`; upsert в `Pricing(InventoryID, SpotID)`; `404` | — |
| FR-INV-8 | `GET /inventory/attention` | М | P1 | `spotId?` → `AttentionItem[]` | позиции с `condition='damaged'`, `state='needs_repair'`, высоким `BookingPercent` | — |
| FR-INV-9 | `GET /inventory/{id}/repair-recommendation` | М | P1 | — → `RepairRecommendation` | `recommendedAction ∈ {REPAIR,WRITE_OFF,DEFER}`, `reasons[]` | — |

### 4.7. Bookings

| FR | Метод и путь | Роль | P | Вход → Выход | Валидации и ошибки | Хранимка |
|---|---|---|---|---|---|---|
| FR-BKG-1 | `POST /bookings` | К | P0 | `{inventoryId, start, end}` → `201 Booking` | `end > start` (`400`). `inventoryId` существует → иначе `404`. Предпроверка (для выбора кода): `State ∈ (needs_repair,in_repair,written_off)` или `Condition='damaged'` → `409 INVENTORY_NOT_AVAILABLE`; пересечение с существующей бронью (±20 мин) → `409 BOOKING_CONFLICT`. Затем JPA-вставка; триггер валидирует повторно и ставит `Inventory.State='booked'` при `available`. `clientId` — из JWT. `BookingPrice = dailyRate * ceil(duration/24h)`, минимум 1 сутки; `dailyRate = Pricing.Price` для (предмет, текущая точка). Нет `Pricing` → `400 VALIDATION_ERROR` (OQ-10). `status` в ответе вычисляется. | JPA insert `Booking` → триггер `trg_validate_booking` |
| FR-BKG-2 | `GET /bookings/my` | К | P0 | `page,size,status?` → `BookingPage` | Только брони `clientId` из JWT; фильтр по вычисленному `status`; сортировка `start,asc`. | — |
| FR-BKG-3 | `GET /bookings/{id}` | К/С | P0 | — → `Booking` | `404`; `CLIENT` — только своя (`403` иначе); `EMPLOYEE` — только своя точка (`403`), `MANAGER` — без ограничений. | — |
| FR-BKG-4 | `DELETE /bookings/{id}` | К/С | P0 | — → `204` | `404`; права как в FR-BKG-3; `409 BOOKING_CONFLICT`, если `BookingStart <= now` (OQ-10). Удаление + **пересчёт `Inventory.State`** в той же транзакции (§6.3, п.1). | JPA delete + компенсация |
| FR-BKG-5 | `GET /bookings` | С | P0 | `page,size,spotId,dateFrom,dateTo,clientId,status?` → `BookingPage` | Не-`MANAGER` — только своя точка (через `InStock` предмета). `dateFrom/dateTo` — пересечение интервалов: `BookingStart < dateTo+1day` и `BookingEnd > dateFrom`. `status` — по вычисленному значению. | — |

`Booking` DTO: `{id, clientId, clientName, inventoryId, typeName, size, spotId, spotAddress, start, end, price, status}`.

`status` (вычисляется, в БД нет): `UPCOMING` — `start > now`; `ACTIVE` — `start <= now < end`; `FINISHED` — `end <= now`.

### 4.8. Rents

| FR | Метод и путь | Роль | P | Вход → Выход | Валидации и ошибки | Хранимка |
|---|---|---|---|---|---|---|
| FR-RNT-1 | `POST /rents` | С | P0 | `{clientId, inventoryId, spotId, durationHours}` → `201 Rent` | `durationHours ≥ 1` (`400`); `clientId`, `inventoryId`, `spotId` существуют (`404`). Не-`MANAGER`: `spotId` должен совпадать с `principal.spotId` → иначе `403`. `employeeId` — из JWT. Маппинг исключений процедуры: предмет не найден → `404`; не на точке → `409 INVENTORY_NOT_ON_SPOT`; `damaged`/недопустимый `State` → `409 INVENTORY_NOT_AVAILABLE`; бронь другого клиента / `booked` без подходящей брони → `409 BOOKING_CONFLICT`. Ответ: `state=ACTIVE`, `startAt` из БД, `dueAt = startAt + duration`. Если у клиента была подходящая бронь — процедура её удаляет (это часть контракта). | `issue_inventory_for_rent(clientId, inventoryId, employeeId, spotId, INTERVAL)` (версия из `01_migration.sql`) |
| FR-RNT-2 | `GET /rents` | С | P0 | `page,size,spotId,state?,clientId?` → `RentPage` | Не-`MANAGER` — только своя точка. `state` — вычисляемый: `completed → COMPLETED`, `active и now > startAt+duration → OVERDUE`, иначе `ACTIVE`; фильтр применяется к вычисленному значению. Сортировка `startAt,desc`. | — |
| FR-RNT-3 | `GET /rents/my` | К | P0 | `page,size,state?` → `RentPage` | Только аренды `clientId` из JWT. | — |
| FR-RNT-4 | `GET /rents/{id}` | К/С | P0 | — → `Rent` | `404`; `CLIENT` — только своя (`403`); `EMPLOYEE` — только своя точка (`403`). | — |
| FR-RNT-5 | `POST /rents/{id}/return` | С | P0 | `{damaged?, description?}` → `200 ReturnResponse` | `404`; не-`MANAGER` — аренда должна быть на его точке (`403`). `409 RENT_ALREADY_CLOSED`, если аренда уже `completed`. `damaged=true` требует непустой `description` (`400`). `damaged=false` — `description` игнорируется. | `return_inventory_from_rent(rentId, damaged)` |

`ReturnResponse` = `{id, state, inventoryState, repairRequestId}`.

После вызова процедуры сервис перечитывает `Rent.State` и `Inventory.State` (процедура ничего не возвращает).
При `damaged=true` в той же транзакции создаётся `RepairRequest(RepairCenterID=null, InventoryID, Price=0, Status='pending', Description, CreatedAt=now)`; его `id` — в `repairRequestId`; при `damaged=false` — `null`.

### 4.9. Repairs

| FR | Метод и путь | Роль | P | Вход → Выход | Валидации и ошибки | Хранимка |
|---|---|---|---|---|---|---|
| FR-REP-1 | `GET /repair-requests` | С | P0 | `page,size,status?,spotId?` → `RepairRequestPage` | Не-`MANAGER` — только заявки на предметы своей точки (через `InStock`). Сортировка `createdAt,desc`. | — |
| FR-REP-2 | `GET /repair-requests/{id}` | С | P0 | — → `RepairRequest` | `404`; `403` вне своей точки. | — |
| FR-REP-3 | `PATCH /repair-requests/{id}` | М/С | P0 | `{repairCenterId?, price?, status?}` → `RepairRequest` | Частичное обновление, хотя бы одно поле (иначе `400`). `price ≥ 0`. `repairCenterId` существует. `status`: допустимые переходы — `PENDING → IN_PROGRESS`, `PENDING → CANCELLED`, `IN_PROGRESS → CANCELLED`; `COMPLETED` только через `/complete` (`409 REPAIR_INVALID_STATE`). `404`; `403` вне своей точки. `IN_PROGRESS` дополнительно ставит `Inventory.State='in_repair'` (OQ-8). | JPA |
| FR-REP-4 | `POST /repair-requests/{id}/complete` | С | P0 | — → `RepairRequest` | `404`; `403` вне своей точки; `409 REPAIR_INVALID_STATE`, если статус не `PENDING`/`IN_PROGRESS`. Эффект: `Status=COMPLETED`, `CompletedAt=now`, `Inventory.Condition='good'`, `Inventory.State = 'booked'`, если есть будущая бронь (`BookingEnd > now`), иначе `'available'`. | JPA (триггеров нет; логика в сервисе) |

`RepairRequest` DTO: `{id, inventoryId, typeName, size, spotId, repairCenterId, repairCenterAddress, price, status, description, createdAt, completedAt}`.

### 4.10. Transfers

| FR | Метод и путь | Роль | P | Вход → Выход | Валидации и ошибки | Хранимка |
|---|---|---|---|---|---|---|
| FR-TRF-1 | `GET /transfers` | С | P0 | `page,size,status?,senderSpotId?,recipientSpotId?` → `TransferPage` | Не-`MANAGER` — только перевозки, где он отправитель или получатель. Сортировка `id,desc`. | — |
| FR-TRF-2 | `GET /transfers/{id}` | С | P0 | — → `Transfer` (с `items[]`) | `404`; `403`, если не-`MANAGER` не отправитель и не получатель. `items` — `Package ⋈ Inventory ⋈ InventoryType`. | — |
| FR-TRF-3 | `POST /transfers` | М | P0 | `{senderSpotId, recipientSpotId, price, inventoryIds?}` → `201 Transfer` | Точки существуют и различаются (`400`). `price ≥ 0`. Статус `CREATED`. Если `inventoryIds` задан — сразу упаковать (правила FR-TRF-4); при любой ошибке — откат всего запроса. Дубликаты в `inventoryIds` → `400` (в `Package` нет уникальности). | JPA insert `Transfer`; для `inventoryIds` — insert `Package` → `trg_package_add_item` |
| FR-TRF-4 | `POST /transfers/{id}/inventory` | С | P0 | `{inventoryIds[]}` (`minItems=1`) → `200 Transfer` | `404`; не-`MANAGER` — только своя точка-отправитель (`403`); `status != CREATED` → `409 TRANSFER_INVALID_STATE`. Предмет существует (`404`), не входит в другую посылку (`Package`) и числится на точке-отправителе — иначе `409 INVENTORY_NOT_ON_SPOT` (в т.ч. по исключению триггера). Дубликаты в запросе/уже в этой посылке → `400`. | JPA insert `Package` → триггер `trg_package_add_item` |
| FR-TRF-5 | `POST /transfers/{id}/ship` | С | P0 | — → `200 Transfer` | `status = CREATED` → `IN_TRANSIT`; иначе `409 TRANSFER_INVALID_STATE`. Пустая посылка → `409 TRANSFER_INVALID_STATE` (OQ-8). `404`; `403` вне своей точки. | JPA update `Transfer.Status` |
| FR-TRF-6 | `POST /transfers/{id}/deliver` | С | P0 | — → `200 Transfer` | `status = IN_TRANSIT` → `DELIVERED`; иначе `409 TRANSFER_INVALID_STATE`. `404`; не-`MANAGER` — только точка-получатель (`403`). Триггер переносит предметы в `InStock` получателя и ставит `available`. | JPA update `Transfer.Status` → триггер `trg_transfer_status_change` |
| FR-TRF-7 | `DELETE /transfers/{id}/inventory/{inventoryId}` | С | P1 | — → `200 Transfer` | `status = CREATED`; иначе `409 TRANSFER_INVALID_STATE`. `404`, если строки `Package` нет. Эффект: удалить `Package`, вернуть `InStock(senderSpot, inventory)` и `State='available'` (§6.3, п.3). | JPA delete + компенсация |
| FR-TRF-8 | `POST /transfers/{id}/cancel` | М | P1 | — → `200 Transfer` | `status ∈ (CREATED, IN_TRANSIT)`; `DELIVERED/CANCELLED` → `409 TRANSFER_INVALID_STATE`. Эффект: `Status=CANCELLED`, вернуть упакованные предметы в `InStock` отправителя и `State='available'` (§6.3, п.3). Строки `Package` сохраняются как история (OQ-8). | JPA update + компенсация |

`Transfer` DTO: `{id, senderSpotId, senderAddress, recipientSpotId, recipientAddress, price, status, items[]}`;
`TransferItem` = `{inventoryId, typeName, size}`.

### 4.11. Analytics

| FR | Метод и путь | Роль | P | Вход → Выход | Валидации и ошибки | Хранимка |
|---|---|---|---|---|---|---|
| FR-ANL-1 | `GET /analytics/dashboard` | М | P0 | `from?, to?, spotId?` → `Dashboard` | `from/to` — даты; `from <= to` иначе `400`. Дефолты и формулы — OQ-3 (см. §12). `spotId` — фильтр по точке. | JPA/агрегаты (без pl/pgsql) |
| FR-ANL-2 | `GET /analytics/financial` | М | P1 | `from?,to?,spotId?` → `FinancialReport` | строки `rent_income / purchases / repairs`, итоги `income/expenses/profit` | — |
| FR-ANL-3 | `GET /analytics/inventory` | М | P1 | `from?,to?,spotId?,typeId?` → `InventoryReport` | загрузка/износ/поломки по типам и размерам | — |
| FR-ANL-4 | `GET /analytics/reports` | М | P1 | `type (FINANCIAL или INVENTORY), from?,to?,spotId?,typeId?` → `ReportResponse` | `columns[]`, `rows[]`, `totals` | — |
| FR-ANL-5 | `GET /analytics/reports/export` | М | P1 | `type, format (CSV или XLSX), from?,to?,spotId?` → файл `text/csv` / `...spreadsheetml.sheet` | `400` при неизвестном `format` | — |
| FR-ANL-6 | `GET /analytics/forecast` | М | P1 | `from?,to?,spotId?` → `ForecastItem[]` | из `DemandForecast`; `demandLevel` вычисляется | — |
| FR-ANL-7 | `GET /analytics/transfer-advice` | М | P1 | `horizonDays? (1..30, default 3)` → `TransferAdvice[]` | `400` вне диапазона | — |
| FR-ANL-8 | `POST /analytics/forecast/refresh` | М | P2 | — → `204` | пересчёт `DemandForecast` (алгоритм не определён, OQ-3) | — |
| FR-ANL-9 | `GET /analytics/pricing-recommendation` | М | P2 | `spotId, typeId, size?` → `PricingRecommendation` | `404`, если нет данных | — |

### 4.12. Notifications (только сотрудники)

| FR | Метод и путь | Роль | P | Вход → Выход | Валидации и ошибки | Хранимка |
|---|---|---|---|---|---|---|
| FR-NTF-1 | `GET /notifications` | С | P0 | `page,size,unreadOnly?` → `NotificationPage` | Только адресованные текущему сотруднику (`AddressTo.EmployeeID = principal.id`); сортировка `CreatedAt,desc`; `isRead`/`readAt` — из `AddressTo`. | — |
| FR-NTF-2 | `GET /notifications/unread-count` | С | P0 | — → `{count}` | `COUNT(*)` по `AddressTo` c `IsRead=false` для текущего сотрудника. | — |
| FR-NTF-3 | `POST /notifications/{id}/read` | С | P0 | — → `204` | `404`, если для текущего сотрудника нет `AddressTo` с таким `NotificationID`. `IsRead=true`, `ReadAt=now`; повторный вызов — идемпотентно `204` без изменения `ReadAt`. | — |
| FR-NTF-4 | `POST /notifications/read-all` | С | P1 | — → `204` | все непрочитанные адресаты текущего сотрудника | — |
| FR-NTF-5 | `POST /notifications` | М | P1 | `{employeeIds[], message}` → `201 Notification` | `employeeIds` непустой, все существуют (`404`); `message` not blank; создаётся `Notification` + `AddressTo` по каждому получателю | — |

`Notification` DTO: `{id, message, createdAt, isRead, readAt}`.

### 4.13. System

| FR | Метод и путь | Роль | P | Вход → Выход | Примечание |
|---|---|---|---|---|---|---|
| FR-SYS-1 | `GET /health` | П | P2 | — → `{status, version?, timestamp}` | Реализуется тривиально в M1: `status="UP"`, `timestamp=now`; в `/health` допустима проверка соединения с БД (OQ-13) |

---

## 5. Итерация P0: состав

Сверено с колонкой `P` в `API_CONTRACT.md` §4. **P0 = 41 операция**; `GET /health` (P2)
реализуется в M1 как тривиальная проверка, итого в сборке 42 операции.

### 5.1. В scope (P0)

| Область | FR |
|---|---|
| Auth | FR-AUTH-1 … FR-AUTH-5 |
| Employees | FR-EMP-1 |
| Catalog | FR-CAT-1, FR-CAT-2, FR-CAT-6 |
| Availability | FR-AVL-1, FR-AVL-2, FR-AVL-3 |
| Inventory | FR-INV-1 … FR-INV-5 |
| Bookings | FR-BKG-1 … FR-BKG-5 |
| Rents | FR-RNT-1 … FR-RNT-5 |
| Repairs | FR-REP-1 … FR-REP-4 |
| Transfers | FR-TRF-1 … FR-TRF-6 |
| Analytics | FR-ANL-1 |
| Notifications | FR-NTF-1 … FR-NTF-3 |
| System | FR-SYS-1 (P2, тривиально) |

### 5.2. Отложено (P1)

FR-EMP-2 … FR-EMP-6; FR-CAT-3, FR-CAT-4, FR-CAT-5, FR-CAT-7, FR-CAT-8, FR-CAT-9, FR-CAT-10;
FR-INV-6, FR-INV-7, FR-INV-8, FR-INV-9; FR-TRF-7, FR-TRF-8;
FR-ANL-2 … FR-ANL-7; FR-NTF-4, FR-NTF-5.

### 5.3. Отложено (P2)

FR-CLI-1 … FR-CLI-3; FR-CAT-11 … FR-CAT-19; FR-ANL-8, FR-ANL-9; FR-SYS-1 (формально P2).

### 5.4. Правила для отложенных FR

- Код и DTO отложенных операций проектируются только при входе в соответствующую итерацию.
- Пока операция не реализована, соответствующий путь отсутствует (404 от контейнера),
  заглушек с фиктивными ответами быть не должно.
- Сущности/репозитории, нужные только для P1/P2, в P0 не создаются, кроме случаев,
  когда они нужны P0-операциям (например, `RepairRequest` для FR-INV-5/FR-RNT-5).

### 5.5. Явные non-goals итерации

| Не делаем | Причина |
|---|---|
| Уведомления клиентам | Решение команды (`db/README.md`): `Notification`/`AddressTo` — только сотрудники; U019 в части уведомления клиента не реализуется |
| Invite/approval сотрудников (`INVITED`, `PENDING`, `APPROVED`) | В БД только `Email`/`PasswordHash`; админ создаёт сотрудника сразу с паролем |
| Хранение фактического времени возврата (`ReturnedAt`) | Колонки нет; `dueAt`/просрочка выводятся из `StartAt + Duration` |
| Изменение триггеров и функций этапа 2 | Запрещено условием этапа 3; «дырки» закрываются компенсациями в сервисах |
| Переписывание запросов функций/процедур на Java | Запрещено условием этапа 3 |
| Версионирование API, идемпотентные ключи, rate limiting, аудит-лог | В контракте отсутствуют |
| История/чёрный список refresh-токенов, несколько сессий на пользователя | Схема хранит один хэш на пользователя |
| Миграции через Flyway/Liquibase, автосоздание схемы Hibernate | Схема ведётся SQL-скриптами (`ddl-auto: none/validate`) |
| Экспорт в PDF, графические отчёты | В контракте только `CSV`/`XLSX` |
| Frontend (Angular) | Этап 4 |

---

## 6. Обязательные правила уровня хранения

### 6.1. Пять функций/процедур pl/pgsql (использование обязательно)

| pl/pgsql | Сигнатура | Метод обёртки | Endpoint |
|---|---|---|---|
| `get_available_inventory` | `(bigint, bigint, real, timestamp, timestamp, interval default '20 minutes') returns table(inventory_id, condition, booking_percent, spot_price)` | `getAvailableInventory` | FR-AVL-1 |
| `get_available_stock_summary` | `(bigint default null) returns table(spot_id, spot_address, type_id, type_name, inventory_size, available_count)` | `getAvailableStockSummary` | FR-AVL-2 |
| `issue_inventory_for_rent` | `(bigint client, bigint inventory, bigint employee, bigint spot, interval duration)` (версия из `01_migration.sql`, `StartAt`/`CURRENT_TIMESTAMP`) | `issueInventoryForRent` | FR-RNT-1 |
| `return_inventory_from_rent` | `(bigint rent, boolean damaged default false)` | `returnInventoryFromRent` | FR-RNT-5 |
| `register_inventory_purchase` | `(bigint, real, real, real, varchar, bigint default null, real default null, inout bigint inventory_id, inout bigint purchase_id)` | `registerInventoryPurchase` | FR-INV-3 |

Требования:

- **S-1.** Альтернативная реализация этих запросов на Java/JPA **запрещена** (условие этапа 3:
  нельзя замещать функции второго этапа). Обёртка не дублирует SQL-логику и не переписывает
  проверки — она только передаёт параметры и маппит результат.
- **S-2.** Для set-returning функций — native query с явным указанием схемы/`currentSchema`;
  для процедур — `CallableStatement`/`SimpleJdbcCall`.
- **S-3.** После вызова процедуры, не возвращающей значение, сервис получает созданную строку
  в той же транзакции: для `issue_inventory_for_rent` — `SELECT currval(pg_get_serial_sequence('rent','id'))`
  (или эквивалент в обёртке); для `return_inventory_from_rent` — перечитывание `Rent` по `id`.
- **S-4.** Исключения pl/pgsql маппятся в `code` по §3.2 на границе сервиса; текст исключения
  в `detail` не обязан совпадать с русским сообщением функции, но `code` — детерминирован.

### 6.2. Четыре триггера (срабатывают через JPA-записи)

| Триггер | Событие | Кто обязан вызвать | Endpoint |
|---|---|---|---|
| `trg_validate_booking` (`BEFORE INSERT OR UPDATE ON Booking`) | валидация интервала/состояния, `available → booked` | JPA insert `Booking` | FR-BKG-1 |
| `trg_process_writeoff` (`AFTER INSERT ON WriteOff`) | `written_off`, удаление `InStock` и будущих броней | JPA insert `WriteOff` | FR-INV-4 |
| `trg_package_add_item` (`AFTER INSERT ON Package`) | удаление из `InStock` отправителя, `in_transfer` | JPA insert `Package` | FR-TRF-3, FR-TRF-4 |
| `trg_transfer_status_change` (`AFTER UPDATE OF Status ON Transfer`) | при `delivered`: `InStock` получателя, `available` | JPA update `Transfer.Status` | FR-TRF-6 |

Требования:

- **S-5.** Триггеры не отключаются и не обходятся; дублировать их проверки в Java можно только
  для выбора кода ошибки (предпроверка), но не вместо триггера.
- **S-6.** Прямой `UPDATE Inventory/Booking/...` в обход сервиса не допускается: все изменения
  состояния инвентаря выполняются процедурами, триггерами или явными компенсациями (§6.3).

### 6.3. Компенсации на бэкенде (явные правила, т.к. триггеры этапа 2 не меняются)

| № | Правило | Где | FR |
|---|---|---|---|
| 1 | После удаления брони пересчитать `Inventory.State`: если на предмет нет броней с `BookingEnd > CURRENT_TIMESTAMP` и `State NOT IN ('rented','needs_repair','in_repair','in_transfer','written_off')` → `available`; иначе, если остались будущие брони и `State='booked'` — оставить `booked` | `BookingService.cancel`, одна транзакция | FR-BKG-4 |
| 2 | `@Scheduled` (интервал настраиваемый, дефолт 10 минут, OQ-14): снять `booked` с предметов, у которых нет броней с `BookingEnd > CURRENT_TIMESTAMP`; менять только `State='booked'` | периодическая задача | FR-BKG-4 (косвенно) |
| 3 | `TransferService.removeItem` / `cancel`: вернуть предмет в `InStock` точки-отправителя и в `State='available'` | сервис, одна транзакция | FR-TRF-7, FR-TRF-8 |
| 4 | `RentService.return`: при `damaged=true` создать `RepairRequest` (`Price=0`, `Status=pending`) | сервис, одна транзакция | FR-RNT-5 |
| 5 | Для «доступно на выбранные даты» использовать **`get_available_inventory`**, а не `get_available_stock_summary` | `AvailabilityService` | FR-AVL-1, FR-AVL-2 |
| 6 | `RepairRequest.Price = 0` означает «цена ещё не оценена»; `0` не выводится как «бесплатно» (в UI/отчётах — отдельная семантика) | сервисы/мапперы | FR-INV-5, FR-RNT-5, FR-REP-3 |

---

## 7. Нефункциональные требования

| ID | Требование |
|---|---|
| NFR-1 | Runtime: Java 17 (toolchain), Spring Boot 4.2.0, исполняемый jar; запуск на helios; порт `PORT` (default 28190); контекст `/api`. |
| NFR-2 | БД: PostgreSQL 16, одна схема (имя из `DB_SCHEMA`); JDBC URL содержит `currentSchema=<schema>` (или `hikari.connection-init-sql=SET search_path TO <schema>`), иначе native-вызовы функций не найдут объекты. |
| NFR-3 | `spring.jpa.hibernate.ddl-auto` = `none` или `validate`; Hibernate не создаёт и не меняет схему. Миграции — только SQL-скрипты (`00_setup.sql` / `01_migration.sql`). |
| NFR-4 | Access JWT: TTL 900 с (диапазон 15–30 мин), `expiresIn` в ответе = TTL в секундах; claims `sub` = `CLIENT:<id>` или `EMPLOYEE:<id>`, `type`, `role`, `position`, `spotId`, `iat`, `exp`. Подпись — HS256 с секретом из `JWT_SECRET` (OQ-11). |
| NFR-5 | Refresh: opaque-токен ≥ 32 случайных байт (`SecureRandom`, Base64URL); в БД — только SHA-256 hex (64 символа) в `RefreshTokenHash` + `RefreshTokenExpiresAt`; TTL 7 дней; одна активная сессия на пользователя; ротация при каждом refresh. |
| NFR-6 | Пароли: BCrypt (strength 10), поддержка `$2a$`/`$2b$`/`$2y$`; пароли и токены не логируются и не возвращаются нигде, кроме `TokenResponse`. |
| NFR-7 | CORS: разрешён минимум `http://localhost:4200` + значения из `CORS_ALLOWED_ORIGINS` (comma-separated); методы `GET,POST,PUT,PATCH,DELETE,OPTIONS`; заголовки `Authorization`, `Content-Type`; `allowCredentials=false`. |
| NFR-8 | Ошибки: RFC 7807 `application/problem+json`, `instance` = путь запроса без хоста (`/api/...`), `title` — краткий HTTP-смысл, `code` — из §3.2. |
| NFR-9 | Валидация: Bean Validation на DTO + проверки сервиса; `errors[]` содержит путь к полю, включая вложенные (`items[0].size`); сообщения — на русском (OQ-13). |
| NFR-10 | Пагинация: `page` 0-based, `size` default 20 max 100, `totalElements`/`totalPages` — по полному набору с учётом фильтров и ограничений роли/точки. |
| NFR-11 | Производительность: выдача страницы не деградирует с ростом `size` (нет N+1: число SQL-запросов на запрос страницы не зависит от `size`); используются индексы `idx_inventory_type_size_state`, `idx_rent_active_inventory`, `idx_inventory_needs_repair`, `ux_employee_email_lower`, `idx_demandforecast_date_spot`. |
| NFR-12 | Транзакционность: операции записи атомарны (§3.3); параллельные попытки забронировать/выдать один предмет не создают двойных записей (гарантия — триггер + блокировки БД). |
| NFR-13 | Время: источник «сейчас» для бизнес-правил — БД (`CURRENT_TIMESTAMP`), а не часы JVM; в Java — `LocalDateTime`, без таймзон. |
| NFR-14 | Swagger: `springdoc` включён, `/v3/api-docs` и `/swagger-ui/index.html` доступны относительно base URL (`/api/...`); схема соответствует `openapi.yaml`. |
| NFR-15 | Конфигурация: секреты и подключение — только через переменные окружения (`DB_URL`, `DB_USER`, `DB_PASSWORD`, `DB_SCHEMA`, `JWT_SECRET`, `CORS_ALLOWED_ORIGINS`, `PORT`); дефолтов паролей в репозитории нет. |
| NFR-16 | Логирование: без тел паролей/токенов; SQL-логи (`show-sql`) — только в dev-профиле. |
| NFR-17 | Тесты: интеграционные на Testcontainers PostgreSQL 16 (схема накатывается `step_2` + `01_migration.sql`), покрывают все P0 FR; unit-тесты — на маппинг enum и коды ошибок. |

---

## 8. Ограничения данных (DDL + миграция)

### 8.1. Enum: API (UPPERCASE) ↔ БД (lowercase)

| Тип БД | Значения БД | Значения API |
|---|---|---|
| `employee_position_enum` | `manager, cashier, technician` | `MANAGER, CASHIER, TECHNICIAN` |
| `inventory_state_enum` | `available, booked, rented, needs_repair, in_repair, in_transfer, written_off` | `AVAILABLE, BOOKED, RENTED, NEEDS_REPAIR, IN_REPAIR, IN_TRANSFER, WRITTEN_OFF` |
| `inventory_condition_enum` | `good, worn, damaged` | `GOOD, WORN, DAMAGED` |
| `rent_state_enum` | `active, completed, overdue` | `ACTIVE, COMPLETED, OVERDUE` (в БД `overdue` не пишется — вычисляется) |
| `request_status_enum` | `pending, in_progress, completed, cancelled` | `PENDING, IN_PROGRESS, COMPLETED, CANCELLED` |
| `transfer_status_enum` | `created, in_transit, delivered, cancelled` | `CREATED, IN_TRANSIT, DELIVERED, CANCELLED` |
| `writeoff_reason_enum` | `over_worn, broken_beyond_repair, lost, expired` | `OVER_WORN, BROKEN_BEYOND_REPAIR, LOST, EXPIRED` |

Конвертация — на границе слоя (`AttributeConverter`), в JSON — только UPPERCASE.
`booking.status` (`UPCOMING|ACTIVE|FINISHED`, `demandLevel`, `repairAction`) — вычисляемые, в БД отсутствуют.

### 8.2. Существенные ограничения схемы

| Таблица | Ограничение / особенность |
|---|---|
| `Client` | `Email NOT NULL UNIQUE` (**регистрозависимо**); пароль — колонка **`psswrd`** `VARCHAR(255) NOT NULL`; `RefreshTokenHash`/`RefreshTokenExpiresAt` nullable |
| `Employee` | `Name`, `Position`, `RentalSpot` nullable; `Email VARCHAR(150)` nullable + частичный уникальный индекс `LOWER(Email)`; `PasswordHash` nullable; FK `RentalSpot → RentalSpot.ID ON DELETE SET NULL` |
| `Inventory` | `Type NOT NULL` (`RESTRICT`), `Size REAL NOT NULL CHECK (>0)`, `State NOT NULL DEFAULT 'available'`, **`Condition` nullable** (default `good`, без `NOT NULL`), `BookingPercent REAL NOT NULL CHECK (0..100)` |
| `InStock` | PK `(SpotID, InventoryID)`, `SpotID RESTRICT`, `InventoryID CASCADE` |
| `Pricing` | PK `(InventoryID, SpotID)`, `SpotID ON DELETE SET NULL` в составе PK (несогласованность, OQ-9), `Price REAL CHECK (>=0)` |
| `Purchase` | `TypeID NOT NULL RESTRICT`, `Price NOT NULL CHECK (>=0)`, `Source NOT NULL`, `Date DATE NOT NULL DEFAULT CURRENT_DATE` |
| `WriteOff` | `ExploitationDuration INTERVAL`, `Reason` enum, `Date DATE DEFAULT CURRENT_DATE`; `InventoryID SET NULL` |
| `Booking` | `ClientID NOT NULL RESTRICT`; `InventoryID SET NULL`; `BookingStart/BookingEnd NOT NULL`, `CHECK (BookingEnd > BookingStart)`; `BookingPrice NOT NULL CHECK (>=0)` |
| `Rent` | `Duration INTERVAL NOT NULL`; `State NOT NULL DEFAULT 'active'`; `StartAt TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP` (после миграции); `InventoryID`/`EmployeeID` — `SET NULL`; `SpotID NOT NULL RESTRICT` |
| `RepairRequest` | `Price NOT NULL CHECK (>=0)`; `Status NOT NULL DEFAULT 'pending'`; `Description TEXT`, `CreatedAt NOT NULL DEFAULT now`, `CompletedAt` nullable; `InventoryID NOT NULL CASCADE`; `RepairCenterID SET NULL` |
| `Transfer` | `SenderSpotID/RecipientSpotID NOT NULL RESTRICT`, `CHECK (SenderSpotID <> RecipientSpotID)`, `Price NOT NULL CHECK (>=0)`, `Status NOT NULL DEFAULT 'created'`; **нет поля с датой** |
| `Package` | `InventoryID/TransferID NOT NULL CASCADE`; **нет уникальности** `(TransferID, InventoryID)` → дубликаты контролирует сервис |
| `Notification` | `Message TEXT NOT NULL`; `AddressedToEmployees` — legacy-колонка, сервисом не заполняется |
| `AddressTo` | `EmployeeID/NotificationID NOT NULL CASCADE`; `IsRead NOT NULL DEFAULT FALSE`, `ReadAt` nullable |
| `DemandForecast` | PK `(InventoryType, SpotID, Size, ForecastDate)`; `Size` nullable в DDL, но входит в PK; `Amount INT CHECK (>=0)` |

Дополнительно: `Rent.StartAt` — `TIMESTAMP` (без таймзоны), `dueAt = StartAt + Duration` не хранится;
`Rent.ReturnedAt` отсутствует (фактическое время возврата не хранится).

---

## 9. Трассировка FR → use case → pl/pgsql/триггер → endpoint

Use case приведены только там, где они упомянуты в документах-источниках; описания сверх документов не добавляются.

| FR | Use case | pl/pgsql / триггер | Endpoint |
|---|---|---|---|
| FR-AUTH-1 | — | — | `POST /auth/client/register` |
| FR-AUTH-2 | — | — | `POST /auth/login` |
| FR-AUTH-3 | — | — | `POST /auth/refresh` |
| FR-AUTH-4 | — | — | `POST /auth/logout` |
| FR-AUTH-5 | — | — | `GET /auth/me` |
| FR-EMP-1 | U005–U008 (упрощены: без invite) | — | `POST /employees` |
| FR-EMP-2 … FR-EMP-6 | U005–U008 | — | `GET/PATCH/DELETE /employees...` |
| FR-CLI-1 … FR-CLI-3 | — | — | `GET /clients...` |
| FR-CAT-1, FR-CAT-2 | — | — | `GET /spots`, `GET /spots/{id}` |
| FR-CAT-6 | — | — | `GET /inventory-types` |
| FR-CAT-10 | — | — | `GET /repair-centers` |
| FR-AVL-1 | U015 (поиск) | `get_available_inventory` | `GET /spots/{spotId}/availability` |
| FR-AVL-2 | — | `get_available_stock_summary` | `GET /stock-summary` |
| FR-AVL-3 | — | — | `GET /spots/{spotId}/sizes` |
| FR-INV-1, FR-INV-2 | — | — | `GET /inventory`, `GET /inventory/{id}` |
| FR-INV-3 | U014 | `register_inventory_purchase` | `POST /inventory/purchases` |
| FR-INV-4 | U014 | `trg_process_writeoff` | `POST /inventory/{id}/write-off` |
| FR-INV-5 | U009 | — (создание `RepairRequest` в сервисе) | `POST /inventory/{id}/damage` |
| FR-INV-8 | U010 | — | `GET /inventory/attention` |
| FR-INV-9 | U011 | — | `GET /inventory/{id}/repair-recommendation` |
| FR-BKG-1 | U016 | `trg_validate_booking` | `POST /bookings` |
| FR-BKG-2 … FR-BKG-5 | U016 | — | `/bookings...` |
| FR-RNT-1 | U017 | `issue_inventory_for_rent` | `POST /rents` |
| FR-RNT-2 … FR-RNT-4 | — | — | `/rents...` |
| FR-RNT-5 | U018/U019 (уведомление клиента не реализуется) | `return_inventory_from_rent` + `RepairRequest` | `POST /rents/{id}/return` |
| FR-REP-1, FR-REP-2 | U013 | — | `GET /repair-requests...` |
| FR-REP-3 | U012 | — | `PATCH /repair-requests/{id}` |
| FR-REP-4 | U013 | — | `POST /repair-requests/{id}/complete` |
| FR-TRF-1, FR-TRF-2 | — | — | `GET /transfers...` |
| FR-TRF-3 | U002 | `trg_package_add_item` (при `inventoryIds`) | `POST /transfers` |
| FR-TRF-4 | U003 | `trg_package_add_item` | `POST /transfers/{id}/inventory` |
| FR-TRF-5 | U003 | — | `POST /transfers/{id}/ship` |
| FR-TRF-6 | U004 | `trg_transfer_status_change` | `POST /transfers/{id}/deliver` |
| FR-TRF-7, FR-TRF-8 | U003 | — (компенсация в сервисе) | `DELETE .../inventory/{inventoryId}`, `POST .../cancel` |
| FR-ANL-1 | — | — | `GET /analytics/dashboard` |
| FR-ANL-2 … FR-ANL-7 | U021, U022, U000/U024, U001 | — | `/analytics/...` |
| FR-ANL-8 | U024 | — | `POST /analytics/forecast/refresh` |
| FR-ANL-9 | — | — | `GET /analytics/pricing-recommendation` |
| FR-NTF-1 … FR-NTF-5 | — | — | `/notifications...` |
| FR-SYS-1 | — | — | `GET /health` |

---

## 10. Критерии приёмки по областям (P0)

Критерии проверяемы через HTTP; `pl/pgsql`-эффекты проверяются по состоянию БД.

### 10.1. Auth

- **AC-AUTH-1.** Регистрация нового клиента возвращает `201`, `tokenType=Bearer`, `expiresIn=900`,
  `user.type=CLIENT`, `user.role=CLIENT`, `position`/`spotId`/`spotAddress` = `null`; в `Client`
  создана строка с BCrypt-хэшем (не открытый пароль).
- **AC-AUTH-2.** Регистрация с email существующего клиента или сотрудника (в другом регистре)
  возвращает `409 EMAIL_TAKEN`.
- **AC-AUTH-3.** Вход с неверным паролем и вход с несуществующим email дают одинаковый
  `401 INVALID_CREDENTIALS`.
- **AC-AUTH-4.** Вход `cashier@demo.ru`/`Password1!` даёт `role=EMPLOYEE`, `position=CASHIER`,
  `spotId=1`, `spotAddress` точки 1; вход `manager@demo.ru` — `role=MANAGER`.
- **AC-AUTH-5.** `POST /auth/refresh` с действующим refresh возвращает новую пару; старый refresh
  после этого даёт `401 REFRESH_TOKEN_INVALID` (использован один раз).
- **AC-AUTH-6.** `GET /auth/me` без токена/с истёкшим — `401` (`UNAUTHORIZED`/`TOKEN_EXPIRED`);
  с токеном — данные, совпадающие с БД.

### 10.2. Сотрудники и справочники

- **AC-EMP-1.** `POST /employees` от `MANAGER` возвращает `201`; созданный сотрудник может войти
  с указанным паролем; `Position` в БД в lowercase.
- **AC-EMP-2.** `POST /employees` от `EMPLOYEE` → `403`; от `CLIENT` → `403`; без токена → `401`.
- **AC-EMP-3.** Повторный email (в другом регистре) → `409 EMAIL_TAKEN`; `spotId` несуществующей
  точки → `400 VALIDATION_ERROR`.
- **AC-CAT-1.** `GET /spots` и `GET /inventory-types` доступны без токена, возвращают массивы
  без обёртки пагинации; `durabilityDays` соответствует `Durability` (2 года → 730).
- **AC-CAT-2.** `GET /spots/999999` → `404 NOT_FOUND`.

### 10.3. Доступность и остатки

- **AC-AVL-1.** Для демо-данных после seed `GET /spots/1/availability?typeId=1&size=160&start=<now+3d>&end=<now+3d+4h>`
  возвращает предмет `inventoryId=2` с `wearPercent=15.0` и `price=1500.00` (тариф точки 1);
  предмет `inventoryId=1` не возвращается, т.к. его `State='rented'`.
- **AC-AVL-2.** Запрос на интервал, пересекающийся с бронью предмета 2 (±20 мин, бронь на `<now+1d>`),
  не возвращает этот предмет.
- **AC-AVL-3.** `start >= end` → `400 VALIDATION_ERROR`; отсутствие обязательного параметра → `400`.
- **AC-AVL-4.** `GET /stock-summary` без `spotId` возвращает строки по всем точкам; с `spotId` —
  только по точке; `availableCount` не включает `booked`/`rented`/`needs_repair`.
- **AC-AVL-5.** `GET /spots/1/sizes?typeId=1` возвращает возрастающий список размеров предметов
  точки 1; несуществующая точка → `404`.

### 10.4. Инвентарь

- **AC-INV-1.** `GET /inventory` под `cashier` (spotId=1) не возвращает предметы точки 2 даже при
  `spotId=2` в запросе; под `MANAGER` — возвращает.
- **AC-INV-2.** `GET /inventory/{id}` для предмета другой точки под не-менеджером → `403`;
  для несуществующего → `404`.
- **AC-INV-3.** `POST /inventory/purchases` с двумя элементами возвращает два `{inventoryId,purchaseId}`,
  в БД появляются 2 `Inventory` (`state=available`, `condition=good`), 2 `Purchase`, при заданных
  `spotId/rentalPrice` — `InStock` и `Pricing`.
- **AC-INV-4.** `POST /inventory/{id}/write-off` возвращает `204`; в БД `State='written_off'`,
  строки `InStock` удалены, будущие брони удалены (триггер).
- **AC-INV-5.** `POST /inventory/{id}/damage` возвращает `201` с `price=0`, `status=PENDING`,
  `createdAt` заполнен; `Inventory.State='needs_repair'`, `Condition='damaged'`; повторный вызов
  по тому же предмету → `409 REPAIR_INVALID_STATE`.

### 10.5. Брони

- **AC-BKG-1.** Создание брони на свободный предмет возвращает `201`, `status=UPCOMING` (если
  `start > now`), `price = dailyRate * ceil(duration/24h)` (минимум 1 сутки); в БД появилась
  бронь и `Inventory.State='booked'` (если был `available`).
- **AC-BKG-2.** Пересекающаяся бронь на тот же предмет → `409 BOOKING_CONFLICT`; предмет в
  `needs_repair`/`damaged`/`written_off` → `409 INVENTORY_NOT_AVAILABLE`.
- **AC-BKG-3.** `DELETE /bookings/{id}` владельцем возвращает `204`; после удаления единственной
  будущей брони `Inventory.State` становится `available`, при наличии другой будущей брони
  остаётся `booked`.
- **AC-BKG-4.** `GET /bookings/my` возвращает только брони текущего клиента; `GET /bookings/{id}`
  чужой брони под клиентом → `403`.
- **AC-BKG-5.** `DELETE` уже начавшейся брони (`start <= now`) → `409 BOOKING_CONFLICT`.

### 10.6. Аренды

- **AC-RNT-1.** `POST /rents` для свободного предмета возвращает `201`, `state=ACTIVE`,
  `dueAt = startAt + durationHours`; в БД `Rent.State='active'`, `Inventory.State='rented'`.
- **AC-RNT-2.** Выдача с `spotId`, отличным от `spotId` кассира (не менеджер) → `403`;
  предмет не на точке → `409 INVENTORY_NOT_ON_SPOT`; предмет `damaged` → `409 INVENTORY_NOT_AVAILABLE`.
- **AC-RNT-3.** Если у клиента есть подходящая бронь, выдача удаляет её (процедура), бронь
  исчезает из `GET /bookings/my`.
- **AC-RNT-4.** `POST /rents/{id}/return` без повреждения: `state=COMPLETED`,
  `inventoryState` = `booked` при будущей брони иначе `available`, `repairRequestId=null`.
- **AC-RNT-5.** `POST /rents/{id}/return` с `damaged=true`: `inventoryState=NEEDS_REPAIR`,
  создан `RepairRequest` (`price=0`, `status=PENDING`, `description` из запроса), `repairRequestId` не `null`;
  повторный возврат → `409 RENT_ALREADY_CLOSED`.
- **AC-RNT-6.** `GET /rents` возвращает `state=OVERDUE` для аренды с `now > startAt + duration` и
  `state=COMPLETED` для закрытой; фильтр `state` работает по вычисленному значению.

### 10.7. Ремонт

- **AC-REP-1.** `GET /repair-requests` под техником точки 1 не содержит заявок предметов точки 2.
- **AC-REP-2.** `PATCH /repair-requests/{id}` с `price` и `status=IN_PROGRESS` возвращает
  обновлённую заявку; `price` сохраняется; `Inventory.State='in_repair'`.
- **AC-REP-3.** `PATCH` со `status=COMPLETED` → `409 REPAIR_INVALID_STATE`; завершение только
  через `/complete`.
- **AC-REP-4.** `POST /repair-requests/{id}/complete` возвращает `200`, `status=COMPLETED`,
  `completedAt` заполнен; предмет снова `available` (или `booked` при будущей брони),
  `condition='good'`; повторное завершение → `409 REPAIR_INVALID_STATE`.

### 10.8. Перевозки

- **AC-TRF-1.** `POST /transfers` под `MANAGER` возвращает `201`, `status=CREATED`, адреса точек
  заполнены; при `inventoryIds` — предметы в `items`, в БД строки `Package`, предметы
  `in_transfer` и удалены из `InStock` отправителя.
- **AC-TRF-2.** `POST /transfers/{id}/inventory` для предмета не с точки отправителя →
  `409 INVENTORY_NOT_ON_SPOT`; для перевозки не в `CREATED` → `409 TRANSFER_INVALID_STATE`.
- **AC-TRF-3.** `ship` переводит `CREATED → IN_TRANSIT`, повторный — `409`;
  `deliver` из `CREATED` → `409`, из `IN_TRANSIT` → `DELIVERED`, предметы появляются в `InStock`
  получателя со `State='available'` (триггер).
- **AC-TRF-4.** `GET /transfers` под `MANAGER` возвращает все перевозки; под сотрудником —
  только те, где его точка является отправителем или получателем; `GET /transfers/{id}` перевозки,
  где он ни отправитель, ни получатель, → `403` (проверяется на данных с третьей точкой,
  созданной в тесте).

### 10.9. Аналитика и уведомления

- **AC-ANL-1.** `GET /analytics/dashboard` под `MANAGER` возвращает `200` со всеми полями
  `Dashboard`; `profit = revenue - expenses`; `from > to` → `400`; под `EMPLOYEE` → `403`.
- **AC-NTF-1.** `GET /notifications` под `manager@demo.ru` содержит демо-уведомление с `isRead=false`;
  `GET /notifications/unread-count` возвращает `count >= 1`.
- **AC-NTF-2.** `POST /notifications/{id}/read` → `204`, после чего `isRead=true`, `readAt` заполнен,
  счётчик уменьшился на 1; чужое уведомление (другой сотрудник) → `404`.
- **AC-NTF-3.** Уведомления клиенту недоступны: под `CLIENT` все `/notifications*` → `403`.

### 10.10. Система

- **AC-SYS-1.** `GET /health` без токена возвращает `200` и `status="UP"`; `timestamp` в ISO-8601.

---

## 11. Сквозные критерии приёмки

- **AC-CROSS-1.** Все ответы с ошибкой имеют `Content-Type: application/problem+json` и поля
  `type,title,status,detail,instance,code`; для 400 — ещё `errors[]`.
- **AC-CROSS-2.** Все списки с пагинацией возвращают `content,page,size,totalElements,totalPages`;
  `size=101` → `400`.
- **AC-CROSS-3.** Даты в ответах — `yyyy-MM-ddTHH:mm:ss` (без `Z` и смещения), даты без времени — `yyyy-MM-dd`.
- **AC-CROSS-4.** Enum в ответах — UPPERCASE; в БД — lowercase (проверяется SQL).
- **AC-CROSS-5.** CORS preflight `OPTIONS` с `Origin: http://localhost:4200` и
  `Access-Control-Request-Headers: authorization` возвращает разрешающие заголовки.
- **AC-CROSS-6.** Любая операция записи, завершившаяся ошибкой, не оставляет частичных изменений
  (проверка откатом: например, `POST /inventory/purchases` с невалидным вторым элементом не
  создаёт первый).
- **AC-CROSS-7.** `GET /inventory` и `GET /bookings` не выполняют запросов, число которых растёт
  с `size` (проверка счётчиком SQL).

---

## 12. Открытые вопросы / конфликты и допущения

Ниже — всё, что документы-источники не фиксируют. Для каждого пункта указано принятое
**временное** правило (чтобы реализация была возможна) и то, что требуется подтвердить.

| ID | Пробел / конфликт | Временное правило в этом документе |
|---|---|---|
| OQ-1 | `POST /auth/login` ищет сотрудника, затем клиента; в БД нет кросс-табличной уникальности email. Возможна коллизия email клиента и сотрудника. | Сотрудник имеет приоритет; регистрация клиента проверяет занятость email и в `Client`, и в `Employee` (`409`). Требует подтверждения. |
| OQ-2 | Поведение `POST /auth/logout` при refresh, не совпавшем с текущим. | `204` (идемпотентно), хэш не меняется. Альтернатива — `401 REFRESH_TOKEN_INVALID`. |
| OQ-3 | Формулы `GET /analytics/dashboard` и `/analytics/*` не определены; у `Transfer` нет даты, у `Rent` нет цены и `returnedAt`. | Принято: `from` = первый день текущего месяца, `to` = текущая дата; `revenue` = `SUM(Booking.BookingPrice)` по `BookingStart` в периоде; `expenses` = `SUM(Purchase.Price)` + `SUM(RepairRequest.Price WHERE Status=COMPLETED)` за период; `profit = revenue - expenses`; `returnsCount` — аренды с `StartAt+Duration` в периоде; `transfersCount` — все перевозки (нет даты); `utilizationPercent` = 100·`rented`/`всего` по точке. Требует согласования с преподавателем/командой. |
| OQ-4 | `ClientHistory` (`totalSpent`, `reliabilityScore`) не выводится из схемы однозначно (нет цены аренды, нет `returnedAt`). | Отложено до P2; формулы будут зафиксированы отдельно. |
| OQ-5 | `GET /spots/{spotId}/sizes`: единственный `404` в контракте; не сказано, входят ли занятые предметы. | `404` только при отсутствии точки; размеры — по всем предметам точки (любое состояние), пустой массив допустим. |
| OQ-6 | `GET /inventory`: параметр `search`, но у `Inventory` нет текстовых полей. | `search` — ILIKE по `InventoryType.Name`. |
| OQ-7 | `POST /inventory/purchases` в контракте объявляет `409`, но источник конфликта не назван. | `409` отдаётся только при нарушении ограничений БД; все проверки входных данных — `400`. |
| OQ-8 | Не определены: допустимые состояния для списания/фиксации повреждения; переходы статусов ремонта и влияние на `Inventory`; пустая посылка при `ship`; судьба `Package` при отмене. | Списание: запрещено при `rented`, `in_transfer`, `written_off`. Повреждение: запрещено при открытой заявке и при `rented`, `in_transfer`, `written_off`. Ремонт: `PENDING→IN_PROGRESS→COMPLETED` (только через `/complete`) или `→CANCELLED`; `IN_PROGRESS` ставит `in_repair`; завершение — `good` + `available` или `booked`; отмена ремонта не меняет `Inventory`. `ship` при пустой посылке — `409`. При отмене перевозки строки `Package` сохраняются. |
| OQ-9 | `Pricing.SpotID` входит в PK и имеет `ON DELETE SET NULL` — удаление точки с тарифами технически невозможно. | `DELETE /spots/{id}` при наличии `Pricing` → `409`; правило не менять схему этапа 2. |
| OQ-10 | Не определены: запрет брони с `start` в прошлом; запрет отмены начавшейся брони; цена брони при отсутствии `Pricing`. | `start` в прошлом не запрещается; отмена при `start <= now` → `409 BOOKING_CONFLICT`; отсутствие `Pricing` → `400 VALIDATION_ERROR`. |
| OQ-11 | Алгоритм подписи JWT и обработка сотрудников с `Position IS NULL` не зафиксированы. | HS256, секрет `JWT_SECRET`; `Position IS NULL → role EMPLOYEE` без точки (все spot-операции → `403`). |
| OQ-12 | `build.gradle` требует toolchain 17, в окружении JDK 21; отсутствуют зависимости security/springdoc/testcontainers. | Целевая версия — 17; в M1 выровнять toolchain (17 или 21) по решению пользователя, зависимости добавить. |
| OQ-13 | Контракт не содержит кода для 500 и языка сообщений. | Ввести `INTERNAL_ERROR` (500); сообщения валидации — русские, как в примерах контракта. |
| OQ-14 | Интервал `@Scheduled`-задачи снятия `booked` не задан. | 10 минут, значение конфигурируемое (`app.booking.expire-cron` / `fixedDelay`). |
| OQ-15 | `Inventory.Condition` допускает `NULL`, а API требует непустой `condition`; функции этапа 2 сравнивают `Condition <> 'damaged'`, `NULL` при этом отфильтровывается. | Все записи сервиса всегда задают `Condition`; при чтении `NULL` трактуется как `GOOD`; данные с `NULL` в `Condition` требуют отдельной миграции (вне scope). |
| OQ-16 | `Notification.AddressedToEmployees` (legacy) при заполненном `AddressTo` не определён. | Сервис пишет только `AddressTo`; `AddressedToEmployees` остаётся `NULL`. |
| OQ-17 | Клиентские уведомления (U019) отсутствуют по решению команды. | Не реализуются; `POST /rents/{id}/return` уведомлений клиенту не создаёт. |
| OQ-18 | Swagger UI путь указан как `/swagger-ui/index.html`, при этом base URL включает `/api`. | Считать путь относительным base URL: `http://host:28190/api/swagger-ui/index.html`. |
| OQ-19 | Удаление сотрудника: запрет удаления самого себя и последнего менеджера не описаны. | Не проверяется; физическое удаление разрешено любому `MANAGER`. |
| OQ-20 | `GET /bookings`/`GET /rents`: привязка брони к точке не хранится; для фильтра по точке используется текущее размещение (`InStock`). | Фильтр по точке — через `InStock`; для возвращённых/перемещённых предметов это приближение. |

### 12.1. Принятые допущения (сводно)

1. Один активный refresh-токен на пользователя (схема хранит один хэш).
2. Пароль — от 8 до 72 байт (ограничение BCrypt).
3. `page`/`size` валидируются, а не «зажимаются» к границам.
4. Публичные эндпоинты не требуют и не проверяют `Authorization`.
5. `MANAGER` не ограничен точкой; его `spotId` в `/auth/me` — информационный.
6. Все write-операции — в одной транзакции с вызовами pl/pgsql.
7. Время бизнес-правил — `CURRENT_TIMESTAMP` БД.
8. `Rent.overdue` в БД не пишется; `OVERDUE` — вычисляемое значение API.
9. Деньги округляются HALF_UP до 2 знаков на границе API.
10. Ответы содержат `null`-поля явно.
