# API contract — step 3

Контракт для Angular-фронта и бэкенда. Машиночитаемая версия —
[`openapi.yaml`](./openapi.yaml). Этот документ — человекочитаемое описание
тех же договорённостей.

## 1. База и окружение

| Параметр | Значение |
|---|---|
| Base URL (local) | `http://localhost:28190/api` |
| Base URL (helios) | `http://<helios-host>:28190/api` |
| Angular dev server | `http://localhost:4200` |
| Swagger UI | `/swagger-ui/index.html` |
| OpenAPI JSON | `/v3/api-docs` |
| Content type | `application/json`, ошибки — `application/problem+json` |
| Версионирование | нет, префикс `/api` |

CORS на бэкенде должен разрешать минимум:

```text
http://localhost:4200
```

Прод-домен добавляется через переменную окружения `CORS_ALLOWED_ORIGINS`.

## 2. Аутентификация и роли

- Access token — JWT, передаётся в `Authorization: Bearer <accessToken>`.
- Refresh token — opaque-строка, хранится на клиенте; в БД лежит только её
  SHA-256.
- Время жизни: access ~15–30 минут, refresh ~7 дней.
- Пароли — BCrypt.
- `POST /auth/login` ищет сотрудника по email, затем клиента. В демо-данных
  email не пересекаются между `Employee` и `Client`; для продакшена нужно
  отдельное правило или отдельный тип входа.

Роли:

| Роль | Кто это | Доступ |
|---|---|---|
| `CLIENT` | клиент | свои брони/аренды, поиск, создание брони |
| `EMPLOYEE` | кассир/техник | операции своей точки: выдача, возврат, ремонт, перевозки, уведомления |
| `MANAGER` | manager, он же администратор | всё, включая все точки, справочники, закупки, списание, отчёты |

`MANAGER` также обладает правами `EMPLOYEE`. Остальные сотрудники ограничены
точкой `spotId` из токена.

### Login / refresh flow для Angular

1. `POST /auth/login` → сохранить `accessToken` (в памяти) и `refreshToken`.
2. `HttpInterceptor` добавляет `Authorization` к каждому запросу.
3. При `401` с `code = TOKEN_EXPIRED` — один раз вызвать `POST /auth/refresh`,
   повторить исходный запрос, обновить токены.
4. Если refresh тоже вернул `401` — очистить токены и уйти на `/login`.
5. При параллельных 401 использовать очередь/`shareReplay`, чтобы не делать
   несколько refresh одновременно.

## 3. Общие правила

- Пагинация: `page` с `0`, `size` по умолчанию `20`, максимум `100`.
  Ответ:
  ```json
  {
    "content": [],
    "page": 0,
    "size": 20,
    "totalElements": 0,
    "totalPages": 0
  }
  ```
- Даты и время — ISO-8601 без таймзоны: `2026-12-10T10:00:00`.
  Дата — `2026-12-10`.
- Деньги — JSON number, 2 знака.
- Enum — UPPERCASE: `AVAILABLE`, `NEEDS_REPAIR`, `IN_TRANSIT`.
- ID — JSON number (BIGSERIAL, безопасно для JS).
- Ошибки — RFC 7807 + `code`:
  ```json
  {
    "type": "about:blank",
    "title": "Conflict",
    "status": 409,
    "detail": "Инвентарь уже забронирован на выбранный интервал",
    "instance": "/api/bookings",
    "code": "BOOKING_CONFLICT",
    "errors": []
  }
  ```
- `errors` — массив `{ "field": "...", "message": "..." }` для 400.

Коды ошибок:

```text
VALIDATION_ERROR
INVALID_CREDENTIALS
TOKEN_EXPIRED
REFRESH_TOKEN_INVALID
UNAUTHORIZED
FORBIDDEN
NOT_FOUND
EMAIL_TAKEN
BOOKING_CONFLICT
INVENTORY_NOT_AVAILABLE
INVENTORY_NOT_ON_SPOT
RENT_ALREADY_CLOSED
TRANSFER_INVALID_STATE
REPAIR_INVALID_STATE
```

