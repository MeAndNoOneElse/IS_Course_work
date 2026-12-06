# Step 3 — изменения схемы БД

Эта папка содержит **только SQL-артефакты** третьего этапа. Скрипты второго этапа
(`step_2/ddl.sql`, `triggers.sql`, `function_*.sql`, `index.sql`, `dml.sql`) не
переписываются: они остаются историческим артефактом согласованной ER-модели.

## Файлы

| Файл               | Назначение                                                                   |
| ------------------ | ---------------------------------------------------------------------------- |
| `00_setup.sql`     | Полная чистая установка: step-2 схема + миграция + seed (psql)               |
| `01_migration.sql` | Аддитивные изменения схемы для step 3                                        |
| `02_seed.sql`      | Демо-данные: реальные BCrypt-пароли, прогнозы, заявка на ремонт, уведомление |
| `03_rollback.sql`  | Откат `01_migration.sql` (разрушительный, только для dev)                    |
| `99_reset.sql`     | Удаление всех объектов схемы (разрушительный)                                |

## Быстрый старт

### Вариант A. Чистая схема (рекомендуется для локальной разработки)

```bash
export DB_SCHEMA=s467742          # Linux/macOS
# $env:DB_SCHEMA="s467742"        # PowerShell

psql "$DB_URL" -v ON_ERROR_STOP=1 -f step_3/db/00_setup.sql
```

`00_setup.sql` сам выставляет `search_path` из переменной `DB_SCHEMA` и
подключает step-2 скрипты через `\ir`. Если переменная не задана, используется
текущий `search_path`.

### Вариант B. На helios уже есть схема второго этапа

```bash
psql "$DB_URL" -v ON_ERROR_STOP=1 \
  -c "SET search_path TO s467742" \
  -f step_3/db/01_migration.sql

psql "$DB_URL" -v ON_ERROR_STOP=1 \
  -c "SET search_path TO s467742" \
  -f step_3/db/02_seed.sql
```

Важно: `SET search_path` действует только в пределах одного `psql`-сеанса.
Если запускаете файлы по отдельности, добавляйте `SET search_path TO ...;`
в начало каждого файла или используйте `PGOPTIONS='--search_path=s467742'`.

Для Spring Boot одного `hibernate.default_schema` недостаточно: native-запросы
и `JdbcTemplate` (через которые вызываются pl/pgsql-функции) используют
`search_path` соединения. Поэтому в JDBC URL нужен `currentSchema`, например:

```yaml
spring:
  datasource:
    url: jdbc:postgresql://host:5432/db?currentSchema=s467742
```

или Hikari:

```yaml
spring:
  datasource:
    hikari:
      connection-init-sql: SET search_path TO s467742
```

### Полный сброс

```bash
psql "$DB_URL" -v ON_ERROR_STOP=1 -f step_3/db/99_reset.sql
psql "$DB_URL" -v ON_ERROR_STOP=1 -f step_3/db/00_setup.sql
```

## Что именно изменено

| Таблица | Изменение | Зачем |
|---|---|---|
| `Employee` | `Email VARCHAR(150)`, `PasswordHash VARCHAR(255)`, уникальный индекс `LOWER(Email)` | Вход сотрудника по email/паролю. Пароль — BCrypt |
| `Client` | `RefreshTokenHash VARCHAR(64)`, `RefreshTokenExpiresAt TIMESTAMP` | Refresh-сессии клиента |
| `Employee` | `RefreshTokenHash VARCHAR(64)`, `RefreshTokenExpiresAt TIMESTAMP` | Refresh-сессии сотрудника |
| `RepairRequest` | `Description TEXT`, `CreatedAt TIMESTAMP`, `CompletedAt TIMESTAMP` | U009: описание повреждения; U013: жизненный цикл ремонта |
| `Rent` | `Date DATE` → `StartAt TIMESTAMP` (`startat`) | Точное время выдачи; `dueAt = StartAt + Duration`, просрочка вычисляется |
| `DemandForecast` | `ForecastDate DATE`, PK `(InventoryType, SpotID, Size, ForecastDate)` | Прогноз на 3 дня по каждому размеру |
| `Notification` | `CreatedAt TIMESTAMP` | Сортировка уведомлений |
| `AddressTo` | `IsRead BOOLEAN`, `ReadAt TIMESTAMP` | Счётчик непрочитанных и отметка «прочитано» |

Новые индексы:

- `ux_employee_email_lower` — регистронезависимая уникальность email сотрудника;
- `idx_demandforecast_date_spot` — выборка прогноза по дате и точке.

### Совместимость с `issue_inventory_for_rent`

После переименования `Rent.Date` → `Rent.StartAt` процедура второго этапа
`issue_inventory_for_rent` ссылалась бы на несуществующую колонку. Поэтому
`01_migration.sql` переопределяет её через `CREATE OR REPLACE PROCEDURE`:

- сигнатура и все проверки остаются **точно такими же**;
- меняются только имя колонки (`Date` → `StartAt`) и значение
  (`CURRENT_DATE` → `CURRENT_TIMESTAMP`), чтобы сохранять время выдачи.

Так storage layer продолжает вызывать процедуру второго этапа, а не
переписывает выдачу аренды на Java. `03_rollback.sql` возвращает исходную
версию процедуры с `Date`/`CURRENT_DATE`.

