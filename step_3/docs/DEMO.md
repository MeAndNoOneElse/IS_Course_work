# Демонстрация этапа 3 (5–7 минут)

## Подготовка

1. Схема БД накатана (`00_setup.sql` или `01_migration.sql` + `02_seed.sql`).
2. Приложение запущено: `.\gradlew.bat bootRun` (`PORT=28190`, `JWT_SECRET` задан).
3. Открыт Swagger: `http://localhost:28190/api/swagger-ui/index.html`.
4. Пароль всех демо-аккаунтов: `Password1!`.

| Роль | Email |
|---|---|
| Клиент | `client@demo.ru` (id 3) |
| Кассир (точка 1) | `cashier@demo.ru` |
| Менеджер (точка 2) | `manager@demo.ru` |
| Техник (точка 1) | `technician@demo.ru` |

> Для чистого прогона: `99_reset.sql` → `00_setup.sql`.

---

## 1. Публичная часть (30 сек)

- `GET /api/health` → `200 UP`
- `GET /api/spots` → точки 1/2
- `GET /api/inventory-types` → типы и `durabilityDays`
- `GET /api/stock-summary` → доступные остатки

---

## 2. Менеджер: справочники и закупка (1 мин)

Логин: `POST /api/auth/login` `{ "email":"manager@demo.ru", "password":"Password1!" }`
→ `accessToken` → **Authorize** в Swagger.

1. `POST /api/employees` — создать сотрудника (P1):
```json
{ "name":"Демо Кассир 2", "email":"cashier2@demo.ru", "password":"Password1!", "position":"CASHIER", "spotId":1 }
```
2. `POST /api/spots` — новая точка (P1):
```json
{ "address":"ул. Тестовая, 1" }
```
3. `POST /api/inventory-types` — новый тип (P1):
```json
{ "name":"Сноуборд тестовый", "durabilityDays":730 }
```
4. `POST /api/inventory/purchases` — 2–3 предмета на точку 1:
```json
{ "items":[
  { "typeId":1, "size":155.0, "bookingPercent":5.0, "purchasePrice":25000.0, "source":"DEMO", "spotId":1, "rentalPrice":1500.0 },
  { "typeId":1, "size":160.0, "bookingPercent":10.0, "purchasePrice":26000.0, "source":"DEMO", "spotId":1, "rentalPrice":1500.0 },
  { "typeId":2, "size":170.0, "bookingPercent":7.0, "purchasePrice":30000.0, "source":"DEMO", "spotId":1, "rentalPrice":2000.0 }
]}
```
Запомнить `inventoryId` из `items[]` (A — бронь, B — аренда, C — перевозка).

---

## 3. Клиент: доступность и бронь (1 мин)

Логин `client@demo.ru`.

1. `GET /api/spots/1/availability?typeId=1&size=155&start=<now+3d>&end=<now+3d+4h>` → доступные предметы.
2. `POST /api/bookings`:
```json
{ "inventoryId": <A>, "start":"<now+3d>T10:00:00", "end":"<now+3d>T18:00:00" }
```
→ `201`, `status=UPCOMING`, `price=1500.00`.
3. `GET /api/bookings/my` → бронь видна.
4. `DELETE /api/bookings/<id>` → `204`; `GET /api/inventory/<A>` под менеджером → `AVAILABLE`.

---

## 4. Кассир: выдача и возврат с повреждением (1 мин)

Логин `cashier@demo.ru`.

1. `POST /api/rents`:
```json
{ "clientId":3, "inventoryId":<B>, "spotId":1, "durationHours":4 }
```
→ `201`, `state=ACTIVE`, `dueAt = startAt + 4h`.
2. `GET /api/rents?state=ACTIVE` → аренда видна.
3. `POST /api/rents/<id>/return`:
```json
{ "damaged":true, "description":"Трещина на канте" }
```
→ `inventoryState=NEEDS_REPAIR`, `repairRequestId` заполнен.

---

## 5. Менеджер: ремонт (40 сек)

Логин `manager@demo.ru`.

1. `GET /api/repair-requests` → заявка.
2. `PATCH /api/repair-requests/<id>`:
```json
{ "price":3000.0, "status":"IN_PROGRESS" }
```
3. `POST /api/repair-requests/<id>/complete` → `COMPLETED`, предмет снова `available`.

---

## 6. Перевозка (1 мин)

1. Менеджер: `POST /api/transfers`:
```json
{ "senderSpotId":1, "recipientSpotId":2, "price":5000.0, "inventoryIds":[<C>] }
```
→ `201 CREATED`.
2. Кассир (точка 1): `POST /api/transfers/<id>/ship` → `IN_TRANSIT`.
3. Менеджер: `POST /api/transfers/<id>/deliver` → `DELIVERED`.
4. `GET /api/inventory/<C>` под менеджером → `spotId=2`, `AVAILABLE`.

---

## 7. Уведомления (30 сек)

Логин `manager@demo.ru`:

- `GET /api/notifications` → демо-уведомление, `isRead=false`;
- `GET /api/notifications/unread-count`;
- `POST /api/notifications/<id>/read` → `204`;
- `POST /api/notifications/read-all` → `204`;
- `POST /api/notifications` (P1):
```json
{ "employeeIds":[1,3], "message":"Подготовьте инвентарь к перевозке" }
```
→ `201`, получатели видят уведомление.

---

## 8. Аналитика (1 мин)

Логин `manager@demo.ru` (период — явный, чтобы попасть в данные):