## 4. Полный набор endpoints

Роли: **П** — публично, **К** — клиент, **С** — сотрудник, **М** — manager.
Приоритет: **P0** — демо/основные прецеденты, **P1** — полный объём, **P2** — вспомогательное.

### Auth

| Метод | Путь | Роль | Назначение | P |
|---|---|---|---|---|
| POST | `/auth/client/register` | П | регистрация клиента | P0 |
| POST | `/auth/login` | П | вход клиента/сотрудника | P0 |
| POST | `/auth/refresh` | П | обновление пары токенов | P0 |
| POST | `/auth/logout` | auth | отзыв refresh | P0 |
| GET | `/auth/me` | auth | текущий пользователь | P0 |

### Сотрудники

| Метод | Путь | Роль | Назначение | P |
|---|---|---|---|---|
| GET | `/employees` | М | список, фильтры `position`, `spotId`, `search` | P1 |
| POST | `/employees` | М | создать сотрудника с email/паролем | P0 |
| GET | `/employees/{id}` | М | карточка | P1 |
| PATCH | `/employees/{id}` | М | имя, email, должность, точка | P1 |
| DELETE | `/employees/{id}` | М | удалить сотрудника | P1 |
| POST | `/employees/{id}/reset-password` | М | задать новый пароль | P1 |

> Приглашения/статусы (`INVITED`, `PENDING`, `APPROVED`) в этой итерации не
> реализуются: в БД добавлены только `Email` и `PasswordHash`. Админ создаёт
> сотрудника сразу с паролем.

### Клиенты

| Метод | Путь | Роль | Назначение | P |
|---|---|---|---|---|
| GET | `/clients` | М | поиск клиентов | P2 |
| GET | `/clients/{id}` | М | карточка | P2 |
| GET | `/clients/{id}/history` | М | аренды, поломки, надёжность | P2 |

### Справочники

| Метод | Путь | Роль | Назначение | P |
|---|---|---|---|---|
| GET | `/spots` | П | точки проката | P0 |
| GET | `/spots/{id}` | П | точка | P0 |
| POST | `/spots` | М | создать точку | P1 |
| PATCH | `/spots/{id}` | М | изменить точку | P1 |
| DELETE | `/spots/{id}` | М | удалить точку | P1 |
| GET | `/inventory-types` | П | типы инвентаря | P0 |
| POST | `/inventory-types` | М | создать тип | P1 |
| PATCH | `/inventory-types/{id}` | М | изменить тип | P1 |
| DELETE | `/inventory-types/{id}` | М | удалить тип | P1 |
| GET | `/repair-centers` | С | пункты ремонта | P1 |
| POST | `/repair-centers` | М | создать пункт | P2 |
| PATCH | `/repair-centers/{id}` | М | изменить пункт | P2 |
| DELETE | `/repair-centers/{id}` | М | удалить пункт | P2 |
| GET | `/opponents` | М | конкуренты | P2 |
| POST | `/opponents` | М | создать конкурента | P2 |
| PATCH | `/opponents/{id}` | М | изменить конкурента | P2 |
| DELETE | `/opponents/{id}` | М | удалить конкурента | P2 |
| GET | `/opponents/{id}/prices` | М | цены конкурента | P2 |
| PUT | `/opponents/{id}/prices` | М | заменить список цен | P2 |

### Доступность и остатки

| Метод | Путь | Роль | Назначение | P |
|---|---|---|---|---|
| GET | `/spots/{spotId}/availability` | П | `get_available_inventory`, поиск U015 | P0 |
| GET | `/stock-summary` | П | `get_available_stock_summary`; `spotId` опционален | P0 |
| GET | `/spots/{spotId}/sizes` | П | доступные размеры по типу | P0 |

Параметры `availability`:

```text
typeId  integer  required
size    number   required
start   date-time required
end     date-time required
```

### Инвентарь

