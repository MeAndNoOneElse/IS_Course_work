export interface Notification {
  id: number;
  message: string;
  createdAt: string;
  isRead: boolean;
  readAt?: string | null;
}

export interface NotificationCreateRequest {
  employeeIds: number[];
  message: string;
}

export interface UnreadCount {
  count: number;
}
