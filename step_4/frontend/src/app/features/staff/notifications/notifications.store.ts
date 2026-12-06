import { inject, Injectable, signal } from '@angular/core';
import { finalize, tap } from 'rxjs';
import type { Observable } from 'rxjs';

import { NotificationApi } from '@api/notification.api';
import type { Notification, NotificationCreateRequest } from '@models/notification.model';
import type { NotificationQuery } from '@models/query.model';
import type { ApiProblem, Page } from '@models/api.model';
import { toApiProblem } from '@features/public/api-problem.util';

/** Уведомления сотрудника (FR-UI-NTF-01..03). Счётчик обновляется и через polling. */
@Injectable({ providedIn: 'root' })
export class NotificationsStore {
  readonly items = signal<Notification[]>([]);
  readonly total = signal(0);
  readonly loading = signal(false);
  readonly error = signal<ApiProblem | null>(null);
  readonly unreadCount = signal(0);
  readonly unreadOnly = signal(false);
  /** Текущие параметры списка — для пагинатора страницы. */
  readonly query = signal<{ page: number; size: number }>({ page: 0, size: 20 });

  private readonly api = inject(NotificationApi);
  private sequence = 0;

  load(options: { page?: number; size?: number; unreadOnly?: boolean } = {}): void {
    const query: NotificationQuery = {
      page: options.page ?? 0,
      size: options.size ?? 20,
      unreadOnly: options.unreadOnly ?? this.unreadOnly(),
    };
    this.unreadOnly.set(query.unreadOnly ?? false);
    this.query.set({ page: query.page, size: query.size });
    const request = ++this.sequence;

    this.loading.set(true);
    this.error.set(null);
    this.api
      .list({ ...query, unreadOnly: query.unreadOnly ?? false })
      // Сортировка серверная (createdAt,desc); клиент не отправляет sort.
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (page: Page<Notification>) => {
          if (request !== this.sequence) {
            return;
          }
          this.applyPage(page);
        },
        error: (error: unknown) => {
          if (request !== this.sequence) {
            return;
          }
          this.error.set(toApiProblem(error));
          this.items.set([]);
          this.total.set(0);
        },
      });
  }

  markRead(id: number): Observable<void> {
    return this.api.markRead(id).pipe(
      tap(() => {
        this.items.update((current) =>
          current.map((item) =>
            item.id === id ? { ...item, isRead: true, readAt: new Date().toISOString().slice(0, 19) } : item,
          ),
        );
        this.decrementUnread();
      }),
    );
  }

  markAllRead(): Observable<void> {
    return this.api.markAllRead().pipe(
      tap(() => {
        const now = new Date().toISOString().slice(0, 19);
        this.items.update((current) =>
          current.map((item) => ({ ...item, isRead: true, readAt: item.readAt ?? now })),
        );
        this.unreadCount.set(0);
      }),
    );
  }

  create(body: NotificationCreateRequest): Observable<Notification> {
    return this.api.create(body).pipe(tap(() => this.load(this.currentQuery())));
  }

  setUnreadOnly(unreadOnly: boolean): void {
    this.load({ unreadOnly, page: 0 });
  }

  decrementUnread(): void {
    this.unreadCount.update((value) => Math.max(0, value - 1));
  }

  private applyPage(page: Page<Notification>): void {
    this.items.set(page.content);
    this.total.set(page.totalElements);
  }

  private currentQuery(): NotificationQuery {
    return { page: 0, size: 20, unreadOnly: this.unreadOnly() };
  }
}