| Метод | Путь | Роль | Назначение | P |
|---|---|---|---|---|
| GET | `/inventory` | С | список с фильтрами | P0 |
| GET | `/inventory/{id}` | С | карточка | P0 |
| GET | `/inventory/{id}/history` | С | покупки, аренды, ремонты, списание | P1 |
| POST | `/inventory/purchases` | М | `register_inventory_purchase`, bulk (U014) | P0 |
| POST | `/inventory/{id}/write-off` | М | списание, триггер `WriteOff` (U014) | P0 |
| PUT | `/inventory/{id}/pricing` | М | тариф на точке | P1 |
| POST | `/inventory/{id}/damage` | С | фиксация повреждения + `RepairRequest` (U009) | P0 |
| GET | `/inventory/{id}/repair-recommendation` | М | ремонт/списание/отложить (U011) | P1 |
| GET | `/inventory/attention` | М | позиции, требующие внимания (U010) | P1 |

Фильтры `GET /inventory`: `spotId`, `typeId`, `itemSize`, `state`, `condition`,
`search`. Параметр `size` зарезервирован под размер страницы, поэтому размер
предмета называется `itemSize`.

### Брони

| Метод | Путь | Роль | Назначение | P |
|---|---|---|---|---|
| POST | `/bookings` | К | создать бронь (U016) | P0 |
| GET | `/bookings/my` | К | мои брони | P0 |
| GET | `/bookings/{id}` | К/С | детали | P0 |
| DELETE | `/bookings/{id}` | К/С | отмена | P0 |
| GET | `/bookings` | С | список по точке/датам/клиенту | P0 |

`status` брони вычисляется на бэкенде: `UPCOMING | ACTIVE | FINISHED`.
В БД статуса нет.

### Аренда

| Метод | Путь | Роль | Назначение | P |
|---|---|---|---|---|
| POST | `/rents` | С | выдача, `issue_inventory_for_rent` (U017) | P0 |
| GET | `/rents` | С | список по точке/статусу | P0 |
| GET | `/rents/my` | К | мои аренды | P0 |
| GET | `/rents/{id}` | К/С | детали | P0 |
| POST | `/rents/{id}/return` | С | возврат, `return_inventory_from_rent` (U018/U019) | P0 |

`dueAt` не хранится: `dueAt = startAt + durationHours`.
`state`: `ACTIVE | COMPLETED | OVERDUE`.

### Ремонт

| Метод | Путь | Роль | Назначение | P |
|---|---|---|---|---|
| GET | `/repair-requests` | С | список заявок | P0 |
| GET | `/repair-requests/{id}` | С | детали | P0 |
| PATCH | `/repair-requests/{id}` | М/С | центр, цена, статус (U012) | P0 |
| POST | `/repair-requests/{id}/complete` | С | завершить ремонт (U013) | P0 |

`RepairRequest.Price` в БД `NOT NULL`; при фиксации повреждения пишется `0`
(«ещё не оценено»), затем менеджер обновляет цену.

### Перевозки

| Метод | Путь | Роль | Назначение | P |
|---|---|---|---|---|
| GET | `/transfers` | С | список | P0 |
| GET | `/transfers/{id}` | С | детали + состав посылки | P0 |
| POST | `/transfers` | М | создать перевозку (U002) | P0 |
| POST | `/transfers/{id}/inventory` | С | упаковать предметы (U003) | P0 |
| DELETE | `/transfers/{id}/inventory/{inventoryId}` | С | убрать из посылки | P1 |
| POST | `/transfers/{id}/ship` | С | отправить (U003) | P0 |
| POST | `/transfers/{id}/deliver` | С | принять (U004) | P0 |
| POST | `/transfers/{id}/cancel` | М | отменить и вернуть инвентарь | P1 |

### Аналитика и отчёты

