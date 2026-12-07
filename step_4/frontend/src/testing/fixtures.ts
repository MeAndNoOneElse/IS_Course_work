/**
 * Typed, deterministic fixtures for M1 specs.
 *
 * Rules:
 * - dates are strings without a trailing `Z` (backend `LocalDateTime` semantics);
 * - money is a plain number;
 * - no `any` is used here.
 */
import type { ApiProblem, FieldError, Page } from '@models/api.model';
import type {
  AvailabilityItem,
  InventoryType,
  Spot,
  StockSummaryItem,
} from '@models/catalog.model';
import type { Employee } from '@models/employee.model';
import type { AttentionItem, HistoryEntry, InventoryItem } from '@models/inventory.model';
import type { Booking } from '@models/booking.model';
import type { Rent } from '@models/rent.model';
import type { RepairRecommendation, RepairRequest } from '@models/repair.model';
import type { Transfer } from '@models/transfer.model';
import type { Notification } from '@models/notification.model';
import type {
  Dashboard,
  FinancialReport,
  ForecastItem,
  InventoryReport,
  ReportResponse,
  TransferAdvice,
} from '@models/analytics.model';
import type { EmployeePosition, Role, UserType } from '@models/enums';
import type { TokenResponse, User } from '@models/auth.model';

const DATE = '2026-12-10T10:00:00';
const DATE_END = '2026-12-12T18:00:00';
const DATE_ONLY = '2026-12-10';

// --- Auth -------------------------------------------------------------------

export function userFixture(overrides: Partial<User> = {}): User {
  return {
    id: 1,
    type: 'CLIENT',
    name: 'Иван Клиентов',
    email: 'client@demo.ru',
    role: 'CLIENT',
    position: null,
    spotId: null,
    spotAddress: null,
    ...overrides,
  };
}

export function clientUserFixture(overrides: Partial<User> = {}): User {
  return userFixture({
    id: 1,
    type: 'CLIENT',
    name: 'Иван Клиентов',
    email: 'client@demo.ru',
    role: 'CLIENT',
    position: null,
    spotId: null,
    spotAddress: null,
    ...overrides,
  });
}

export function employeeUserFixture(overrides: Partial<User> = {}): User {
  return userFixture({
    id: 2,
    type: 'EMPLOYEE',
    name: 'Пётр Кассиров',
    email: 'cashier@demo.ru',
    role: 'EMPLOYEE',
    position: 'CASHIER',
    spotId: 1,
    spotAddress: 'ул. Горная, 1',
    ...overrides,
  });
}

export function managerUserFixture(overrides: Partial<User> = {}): User {
  return userFixture({
    id: 3,
    type: 'EMPLOYEE',
    name: 'Мария Менеджерова',
    email: 'manager@demo.ru',
    role: 'MANAGER',
    position: 'MANAGER',
    spotId: 1,
    spotAddress: 'ул. Горная, 1',
    ...overrides,
  });
}

export function tokenResponseFixture(overrides: Partial<TokenResponse> = {}): TokenResponse {
  return {
    accessToken: 'access-token-1',
    refreshToken: 'refresh-token-1',
    tokenType: 'Bearer',
    expiresIn: 3600,
    user: clientUserFixture(),
    ...overrides,
  };
}

export function employeeTokenFixture(overrides: Partial<TokenResponse> = {}): TokenResponse {
  return tokenResponseFixture({ user: employeeUserFixture(), ...overrides });
}

export function managerTokenFixture(overrides: Partial<TokenResponse> = {}): TokenResponse {
  return tokenResponseFixture({ user: managerUserFixture(), ...overrides });
}

// --- Common -----------------------------------------------------------------

export function pageFixture<T>(content: T[], overrides: Partial<Page<T>> = {}): Page<T> {
  return {
    content,
    page: 0,
    size: 20,
    totalElements: content.length,
    totalPages: content.length === 0 ? 0 : 1,
    ...overrides,
  };
}

export function problemFixture(overrides: Partial<ApiProblem> = {}): ApiProblem {
  return {
    status: 500,
    code: 'INTERNAL_ERROR',
    detail: 'Внутренняя ошибка сервера',
    errors: [],
    network: false,
    ...overrides,
  };
}

export function problem400Fixture(errors: FieldError[] = []): ApiProblem {
  return problemFixture({
    status: 400,
    code: 'VALIDATION_ERROR',
    title: 'Validation failed',
    detail: 'Проверьте заполнение полей',
    errors,
  });
}

export function problem401Fixture(code = 'UNAUTHORIZED'): ApiProblem {
  return problemFixture({
    status: 401,
    code,
    title: 'Unauthorized',
    detail: code === 'TOKEN_EXPIRED' ? 'Токен истёк' : 'Требуется вход',
  });
}

