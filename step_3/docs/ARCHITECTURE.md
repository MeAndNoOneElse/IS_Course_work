# Архитектура step 3

Документ фиксирует слои, пакеты и классы, которые нужно реализовать по
контракту [`API_CONTRACT.md`](./API_CONTRACT.md). Диаграмма из
`class_diagram.drawio` остаётся эскизом; ниже — уточнённая версия под
**Angular** (не Vue) и фактическую схему БД.

## Слои

```mermaid
flowchart TB
    A["Angular SPA\nlocalhost:4200"] -->|"REST /api\nJSON + JWT"| B["Controllers\n(web layer)"]
    B --> C["Services\n(business logic)"]
    C --> D["Repositories"]
    C --> E["PlpgsqlGateway\n(JdbcTemplate / CallableStatement)"]
    D --> F[("PostgreSQL\nсхема step-2 + step-3")]
    E --> F
    F --> G["pl/pgsql functions\nprocedures\nstep-2 triggers"]
    E -.->|"get_available_inventory\nissue_inventory_for_rent\n..."| G
```

Правило: контроллеры не ходят в репозитории и не содержат бизнес-логику.
Сервисы — единственное место, где вызываются репозитории и `PlpgsqlGateway`.
Все изменения — в транзакциях `@Transactional`.

## Пакеты

```text
ru.itmo.is
├── IsApplication
├── common
│   ├── config        SecurityConfig, JacksonConfig, OpenApiConfig, CorsConfig
│   ├── error         ApiException, ErrorCode, GlobalExceptionHandler
│   ├── security      JwtService, JwtFilter, AppPrincipal, CurrentUser
│   ├── persistence   PlpgsqlGateway
│   └── web           PageResponse, общие DTO
├── auth
├── employee
├── client
├── catalog           RentalSpot, InventoryType, RepairCenter, Opponents
├── inventory         Inventory, InStock, Pricing, Purchase, WriteOff
├── booking
├── rent
├── repair
├── transfer
├── analytics         DemandForecast, forecast, pricing, transfer advice
├── notification
└── report            CSV/XLSX export
```

Внутри модуля: `web` (controller + DTO), `service`, `repository`, `domain`
(entity), `mapper`.

## Диаграмма классов (основное)

```mermaid
classDiagram
    direction LR

    class AuthController {
      +registerClient()
      +login()
      +refresh()
      +logout()
      +me()
    }
    class EmployeeController {
      +list()
      +create()
      +get()
      +update()
      +delete()
      +resetPassword()
    }
    class InventoryController {
      +list()
      +get()
      +history()
      +purchase()
      +writeOff()
      +setPricing()
      +damage()
      +recommendation()
      +attention()
    }
    class AvailabilityController {
      +findAvailable()
      +stockSummary()
      +sizes()
    }
    class BookingController {
      +create()
      +my()
      +get()
      +cancel()
      +listForEmployee()
    }
    class RentController {
      +issue()
      +list()
      +my()
      +get()
      +returnInventory()
    }
    class RepairController {
      +list()
      +get()
      +update()
      +complete()
    }
    class TransferController {
      +list()
      +get()
      +create()
      +addItems()
      +removeItem()
      +ship()
      +deliver()
      +cancel()
    }
    class AnalyticsController {
      +dashboard()
      +financial()
      +inventory()
      +report()
      +export()
      +forecast()
      +refreshForecast()
      +transferAdvice()
      +pricingRecommendation()
    }
    class NotificationController {
      +list()
      +unreadCount()
      +read()
      +readAll()
      +create()
    }
    class CatalogController {
      +spots()
      +inventoryTypes()
      +repairCenters()
      +opponents()
    }
    class ClientController {
      +list()
      +get()
      +history()
    }

    class AuthService {
      +registerClient()
      +login()
      +refresh()
      +logout()
      +currentUser()
    }
    class EmployeeService
    class ClientService
    class CatalogService
    class AvailabilityService {
      +findAvailable()
      +stockSummary()
      +sizes()
    }
    class InventoryService
    class PurchaseService
    class BookingService {
      +create()
      +cancel()
    }
    class RentService {
      +issue()
      +returnInventory()
      +markOverdue()
    }
    class RepairService
    class TransferService
    class AnalyticsService
    class ForecastService
    class ReportService
    class NotificationService

    class PlpgsqlGateway {
      +getAvailableInventory()
      +getAvailableStockSummary()
      +issueInventoryForRent()
      +returnInventoryFromRent()
      +registerInventoryPurchase()
    }

    class JwtService
    class JwtFilter
    class AppPrincipal

    AuthController --> AuthService
    EmployeeController --> EmployeeService
    ClientController --> ClientService
    CatalogController --> CatalogService
    AvailabilityController --> AvailabilityService
    InventoryController --> InventoryService
    InventoryController --> PurchaseService
    BookingController --> BookingService
    RentController --> RentService
    RepairController --> RepairService
    TransferController --> TransferService
    AnalyticsController --> AnalyticsService
    AnalyticsController --> ForecastService
    AnalyticsController --> ReportService
    NotificationController --> NotificationService

    AuthService --> JwtService
    JwtFilter --> JwtService
    JwtFilter --> AppPrincipal

    AvailabilityService --> PlpgsqlGateway
    RentService --> PlpgsqlGateway
    PurchaseService --> PlpgsqlGateway
    AnalyticsService --> PlpgsqlGateway
```