| Метод | Путь | Роль | Назначение | P |
|---|---|---|---|---|
| GET | `/analytics/dashboard` | М | KPI | P0 |
| GET | `/analytics/financial` | М | финансовая сводка | P1 |
| GET | `/analytics/inventory` | М | загрузка/износ/поломки | P1 |
| GET | `/analytics/reports` | М | отчёт U021 | P1 |
| GET | `/analytics/reports/export` | М | экспорт U022 (`CSV`, `XLSX`) | P1 |
| GET | `/analytics/forecast` | М | прогноз U000/U024 | P1 |
| POST | `/analytics/forecast/refresh` | М | пересчитать прогноз | P2 |
| GET | `/analytics/transfer-advice` | М | рекомендация перевозки U001 | P1 |
| GET | `/analytics/pricing-recommendation` | М | рекомендация цены | P2 |

### Уведомления (только сотрудники)

| Метод | Путь | Роль | Назначение | P |
|---|---|---|---|---|
| GET | `/notifications` | С | мои уведомления, `unreadOnly` | P0 |
| GET | `/notifications/unread-count` | С | счётчик | P0 |
| POST | `/notifications/{id}/read` | С | отметить прочитанным | P0 |
| POST | `/notifications/read-all` | С | отметить все | P1 |
| POST | `/notifications` | М | создать уведомление сотрудникам | P1 |

### Служебное

| Метод | Путь | Роль | Назначение | P |
|---|---|---|---|---|
| GET | `/health` | П | health-check | P2 |

## 5. Ключевые DTO

### Login

```json
POST /auth/login
{ "email": "client@demo.ru", "password": "Password1!" }
```

```json
200 OK
{
  "accessToken": "eyJ...",
  "refreshToken": "opaque-random-string",
  "tokenType": "Bearer",
  "expiresIn": 900,
  "user": {
    "id": 1,
    "type": "CLIENT",
    "name": "Демо Клиент",
    "email": "client@demo.ru",
    "role": "CLIENT",
    "position": null,
    "spotId": null,
    "spotAddress": null
  }
}
```

`type`: `CLIENT | EMPLOYEE`.
`role`: `CLIENT | EMPLOYEE | MANAGER`.
`position`: `MANAGER | CASHIER | TECHNICIAN | null`.

### Создание сотрудника

```json
POST /employees
{
  "name": "Иван Петров",
  "email": "ivan.petrov@demo.ru",
  "password": "Password1!",
  "position": "CASHIER",
  "spotId": 1
}
```

### Доступность

```json
GET /spots/1/availability?typeId=1&size=155&start=2026-12-10T10:00:00&end=2026-12-10T18:00:00
```

```json
200 OK
[
  {
    "inventoryId": 1,
    "condition": "GOOD",
    "wearPercent": 10.0,
    "price": 1500.0,
    "typeName": "Сноуборд жесткий",
    "size": 155.0
  }
]
```

`wearPercent` — это `BookingPercent` из БД (в отчёте 2 этапа — «износ»).

### Бронь

```json
POST /bookings
{ "inventoryId": 1, "start": "2026-12-10T10:00:00", "end": "2026-12-10T18:00:00" }
```

```json
201 Created
{
  "id": 10,
  "clientId": 1,
  "clientName": "Демо Клиент",
  "inventoryId": 1,
  "typeName": "Сноуборд жесткий",
  "size": 155.0,
  "spotId": 1,
  "spotAddress": "ул. Горная, 15 (Курорт Альфа)",
  "start": "2026-12-10T10:00:00",
  "end": "2026-12-10T18:00:00",
  "price": 1500.0,
  "status": "UPCOMING"
}
```

Правило цены: `price = dailyRate * ceil(durationHours / 24)`, минимум 1 сутки.
`Pricing.Price` — суточный тариф.

### Аренда

```json
POST /rents
{
  "clientId": 1,
  "inventoryId": 1,
  "spotId": 1,
  "durationHours": 4
}
```

