import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { ApiClient } from '@core/http/api-client';
import type { Page } from '@models/api.model';
import type {
  Notification,
  NotificationCreateRequest,
  UnreadCount,
} from '@models/notification.model';
import type { NotificationQuery } from '@models/query.model';

@Injectable({ providedIn: 'root' })
export class NotificationApi {
  private readonly client = inject(ApiClient);

  list(query: NotificationQuery): Observable<Page<Notification>> {
    return this.client.get<Page<Notification>>('/notifications', {
      page: query.page,
      size: query.size,
      unreadOnly: query.unreadOnly,
    });
  }

  unreadCount(): Observable<UnreadCount> {
    return this.client.get<UnreadCount>('/notifications/unread-count');
  }

  markRead(id: number): Observable<void> {
    return this.client.post<void>(`/notifications/${id}/read`);
  }

  markAllRead(): Observable<void> {
    return this.client.post<void>('/notifications/read-all');
  }

  create(body: NotificationCreateRequest): Observable<Notification> {
    return this.client.post<Notification>('/notifications', body);
  }
}