## Репозитории (JPA)

| Модуль | Репозитории |
|---|---|
| auth/employee/client | `ClientRepository`, `EmployeeRepository` |
| catalog | `RentalSpotRepository`, `InventoryTypeRepository`, `RepairCenterRepository`, `OpponentsRepository`, `OpponentPricesRepository` |
| inventory | `InventoryRepository`, `InStockRepository`, `PricingRepository`, `PurchaseRepository`, `WriteOffRepository` |
| booking | `BookingRepository` |
| rent | `RentRepository` |
| repair | `RepairRequestRepository` |
| transfer | `TransferRepository`, `PackageRepository` |
| analytics | `DemandForecastRepository` |
| notification | `NotificationRepository`, `AddressToRepository` |

Составные ключи:

- `InStock`: `(SpotID, InventoryID)`;
- `Pricing`: `(InventoryID, SpotID)`;
- `DemandForecast`: `(InventoryType, SpotID, Size, ForecastDate)`;
- `OpponentPrices` — суррогатный `ID`.

## Обязательные вызовы pl/pgsql

| Класс/метод | pl/pgsql |
|---|---|
| `AvailabilityService.findAvailable` | `get_available_inventory` |
| `AvailabilityService.stockSummary` | `get_available_stock_summary` |
| `RentService.issue` | `issue_inventory_for_rent` |
| `RentService.returnInventory` | `return_inventory_from_rent` |
| `PurchaseService.purchase` | `register_inventory_purchase` |
| `BookingService.create` | JPA insert в `Booking` + `trg_validate_booking` |
| `InventoryService.writeOff` | JPA insert в `WriteOff` + `trg_process_writeoff` |
| `TransferService.addItems` | JPA insert в `Package` + `trg_package_add_item` |
| `TransferService.deliver` | update `Transfer.Status` + `trg_transfer_status_change` |

`PlpgsqlGateway` — тонкая обёртка, без дублирования SQL-логики. Для процедур
использовать `CallableStatement`/`SimpleJdbcCall`, для set-returning functions —
native query.

## Маппинг enum и типов

- В БД enum-значения lowercase (`available`, `needs_repair`, `in_transit`),
  в API — UPPERCASE (`AVAILABLE`, `NEEDS_REPAIR`, `IN_TRANSIT`). В Java удобно
  держать UPPERCASE-константы и конвертировать в нижний регистр через
  `AttributeConverter` (или lowercase-константы + `@JsonValue`).
- `Rent.Duration` (`INTERVAL`) → `java.time.Duration`; в API — `durationHours`.
- `InventoryType.Durability` (`INTERVAL`) → `Duration`; в API — `durabilityDays`.
- `BIGSERIAL` → `Long`; `REAL` → `Float`/`Double`; `TIMESTAMP` → `LocalDateTime`;
  `DATE` → `LocalDate`.
- `ddl-auto: none` (схема ведётся SQL-скриптами); `hibernate.default_schema` не
  заменяет `currentSchema` для native-запросов.

## Безопасность

- `AppPrincipal` — `id`, `type` (`CLIENT`/`EMPLOYEE`), `email`, `role`,
  `position`, `spotId`.
- Access JWT: `sub = "CLIENT:<id>" | "EMPLOYEE:<id>"`, claims `type`, `role`,
  `position`, `spotId`.
- Refresh token — opaque, в БД SHA-256 hex.
- `JwtFilter` строит `Authentication` из claims; `/auth/me` перечитывает
  пользователя из БД.
- `@PreAuthorize`:
  - `hasRole('CLIENT')`;
  - `hasRole('EMPLOYEE')` — кассир/техник и менеджер;
  - `hasRole('MANAGER')` — только manager.
- Ограничение по точке: сервис проверяет `principal.spotId` для не-менеджеров.

## Что бэкенд делает вместо БД

Это не «костыли», а явные правила, потому что триггеры второго этапа не
меняются:

1. `BookingService.cancel` — после удаления брони пересчитать
   `Inventory.State`.
2. `@Scheduled` — снимать `booked` с предметов без активных/будущих броней.
3. `TransferService.cancel` / `removeItem` — возвращать предметы в `InStock`.
4. `RentService.returnInventory` — при `damaged=true` создавать
   `RepairRequest`.
5. `AvailabilityService` — для «доступно на даты» использовать
   `get_available_inventory`, а не `get_available_stock_summary`.

## Отличия от `class_diagram.drawio`

- Frontend — Angular, не Vue.
- `RentalController` разделён на `BookingController` и `RentController`.
- `ServiceActionsController` разделён на `TransferController` и
  `RepairController`.
- Добавлен `NotificationController` (только сотрудники).
- `AnalyticsController` включает отчёты и прогноз.
- `UserService` разделён на `AuthService`, `EmployeeService`, `ClientService`.
- DTO — records/классы в `web.dto`, а не отдельная «облачная» сущность.