```json
201 Created
{
  "id": 8,
  "clientId": 1,
  "clientName": "Демо Клиент",
  "inventoryId": 1,
  "typeName": "Сноуборд жесткий",
  "size": 155.0,
  "employeeId": 2,
  "employeeName": "Демо Кассир",
  "spotId": 1,
  "spotAddress": "ул. Горная, 15 (Курорт Альфа)",
  "durationHours": 4,
  "state": "ACTIVE",
  "startAt": "2026-12-10T10:05:00",
  "dueAt": "2026-12-10T14:05:00",
  "price": null
}
```

### Возврат

```json
POST /rents/8/return
{ "damaged": true, "description": "Трещина на канте", "earlyReturn": true }
```

```json
200 OK
{
  "id": 8,
  "state": "COMPLETED",
  "inventoryState": "NEEDS_REPAIR",
  "repairRequestId": 4,
  "paidPrice": 750.00
}
```

При `damaged=true` сервис создаёт `RepairRequest` с `price=0`,
`status=PENDING`.

fixes #16: необязательный флаг `earlyReturn` (досрочный возврат) пересчитывает
сумму аренды пропорционально фактическому времени — тариф точки за час ×
фактические часы (округление вверх, но не менее 1 часа и не больше полной
стоимости). Без флага фиксируется полная плановая сумма. Сумма возвращается
в `paidPrice` и сохраняется в аренде (`RentResponse.price`); выручка дашборда
включает закрытые аренды (fixes #5: «сколько денег по точке заработано»).

### Закупка

```json
POST /inventory/purchases
{
  "items": [
    {
      "typeId": 1,
      "size": 155.0,
      "bookingPercent": 10.0,
      "purchasePrice": 25000.0,
      "source": "SportShop",
      "spotId": 1,
      "rentalPrice": 1500.0
    }
  ]
}
```

```json
201 Created
{ "items": [ { "inventoryId": 21, "purchaseId": 7 } ] }
```

### Списание

```json
POST /inventory/4/write-off
{ "reason": "BROKEN_BEYOND_REPAIR", "exploitationDays": 400 }
```

`reason`: `OVER_WORN | BROKEN_BEYOND_REPAIR | LOST | EXPIRED`.

### Повреждение

```json
POST /inventory/4/damage
{
  "description": "Трещина на канте",
  "repairCenterId": 1
}
```

```json
201 Created
{
  "id": 4,
  "inventoryId": 4,
  "repairCenterId": 1,
  "price": 0.0,
  "status": "PENDING",
  "description": "Трещина на канте",
  "createdAt": "2026-12-10T10:00:00",
  "completedAt": null
}
```

### Заявка на ремонт

```json
PATCH /repair-requests/4
{
  "repairCenterId": 1,
  "price": 3000.0,
  "status": "IN_PROGRESS"
}
```

```json
POST /repair-requests/4/complete
```

```json
200 OK
{
  "id": 4,
  "inventoryId": 4,
  "status": "COMPLETED",
  "price": 3000.0,
  "description": "Трещина на канте",
  "createdAt": "2026-12-10T10:00:00",
  "completedAt": "2026-12-12T18:00:00"
}
```

### Перевозка

```json
POST /transfers
{
  "senderSpotId": 1,
  "recipientSpotId": 2,
  "price": 5000.0,
  "inventoryIds": [1, 2]
}
```

```json
201 Created
{
  "id": 3,
  "senderSpotId": 1,
  "senderAddress": "ул. Горная, 15 (Курорт Альфа)",
  "recipientSpotId": 2,
  "recipientAddress": "ул. Снежная, 42 (Курорт Бета)",
  "price": 5000.0,
  "status": "CREATED",
  "items": [
    { "inventoryId": 1, "typeName": "Сноуборд жесткий", "size": 155.0 }
  ]
}
```

Статусы: `CREATED → IN_TRANSIT → DELIVERED`, либо `CANCELLED`.

### Уведомление

```json
GET /notifications?unreadOnly=true&page=0&size=20
```

```json
200 OK
{
  "content": [
    {
      "id": 1,
      "message": "Проверьте заявку на ремонт инвентаря #4",
      "createdAt": "2026-12-10T10:00:00",
      "isRead": false,
      "readAt": null
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

### Отчёт

```json
GET /analytics/reports?type=FINANCIAL&from=2026-12-01&to=2026-12-31&spotId=1
```

```json
200 OK
{
  "type": "FINANCIAL",
  "from": "2026-12-01",
  "to": "2026-12-31",
  "spotId": 1,
  "generatedAt": "2026-12-31T23:59:00",
  "columns": ["category", "amount"],
  "rows": [
    { "category": "rent_income", "amount": 125000.0 },
    { "category": "purchases", "amount": 80000.0 },
    { "category": "repairs", "amount": 15000.0 }
  ],
  "totals": { "income": 125000.0, "expenses": 95000.0, "profit": 30000.0 }
}
```

## 6. Соответствие pl/pgsql и endpoint

| pl/pgsql | Endpoint |
|---|---|
| `get_available_inventory` | `GET /spots/{spotId}/availability` |
| `get_available_stock_summary` | `GET /stock-summary` |
| `issue_inventory_for_rent` | `POST /rents` |
| `return_inventory_from_rent` | `POST /rents/{id}/return` |
| `register_inventory_purchase` | `POST /inventory/purchases` |
| `trg_validate_booking` | `POST /bookings` |
| `trg_process_writeoff` | `POST /inventory/{id}/write-off` |
| `trg_package_add_item` | `POST /transfers/{id}/inventory` |
| `trg_transfer_status_change` | `POST /transfers/{id}/deliver` |

Бэкенд не должен заменять эти вызовы альтернативными JPA-запросами.

## 7. Что бэкенд делает вместо БД

Эти правила — следствие того, что триггеры второго этапа не меняются:

- при отмене брони пересчитать `Inventory.State`;
- периодически снимать `booked` с предметов без будущих броней;
- при отмене перевозки вернуть упакованные предметы на точку-отправителя;
- при возврате с повреждением создать `RepairRequest`;
- для «доступно на даты» использовать `get_available_inventory`, а не
  `get_available_stock_summary`.

## 8. Ограничения текущей итерации

- Нет уведомлений клиентам.
- Нет приглашений/согласования сотрудников: админ создаёт сотрудника сразу.
- Удаление сотрудника физическое; в истории аренд `EmployeeID` станет `NULL`
  (`ON DELETE SET NULL`).
- Нет фактического `returnedAt` в аренде; есть только `startAt + duration` и
  `state`.
- `RepairRequest.Price = 0` означает «цена ещё не оценена».
- `Notification`/`AddressTo` — только для сотрудников.

## 9. Angular: как подключиться

1. `environment.apiBaseUrl = 'http://localhost:28190/api'`.
2. Сгенерировать клиент:
   ```bash
   npx @openapitools/openapi-generator-cli generate \
     -i docs/openapi.yaml \
     -g typescript-angular \
     -o ../frontend/src/app/api
   ```
3. Mock без бэкенда:
   ```bash
   npx @stoplight/prism-cli mock docs/openapi.yaml -p 4010
   ```
4. В `HttpInterceptor`:
   - добавить `Authorization: Bearer ...`;
   - обрабатывать `401` + `code=TOKEN_EXPIRED`;
   - для файлов использовать `responseType: 'blob'`.
5. CORS: бэкенд должен разрешать `http://localhost:4200` и заголовок
   `Authorization`.

## 10. Демо-аккаунты

Пароль у всех: `Password1!`.

| Роль | Email |
|---|---|
| Клиент | `client@demo.ru` |
| Клиент | `ivan.i@example.com` |
| Клиент | `anna.s@example.com` |
| Кассир (точка 1) | `cashier@demo.ru` |
| Менеджер/админ (точка 2) | `manager@demo.ru` |
| Техник (точка 1) | `technician@demo.ru` |

Хэш: `$2b$10$qNv31XzN47Xqsq3KXR3K6.JMnwmJfT2oopFjfJ8BkrY662QthtNnK`.