- `GET /api/analytics/dashboard?from=<today-2>&to=<today+5>`
- `GET /api/analytics/financial?from=<today-2>&to=<today+5>`
- `GET /api/analytics/inventory`
- `GET /api/analytics/reports?type=FINANCIAL&from=<today-2>&to=<today+5>`
- `GET /api/analytics/reports/export?type=FINANCIAL&format=CSV&from=<today-2>&to=<today+5>` → файл
- `GET /api/analytics/reports/export?type=INVENTORY&format=XLSX` → `.xlsx`
- `GET /api/analytics/forecast?from=<today>&to=<today+3>`
- `GET /api/analytics/transfer-advice?horizonDays=3`

---

## 9. Негативные проверки (30 сек)

- `GET /api/inventory` без токена → **401**.
- `GET /api/inventory` с клиентским токеном → **403**.
- `GET /api/analytics/dashboard` с кассиром → **403**.
- `GET /api/inventory?size=101` → **400** (`errors[]`).
- `GET /api/analytics/financial?from=2026-12-31&to=2026-12-01` → **400** `field=from`.
- Повторная бронь на пересечение → **409 `BOOKING_CONFLICT`**.
- Повторный возврат аренды → **409 `RENT_ALREADY_CLOSED`**.
- `PATCH /api/repair-requests/<id>` со `status=COMPLETED` → **409 `REPAIR_INVALID_STATE`**.
- `PUT /api/health` с MANAGER → **405**; `POST /api/auth/login` `text/plain` → **415**.

---

## Тайминг

| Блок | Время |
|---|---|
| Публичная часть | 0:30 |
| Справочники/закупка | 1:00 |
| Клиент/бронь | 1:00 |
| Аренда/возврат | 1:00 |
| Ремонт | 0:40 |
| Перевозка | 1:00 |
| Уведомления | 0:30 |
| Аналитика | 1:00 |
| Негативные | 0:30 |
| **Итого** | **~7 мин** |

---

## Подсказки

- Для Swagger: `POST /auth/login` → скопировать `accessToken` → **Authorize** →
  `Bearer <token>`.
- Для Postman: `baseUrl=http://localhost:28190/api`, токены по ролям.
- Даты — `yyyy-MM-ddTHH:mm:ss` (без `Z`).
- В `GET /inventory` размер предмета — `itemSize`, размер страницы — `size`.
- `POST /rents` — только сотрудник; `clientId` передаётся в теле.
- P2-маршруты (`/clients*`, `/opponents*`, repair-centers CRUD,
  `forecast/refresh`, `pricing-recommendation`) реализованы — см. раздел 10.

## 10. P2 additions (+2–3 минуты)

### Clients (manager)

- `GET /api/clients?page=0&size=20&search=Анна` → `200`, поиск по Name/Email.
- `GET /api/clients/3` → карточка.
- `GET /api/clients/3/history` → `rentsCount=1, overdueRents=1, damagesCount=0,
  totalSpent=0.00, reliabilityScore=85`.

### Opponents и цены (manager)

1. `GET /api/opponents` → массив.
2. `POST /api/opponents`:
```json
{ "orgName":"DemoCompetitor", "address":"ул. Тестовая, 5" }
```
→ `201`.
3. `GET /api/opponents/1/prices` → 2 строки.
4. `PUT /api/opponents/1/prices` — полная замена списка:
```json
[ { "inventoryTypeId":1, "size":160.0, "amount":2100 } ]
```
→ `200`, старые цены заменены.
5. `DELETE` нового конкурента → `204`; цены каскадом. `DELETE /opponents/1` —
   `204`, если нет ссылок.

### Repair-centers CRUD (manager)

1. `GET /api/repair-centers` (P1) → `200`, `id asc`.
2. `POST /api/repair-centers {"address":"Новый ангар"}` → `201`.
3. `PATCH /api/repair-centers/{id} {"address":"..."}` → `200`.
4. `DELETE /api/repair-centers/1` (есть `repairrequest 1`) → `409 ENTITY_IN_USE`.
5. `DELETE` нового пункта → `204`.

### Forecast refresh и pricing-recommendation (manager)

1. `POST /api/analytics/forecast/refresh` → `204`; `DemandForecast` пересчитан
   (удалены `>= today`, вставлены `+1..+3` по ISODOW, `round(rents/4)`).
2. `GET /api/analytics/forecast?from=<today>&to=<today+3>` → строки прогноза.
3. `GET /api/analytics/pricing-recommendation?spotId=1&typeId=1&size=160` → `200`;
   seed: `currentPrice=1500.00`, `recommendedPrice=1725.00` (спрос 13, ×1.15).
4. `GET /api/analytics/pricing-recommendation?spotId=999999&typeId=1` → `404`
   `detail="Точка проката не найдена"`.
5. `GET /api/analytics/pricing-recommendation?spotId=3&typeId=3` → `404`
   `detail="Нет данных для рекомендации цены"`.
6. `size=0` → `400 field=size`.

### Негативные/границы P2

- `GET /api/clients?size=101` → `400`.
- `PUT /api/opponents/1/prices` с `[null]` → `400 items[0]`; `amount` дробный →
  `400 items[0].amount`; дубликаты `(type,size)` → `400 items`.
- `POST/PATCH/DELETE /repair-centers` без MANAGER → `403`.
- `POST /api/analytics/forecast/refresh` без MANAGER → `403`.

> P2 закрывает контракт: 82/82 endpoint. `UnknownRoutesIT` — единственный
> scope-тест; `P2ScopeIT` больше нет.