## Про пароли в `step_2/dml.sql`

В `dml.sql` стоят строки `'hashed_pass_1'` и `'hashed_pass_2'`. Это **не BCrypt**,
а просто заглушки: с ними `BCryptPasswordEncoder.matches(...)` всегда вернёт
`false`, и демо-вход не заработает.

`02_seed.sql` заменяет их настоящими BCrypt-хэшами. Для всех демо-аккаунтов
пароль одинаковый:

```text
Password1!
```

BCrypt-хэш:

```text
$2b$10$qNv31XzN47Xqsq3KXR3K6.JMnwmJfT2oopFjfJ8BkrY662QthtNnK
```

Spring Security `BCryptPasswordEncoder` поддерживает префиксы `$2a$`, `$2b$`,
`$2y$`, поэтому этот хэш подходит без перекодирования.

Демо-аккаунты после seed:

| Роль | Email | Пароль |
|---|---|---|
| Клиент | `client@demo.ru` | `Password1!` |
| Клиент | `ivan.i@example.com` | `Password1!` |
| Клиент | `anna.s@example.com` | `Password1!` |
| Кассир (точка 1) | `cashier@demo.ru` | `Password1!` |
| Менеджер/админ (точка 2) | `manager@demo.ru` | `Password1!` |
| Техник (точка 1) | `technician@demo.ru` | `Password1!` |

Если нужен другой пароль, сгенерируйте BCrypt-хэш, например через
`BCryptPasswordEncoder` в тесте/консоли, и замените значение в `02_seed.sql`.

## Чего сознательно нет

- **Нет статусов/приглашений сотрудника** (`INVITED`, `PENDING`, `APPROVED` и т.п.).
  В БД добавлены только `Email` и `PasswordHash`. Значит, сценарии U005–U008
  упрощаются: администратор создаёт сотрудника сразу с email и паролем.
  Если понадобится полноценный invite-flow, это отдельная миграция и отдельная
  таблица/поля.
- **Нет уведомлений клиентам.** `Notification`/`AddressTo` остаются
  сотрудниковскими. U019 в части «уведомить клиента» не реализуется.
- **Нет БД-триггеров на удаление брони и «протухание» `booked`.** По решению
  команды эти дырки второго этапа закрываются на бэкенде, чтобы не менять
  согласованные триггеры/функции. См. следующий раздел.
- **Нет `ReturnedAt` в `Rent`.** Фактическое время возврата не хранится.
  `dueAt` и просрочка выводятся из `StartAt + Duration` и `State`.
  Если для отчётов понадобится точное время возврата, добавим отдельной
  миграцией.

## Что бэкенд обязан делать сам (дырки второго этапа)

1. **Отмена брони.** После `DELETE FROM Booking` пересчитать состояние
   инвентаря: если на предмет нет будущих броней и он не `rented`/`needs_repair`/
   `in_repair`/`in_transfer`/`written_off`, вернуть `available`, иначе `booked`.
   Это делает `BookingService` в одной транзакции.
2. **Просроченные брони.** Периодическая задача (`@Scheduled`) должна снимать
   `booked` с предметов, у которых не осталось активных/будущих броней.
   В БД для этого ничего не добавляем.
3. **`get_available_stock_summary`** считает только `state='available'`.
   Для витрины «доступно на выбранные даты» использовать
   `get_available_inventory`, а не эту функцию.
4. **Отмена перевозки.** Если предметы уже упакованы (`Package`), сервис
   возвращает их в `InStock` точки-отправителя и в состояние `available`,
   потому что триггер второго этапа обрабатывает только вставку в `Package`
   и перевод в `delivered`.
5. **Повреждение при возврате.** `return_inventory_from_rent(..., true)`
   ставит `needs_repair/damaged`, но не создаёт `RepairRequest`. Сервис
   создаёт заявку с описанием в той же транзакции.
6. **`RepairRequest.Price`** остаётся `NOT NULL`. При фиксации повреждения
   сервис пишет `0` («цена ещё не оценена»), затем менеджер обновляет её
   через `PATCH /repair-requests/{id}`.

## Проверка после миграции

```sql
-- StartAt должен быть timestamp
SELECT column_name, data_type
FROM information_schema.columns
WHERE table_schema = current_schema()
  AND table_name = 'rent'
ORDER BY ordinal_position;

-- Email/PasswordHash у сотрудников
SELECT column_name, data_type
FROM information_schema.columns
WHERE table_schema = current_schema()
  AND table_name = 'employee'
ORDER BY ordinal_position;

-- Новый PK прогноза
SELECT conname, pg_get_constraintdef(oid)
FROM pg_constraint
WHERE conrelid = 'demandforecast'::regclass;

-- Демо-аккаунты
SELECT Name, Email, Position FROM Employee WHERE Email IS NOT NULL;
SELECT Name, Email FROM Client;
```

## Откат

`03_rollback.sql` возвращает схему к состоянию второго этапа, но:

- `DemandForecast` сворачивает историю до одной строки на `(InventoryType, SpotID)`;
- `Rent.StartAt` обрезается до `DATE`;
- email/пароли сотрудников и refresh-токены удаляются.

Запускать только на локальной БД.
