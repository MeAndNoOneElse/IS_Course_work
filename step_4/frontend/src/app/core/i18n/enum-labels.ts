import type { EnumGroup } from '@models/enums';

export type BadgeSeverity = 'success' | 'info' | 'warning' | 'danger' | 'muted';

export const ENUM_LABELS: Record<EnumGroup, Record<string, string>> = {
  inventoryState: {
    AVAILABLE: 'В наличии',
    BOOKED: 'Забронировано',
    RENTED: 'В аренде',
    NEEDS_REPAIR: 'Требует ремонта',
    IN_REPAIR: 'В ремонте',
    IN_TRANSFER: 'В перевозке',
    WRITTEN_OFF: 'Списано',
  },
  inventoryCondition: {
    GOOD: 'Хорошее',
    WORN: 'Изношено',
    DAMAGED: 'Повреждено',
  },
  rentState: {
    ACTIVE: 'Активна',
    COMPLETED: 'Завершена',
    OVERDUE: 'Просрочена',
  },
  bookingStatus: {
    UPCOMING: 'Предстоит',
    ACTIVE: 'Активна',
    FINISHED: 'Завершена',
  },
  requestStatus: {
    PENDING: 'Ожидает',
    IN_PROGRESS: 'В работе',
    COMPLETED: 'Завершено',
    CANCELLED: 'Отменено',
  },
  transferStatus: {
    CREATED: 'Создана',
    IN_TRANSIT: 'В пути',
    DELIVERED: 'Доставлено',
    CANCELLED: 'Отменено',
  },
  writeOffReason: {
    OVER_WORN: 'Износ',
    BROKEN_BEYOND_REPAIR: 'Не подлежит ремонту',
    LOST: 'Утрата',
    EXPIRED: 'Истёк срок эксплуатации',
  },
  repairAction: {
    REPAIR: 'Ремонт',
    WRITE_OFF: 'Списание',
    DEFER: 'Не требуется',
  },
  demandLevel: {
    LOW: 'Низкий',
    MEDIUM: 'Средний',
    HIGH: 'Высокий',
    PEAK: 'Пиковый',
  },
  employeePosition: {
    MANAGER: 'Менеджер',
    CASHIER: 'Кассир',
    TECHNICIAN: 'Техник',
  },
  role: {
    CLIENT: 'Клиент',
    EMPLOYEE: 'Сотрудник',
    MANAGER: 'Менеджер',
  },
  userType: {
    CLIENT: 'Клиент',
    EMPLOYEE: 'Сотрудник',
  },
  reportType: {
    FINANCIAL: 'Финансовый',
    INVENTORY: 'По инвентарю',
  },
  exportFormat: {
    CSV: 'CSV',
    XLSX: 'XLSX',
  },
  historyType: {
    PURCHASE: 'Закупка',
    RENT: 'Аренда',
    REPAIR: 'Ремонт',
    WRITE_OFF: 'Списание',
  },
};

export const ENUM_SEVERITY: Record<EnumGroup, Record<string, BadgeSeverity>> = {
  inventoryState: {
    AVAILABLE: 'success',
    BOOKED: 'info',
    RENTED: 'warning',
    NEEDS_REPAIR: 'danger',
    IN_REPAIR: 'warning',
    IN_TRANSFER: 'info',
    WRITTEN_OFF: 'muted',
  },
  inventoryCondition: {
    GOOD: 'success',
    WORN: 'warning',
    DAMAGED: 'danger',
  },
  rentState: {
    ACTIVE: 'success',
    COMPLETED: 'muted',
    OVERDUE: 'danger',
  },
  bookingStatus: {
    UPCOMING: 'info',
    ACTIVE: 'success',
    FINISHED: 'muted',
  },
  requestStatus: {
    PENDING: 'info',
    IN_PROGRESS: 'warning',
    COMPLETED: 'success',
    CANCELLED: 'muted',
  },
  transferStatus: {
    CREATED: 'info',
    IN_TRANSIT: 'warning',
    DELIVERED: 'success',
    CANCELLED: 'muted',
  },
  writeOffReason: {
    OVER_WORN: 'danger',
    BROKEN_BEYOND_REPAIR: 'danger',
    LOST: 'warning',
    EXPIRED: 'muted',
  },
  repairAction: {
    REPAIR: 'info',
    WRITE_OFF: 'danger',
    DEFER: 'muted',
  },
  demandLevel: {
    LOW: 'muted',
    MEDIUM: 'info',
    HIGH: 'warning',
    PEAK: 'danger',
  },
  employeePosition: {
    MANAGER: 'info',
    CASHIER: 'muted',
    TECHNICIAN: 'muted',
  },
  role: {
    CLIENT: 'info',
    EMPLOYEE: 'info',
    MANAGER: 'info',
  },
  userType: {
    CLIENT: 'info',
    EMPLOYEE: 'info',
  },
  reportType: {
    FINANCIAL: 'info',
    INVENTORY: 'info',
  },
  exportFormat: {
    CSV: 'info',
    XLSX: 'info',
  },
  historyType: {
    PURCHASE: 'info',
    RENT: 'info',
    REPAIR: 'warning',
    WRITE_OFF: 'muted',
  },
};