export function problem403Fixture(): ApiProblem {
  return problemFixture({
    status: 403,
    code: 'FORBIDDEN',
    title: 'Forbidden',
    detail: 'Недостаточно прав',
  });
}

export function problem404Fixture(): ApiProblem {
  return problemFixture({
    status: 404,
    code: 'NOT_FOUND',
    title: 'Not Found',
    detail: 'Объект не найден',
  });
}

export function problem409Fixture(code = 'BOOKING_CONFLICT'): ApiProblem {
  return problemFixture({
    status: 409,
    code,
    title: 'Conflict',
    detail: 'Конфликт данных',
  });
}

export function problemNetworkFixture(): ApiProblem {
  return problemFixture({
    status: 0,
    code: 'NETWORK',
    title: 'Network error',
    detail: 'Нет связи с сервером',
    network: true,
  });
}

// --- Catalog ----------------------------------------------------------------

export function spotFixture(overrides: Partial<Spot> = {}): Spot {
  return { id: 1, address: 'ул. Горная, 1', ...overrides };
}

export function inventoryTypeFixture(overrides: Partial<InventoryType> = {}): InventoryType {
  return { id: 1, name: 'Горные лыжи', durabilityDays: 730, ...overrides };
}

export function availabilityFixture(overrides: Partial<AvailabilityItem> = {}): AvailabilityItem {
  return {
    inventoryId: 10,
    condition: 'GOOD',
    wearPercent: 15,
    price: 1500,
    ...overrides,
  };
}

export function stockSummaryFixture(overrides: Partial<StockSummaryItem> = {}): StockSummaryItem {
  return {
    spotId: 1,
    spotAddress: 'ул. Горная, 1',
    typeId: 1,
    typeName: 'Горные лыжи',
    size: 160,
    availableCount: 3,
    ...overrides,
  };
}

// --- Inventory --------------------------------------------------------------

export function inventoryFixture(overrides: Partial<InventoryItem> = {}): InventoryItem {
  return {
    id: 10,
    typeId: 1,
    typeName: 'Горные лыжи',
    size: 160,
    state: 'AVAILABLE',
    condition: 'GOOD',
    wearPercent: 15,
    spotId: 1,
    spotAddress: 'ул. Горная, 1',
    price: 1500,
    ...overrides,
  };
}

export function historyFixture(overrides: Partial<HistoryEntry> = {}): HistoryEntry {
  return {
    type: 'RENT',
    date: DATE,
    description: 'Выдан клиенту',
    amount: 1500,
    referenceId: 42,
    ...overrides,
  };
}

export function attentionFixture(overrides: Partial<AttentionItem> = {}): AttentionItem {
  return {
    inventoryId: 10,
    typeName: 'Горные лыжи',
    size: 160,
    spotId: 1,
    spotAddress: 'ул. Горная, 1',
    state: 'NEEDS_REPAIR',
    condition: 'DAMAGED',
    wearPercent: 82,
    reason: 'Высокий износ',
    ...overrides,
  };
}

export function repairRecommendationFixture(
  overrides: Partial<RepairRecommendation> = {},
): RepairRecommendation {
  return {
    inventoryId: 10,
    recommendedAction: 'REPAIR',
    reasons: ['Износ ниже критического'],
    repairCost: 1200,
    newItemPrice: 15000,
    remainingDurabilityDays: 120,
    ...overrides,
  };
}

// --- Bookings / rents -------------------------------------------------------

export function bookingFixture(overrides: Partial<Booking> = {}): Booking {
  return {
    id: 42,
    clientId: 1,
    inventoryId: 10,
    start: DATE,
    end: DATE_END,
    price: 3000,
    status: 'UPCOMING',
    clientName: 'Иван Клиентов',
    typeName: 'Горные лыжи',
    size: 160,
    spotId: 1,
    spotAddress: 'ул. Горная, 1',
    ...overrides,
  };
}

export function rentFixture(overrides: Partial<Rent> = {}): Rent {
  return {
    id: 51,
    clientId: 1,
    inventoryId: 10,
    spotId: 1,
    durationHours: 4,
    state: 'ACTIVE',
    startAt: DATE,
    dueAt: '2026-12-10T14:00:00',
    clientName: 'Иван Клиентов',
    typeName: 'Горные лыжи',
    size: 160,
    employeeId: 2,
    employeeName: 'Пётр Кассиров',
    spotAddress: 'ул. Горная, 1',
    ...overrides,
  };
}

// --- Repairs / transfers ----------------------------------------------------

