# Step 3 — backend

Курсовая по информационным системам: ИС проката горнолыжного инвентаря.
Репозиторий: [IS_Course_work](../README.md).

## Что уже готово (артефакты этапа 3)

| Артефакт | Путь | Назначение |
|---|---|---|
| SQL-миграция | [`db/01_migration.sql`](./db/01_migration.sql) | email/пароль сотрудника, refresh-токены, поля `RepairRequest`, `Rent.StartAt`, `DemandForecast`, read-флаги уведомлений |
| Демо-данные | [`db/02_seed.sql`](./db/02_seed.sql) | BCrypt-пароли, прогноз на 3 дня, заявка на ремонт, уведомление |
| Полная установка | [`db/00_setup.sql`](./db/00_setup.sql) | step-2 схема + миграция + seed одной командой |
| Откат/сброс | [`db/03_rollback.sql`](./db/03_rollback.sql), [`db/99_reset.sql`](./db/99_reset.sql) | dev-only |
| Описание БД | [`db/README.md`](./db/README.md) | что изменено, порядок запуска, пароли, ограничения |
| Контракт API | [`docs/API_CONTRACT.md`](./docs/API_CONTRACT.md) | endpoints, роли, DTO, ошибки, Angular-интеграция |
| OpenAPI | [`docs/openapi.yaml`](./docs/openapi.yaml) | 82 операции, 63 пути, машинночитаемый контракт |
| Архитектура | [`docs/ARCHITECTURE.md`](./docs/ARCHITECTURE.md) | слои, пакеты, диаграмма классов, привязка к pl/pgsql |

## Быстрый старт БД

```powershell
$env:DB_SCHEMA="s467742"
psql $env:DB_URL -v ON_ERROR_STOP=1 -f step_3/db/00_setup.sql
```

Если схема второго этапа уже существует:

```powershell
psql $env:DB_URL -v ON_ERROR_STOP=1 -f step_3/db/01_migration.sql
psql $env:DB_URL -v ON_ERROR_STOP=1 -f step_3/db/02_seed.sql
```

Подробности — в [`db/README.md`](./db/README.md).

## Демо-аккаунты

Пароль у всех: `Password1!`.

| Роль | Email |
|---|---|
| Клиент | `client@demo.ru` |
| Клиент | `ivan.i@example.com` |
| Клиент | `anna.s@example.com` |
| Кассир (точка 1) | `cashier@demo.ru` |
| Менеджер/админ (точка 2) | `manager@demo.ru` |
| Техник (точка 1) | `technician@demo.ru` |

## Контракт для Angular

- Base URL: `http://localhost:28190/api`.
- CORS: `http://localhost:4200`.
- OpenAPI: [`docs/openapi.yaml`](./docs/openapi.yaml).
- Mock: `npx @stoplight/prism-cli mock docs/openapi.yaml -p 4010`.
- Генерация клиента:
  ```bash
  npx @openapitools/openapi-generator-cli generate \
    -i docs/openapi.yaml \
    -g typescript-angular \
    -o ../frontend/src/app/api
  ```

Ключевые договорённости: JWT access + opaque refresh, роли
`CLIENT/EMPLOYEE/MANAGER`, пагинация с 0, enum UPPERCASE, даты ISO-8601.
Полный список — в [`docs/API_CONTRACT.md`](./docs/API_CONTRACT.md).

## Что дальше (Java)

1. Добавить зависимости: security, oauth2-resource-server/JWT, springdoc,
   testcontainers.
2. Настроить `currentSchema`/`search_path` для native-запросов.
3. Реализовать entity/repository + `PlpgsqlGateway` для пяти функций/процедур
   второго этапа.
4. Реализовать security, сервисы и контроллеры по контракту.
5. Интеграционные тесты на Testcontainers PostgreSQL 16.
6. Обновить диаграмму классов (Angular вместо Vue) и `report_part_3`.

## Важные ограничения

- `issue_inventory_for_rent` переопределена в миграции: сигнатура и проверки
  те же, изменены только `Date` → `StartAt` и `CURRENT_DATE` →
  `CURRENT_TIMESTAMP` (чтобы сохранять время выдачи).
- Нет уведомлений клиентам.
- Нет invite/approval сотрудников: админ создаёт сотрудника сразу с паролем.
- Нет фактического `returnedAt` у аренды.
- Дырки второго этапа (отмена брони, `booked`-состояния, отмена перевозки)
  закрываются на бэкенде, без изменения согласованных триггеров.
