# Диаграмма классов — этап 3

Документ фиксирует итоговую архитектуру реализации. Эскиз `class_diagram.drawio`
уточнён: фронтенд — **Angular** (не Vue), контроллеры разделены по областям,
добавлены `NotificationController` и `AnalyticsController` с отчётами.

## 1. Слои и зависимости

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
class CatalogController {
  +spots()
  +spot()
  +createSpot()
  +updateSpot()
  +deleteSpot()
  +inventoryTypes()
  +createInventoryType()
  +updateInventoryType()
  +deleteInventoryType()
  +repairCenters()
}
class AvailabilityController {
  +findAvailable()
  +stockSummary()
  +sizes()
}
class InventoryController {
  +list()
  +get()
  +history()
  +purchase()
  +writeOff()
  +setPricing()
  +damage()
  +attention()
  +recommendation()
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
class NotificationController {
  +list()
  +unreadCount()
  +read()
  +readAll()
  +create()
}
class AnalyticsController {
  +dashboard()
  +financial()
  +inventory()
  +report()
  +export()
  +forecast()
  +transferAdvice()
}

class AuthService {
  +registerClient()
  +login()
  +refresh()
  +logout()
  +currentUser()
}
class EmployeeService
class CatalogService
class AvailabilityService {
  +findAvailable()
  +stockSummary()
  +sizes()
}
class InventoryService
class InventoryHistoryService
class InventoryInsightsService
class PurchaseService
class BookingService {
  +create()
  +cancel()
}
class BookingExpiryJob {
  +expireBooked()
}
class RentService {
  +issue()
  +returnInventory()
  +markOverdue()
}
class RepairService
class TransferService
class NotificationService
class AnalyticsService
class ForecastService
class TransferAdviceService
class ReportService

class JwtService
class JwtFilter
class AppPrincipal
class RefreshTokenService

class PlpgsqlGateway {
  +getAvailableInventory()
  +getAvailableStockSummary()
  +issueInventoryForRent()
  +returnInventoryFromRent()
  +registerInventoryPurchase()
}

AuthController --> AuthService
EmployeeController --> EmployeeService
CatalogController --> CatalogService
AvailabilityController --> AvailabilityService
InventoryController --> InventoryService
InventoryController --> InventoryHistoryService
InventoryController --> InventoryInsightsService
InventoryController --> PurchaseService
BookingController --> BookingService
RentController --> RentService
RepairController --> RepairService
TransferController --> TransferService
NotificationController --> NotificationService
AnalyticsController --> AnalyticsService
AnalyticsController --> ForecastService
AnalyticsController --> TransferAdviceService
AnalyticsController --> ReportService

AuthService --> JwtService
AuthService --> RefreshTokenService
JwtFilter --> JwtService
JwtFilter --> AppPrincipal

AvailabilityService --> PlpgsqlGateway
RentService --> PlpgsqlGateway
PurchaseService --> PlpgsqlGateway
BookingService --> BookingExpiryJob
```

> Репозитории (`ClientRepository`, `EmployeeRepository`, `InventoryRepository`,
> `BookingRepository`, `RentRepository`, `RepairRequestRepository`,
> `TransferRepository`, `PackageItemRepository`, `NotificationRepository`,
> `AddressToRepository`, `DemandForecastRepository`, `AnalyticsRepository` и др.)
> вызываются только из сервисов. Контроллеры в репозитории не ходят.

## 2. Доменная модель

```mermaid
classDiagram
direction LR

class Client {
  +Long id
  +String name
  +String email
  +String password
  +String refreshTokenHash
  +LocalDateTime refreshTokenExpiresAt
}
class Employee {
  +Long id
  +String name
  +EmployeePositionDb position
  +Long rentalSpot
  +String email
  +String passwordHash
  +String refreshTokenHash
  +LocalDateTime refreshTokenExpiresAt
}
class RentalSpot {
  +Long id
  +String address
}
class InventoryType {
  +Long id
  +String name
  +Duration durability
}
class RepairCenter {
  +Long id
  +String address
}
class Inventory {
  +Long id
  +Long type
  +Float size
  +InventoryStateDb state
  +InventoryConditionDb condition
  +Float bookingPercent
}
class InStock {
  +InStockId id
}
class InStockId {
  +Long spotId
  +Long inventoryId
}
class Pricing {
  +PricingId id
  +Float price
}
class PricingId {
  +Long inventoryId
  +Long spotId
}
class Purchase {
  +Long id
  +Long inventoryId
  +Long typeId
  +Float price
  +String source
  +LocalDate date
}
class WriteOff {
  +Long id
  +Long inventoryId
  +Duration exploitationDuration
  +WriteOffReasonDb reason
  +LocalDate date
}
class Booking {
  +Long id
  +Long clientId
  +Long inventoryId
  +LocalDateTime bookingStart
  +LocalDateTime bookingEnd
  +Float bookingPrice
}
class Rent {
  +Long id
  +Long clientId
  +Long inventoryId
  +Long employeeId
  +Long spotId
  +Duration duration
  +RentStateDb state
  +LocalDateTime startAt
}
class RepairRequest {
  +Long id
  +Long repairCenterId
  +Long inventoryId
  +Float price
  +RequestStatusDb status
  +String description
  +LocalDateTime createdAt
  +LocalDateTime completedAt
}
class Transfer {
  +Long id
  +Long senderSpotId
  +Long recipientSpotId
  +Float price
  +TransferStatusDb status
}
class PackageItem {
  +Long id
  +Long inventoryId
  +Long transferId
}
class Notification {
  +Long id
  +String message
  +LocalDateTime createdAt
}
class AddressTo {
  +Long id
  +Long employeeId
  +Long notificationId
  +boolean isRead
  +LocalDateTime readAt
}
class DemandForecast {
  +DemandForecastId id
  +Integer amount
}
class DemandForecastId {
  +Long inventoryType
  +Long spotId
  +Float size
  +LocalDate forecastDate
}

Client "1" --> "*" Booking
Client "1" --> "*" Rent
Employee "1" --> "*" Rent
Employee "1" --> "*" AddressTo
RentalSpot "1" --> "*" InStock
RentalSpot "1" --> "*" Pricing
RentalSpot "1" --> "*" Rent
RentalSpot "1" --> "*" Transfer : sender/recipient
RentalSpot "1" --> "*" DemandForecast
InventoryType "1" --> "*" Inventory
InventoryType "1" --> "*" DemandForecast
Inventory "1" --> "*" InStock
Inventory "1" --> "*" Pricing
Inventory "1" --> "*" Purchase
Inventory "1" --> "*" WriteOff
Inventory "1" --> "*" Booking
Inventory "1" --> "*" Rent
Inventory "1" --> "*" RepairRequest
Inventory "1" --> "*" PackageItem
RepairCenter "1" --> "*" RepairRequest
Transfer "1" --> "*" PackageItem
Notification "1" --> "*" AddressTo
```

## 3. Составные ключи и особенности

| Сущность | Ключ |
|---|---|
| `InStock` | `(spotId, inventoryId)` |
| `Pricing` | `(inventoryId, spotId)` |
| `DemandForecast` | `(inventoryType, spotId, size, forecastDate)` |

- `Inventory.Condition` nullable; на уровне API `NULL → GOOD`.
- `Rent.Duration`/`InventoryType.Durability` — `INTERVAL ↔ Duration`.
- `Notification.CreatedAt` — `insertable=false`, заполняется БД.
- `Employee.Position`/`Inventory.State`/`Condition`/`Rent.State`/`RepairRequest.Status`/
  `Transfer.Status`/`WriteOff.Reason` — PostgreSQL ENUM, в API UPPERCASE.

## 4. Отличия от `class_diagram.drawio`

| Эскиз | Итог |
|---|---|
| Vue | Angular |
| `RentalController` | `BookingController` + `RentController` |
| `ServiceActionsController` | `TransferController` + `RepairController` |
| Нет уведомлений | `NotificationController` |
| Аналитика без отчётов | `AnalyticsController` + `ReportService` |
| `UserService` | `AuthService` + `EmployeeService` + `ClientService` |
| «Облачная» сущность DTO | DTO в `web.dto` (records/классы) |

## 5. P2 additions (14 endpoint)

```mermaid
classDiagram
direction LR

class ClientController {
  +list()
  +get()
  +history()
}
class ClientService
class ClientHistoryRepository

class OpponentController {
  +list()
  +create()
  +update()
  +delete()
  +prices()
  +replacePrices()
}
class OpponentService
class OpponentRepository
class OpponentPriceRepository

class ForecastRefreshService {
  +refresh()
}
class PricingRecommendationService {
  +recommend()
}

class Opponent {
  +Long id
  +String orgName
  +String address
}
class OpponentPrice {
  +Long id
  +Long inventoryType
  +Long opSpotId
  +Float size
  +Integer amount
}

ClientController --> ClientService
ClientService --> ClientHistoryRepository
OpponentController --> OpponentService
OpponentService --> OpponentRepository
OpponentService --> OpponentPriceRepository
OpponentPrice "*" --> "1" Opponent : opspotid
OpponentPrice "*" --> "1" InventoryType : inventorytype
AnalyticsController --> ForecastRefreshService
AnalyticsController --> PricingRecommendationService
ForecastRefreshService --> DemandForecast
PricingRecommendationService --> Pricing
PricingRecommendationService --> OpponentPrice
```

- `CatalogController`: `POST/PATCH/DELETE /repair-centers` (MANAGER);
  `GET /repair-centers` остаётся P1.
- `Opponent` (`opponents`: `orgname`, `address`), `OpponentPrice`
  (`opponentprices`: `inventorytype`, `opspotid`, `size`, `amount INT`).
- `POST /analytics/forecast/refresh` — `ForecastRefreshService` +
  `DemandForecast`, 204.
- `GET /analytics/pricing-recommendation` — `PricingRecommendationService`,
  `Pricing`/`OpponentPrice`/`DemandForecast`.
- Итог: 82 endpoint, 20 JPA-сущностей, 566 тестов.