export function repairFixture(overrides: Partial<RepairRequest> = {}): RepairRequest {
  return {
    id: 61,
    inventoryId: 10,
    price: 0,
    status: 'PENDING',
    createdAt: DATE,
    typeName: 'Горные лыжи',
    size: 160,
    spotId: 1,
    repairCenterId: 1,
    repairCenterAddress: 'Ремонтный двор, 2',
    description: 'Скол на канте',
    completedAt: null,
    ...overrides,
  };
}

export function transferFixture(overrides: Partial<Transfer> = {}): Transfer {
  return {
    id: 71,
    senderSpotId: 1,
    recipientSpotId: 2,
    price: 500,
    status: 'CREATED',
    items: [{ inventoryId: 10, typeName: 'Горные лыжи', size: 160 }],
    senderAddress: 'ул. Горная, 1',
    recipientAddress: 'ул. Снежная, 2',
    ...overrides,
  };
}

// --- Notifications / employees ---------------------------------------------

export function notificationFixture(overrides: Partial<Notification> = {}): Notification {
  return {
    id: 81,
    message: 'Появилась новая бронь',
    createdAt: DATE,
    isRead: false,
    readAt: null,
    ...overrides,
  };
}

export function employeeFixture(overrides: Partial<Employee> = {}): Employee {
  return {
    id: 2,
    name: 'Пётр Кассиров',
    email: 'cashier@demo.ru',
    position: 'CASHIER' satisfies EmployeePosition,
    spotId: 1,
    spotAddress: 'ул. Горная, 1',
    ...overrides,
  };
}

// --- Analytics --------------------------------------------------------------

export function dashboardFixture(overrides: Partial<Dashboard> = {}): Dashboard {
  return {
    from: DATE_ONLY,
    to: DATE_ONLY,
    spotId: null,
    revenue: 150000,
    expenses: 90000,
    profit: 60000,
    rentsCount: 12,
    bookingsCount: 8,
    returnsCount: 7,
    damagesCount: 1,
    writeOffsCount: 0,
    purchasesCount: 2,
    repairsCount: 3,
    transfersCount: 1,
    utilizationPercent: 63.5,
    ...overrides,
  };
}

export function financialReportFixture(overrides: Partial<FinancialReport> = {}): FinancialReport {
  return {
    from: DATE_ONLY,
    to: DATE_ONLY,
    spotId: null,
    rows: [
      { category: 'rent_income', amount: 150000 },
      { category: 'purchases', amount: 90000 },
    ],
    income: 150000,
    expenses: 90000,
    profit: 60000,
    ...overrides,
  };
}

export function inventoryReportFixture(overrides: Partial<InventoryReport> = {}): InventoryReport {
  return {
    from: DATE_ONLY,
    to: DATE_ONLY,
    spotId: null,
    rows: [
      {
        typeId: 1,
        typeName: 'Горные лыжи',
        size: 160,
        total: 10,
        rented: 2,
        available: 6,
        needsRepair: 1,
        writtenOff: 1,
        utilizationPercent: 20,
      },
    ],
    ...overrides,
  };
}

export function reportResponseFixture(overrides: Partial<ReportResponse> = {}): ReportResponse {
  return {
    type: 'FINANCIAL',
    from: DATE_ONLY,
    to: DATE_ONLY,
    generatedAt: DATE,
    columns: ['category', 'amount'],
    rows: [{ category: 'rent_income', amount: 150000 }],
    spotId: null,
    totals: { income: 150000, expenses: 0, profit: 150000 },
    ...overrides,
  };
}

export function forecastItemFixture(overrides: Partial<ForecastItem> = {}): ForecastItem {
  return {
    forecastDate: DATE_ONLY,
    spotId: 1,
    typeId: 1,
    size: 160,
    amount: 5,
    demandLevel: 'MEDIUM',
    typeName: 'Горные лыжи',
    availableNow: 0,
    ...overrides,
  };
}

export function transferAdviceFixture(overrides: Partial<TransferAdvice> = {}): TransferAdvice {
  return {
    senderSpotId: 2,
    recipientSpotId: 1,
    typeId: 1,
    size: 160,
    amount: 3,
    profitable: true,
    typeName: 'Горные лыжи',
    estimatedTransferCost: 500,
    expectedRevenue: 4500,
    reason: 'Ожидается высокий спрос',
    ...overrides,
  };
}

// --- Convenience maps -------------------------------------------------------

export const ROLE_FIXTURES: Record<Role, User> = {
  CLIENT: clientUserFixture(),
  EMPLOYEE: employeeUserFixture(),
  MANAGER: managerUserFixture(),
};

export const USER_TYPE_FIXTURES: Record<UserType, User> = {
  CLIENT: clientUserFixture(),
  EMPLOYEE: employeeUserFixture(),
};
