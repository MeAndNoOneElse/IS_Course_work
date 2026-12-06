import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { finalize } from 'rxjs';

import { RU } from '@core/i18n/ru';
import { NotificationPollingService } from '@core/services/notification-polling.service';
import { SessionService } from '@core/auth/session.service';
import { EmployeeApi } from '@api/employee.api';
import { compactParams, parsePage, parsePageSize } from '@core/util/query.util';
import type { Employee } from '@models/employee.model';
import { RuDatePipe } from '@shared/pipes/ru-date.pipe';
import { EmptyState } from '@shared/ui/empty-state/empty-state';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { LoadingSkeleton } from '@shared/ui/loading-skeleton/loading-skeleton';
import { PageHeader } from '@shared/ui/page-header/page-header';

import { NotificationsStore } from './notifications.store';
import { CreateNotificationDialog } from './notification-create-dialog/notification-create-dialog';

@Component({
  selector: 'gp-notifications-page',
  standalone: true,
  imports: [
    PageHeader,
    LoadingSkeleton,
    ErrorPanel,
    EmptyState,
    RuDatePipe,
    FormsModule,
    CreateNotificationDialog,
  ],
  templateUrl: './notifications-page.html',
  styleUrl: './notifications-page.scss',
})
export class NotificationsPage implements OnInit {
  protected readonly ru = RU;

  protected readonly store = inject(NotificationsStore);
  protected readonly polling = inject(NotificationPollingService);
  protected readonly session = inject(SessionService);
  private readonly employeesApi = inject(EmployeeApi);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  protected readonly employees = signal<Employee[]>([]);
  protected readonly createOpen = signal(false);
  protected readonly unreadOnly = signal(false);

  ngOnInit(): void {
    const params = this.route.snapshot.queryParamMap;
    const unreadOnly = params.get('unreadOnly') === 'true';
    this.unreadOnly.set(unreadOnly);
    this.store.load({
      page: parsePage(params.get('page')),
      size: parsePageSize(params.get('size')),
      unreadOnly,
    });

    this.loadEmployees();
  }

  protected canCreate(): boolean {
    // Роль MANAGER: POST /notifications только для менеджера.
    return this.session.isManager();
  }

  protected toggleUnreadOnly(value: boolean): void {
    this.unreadOnly.set(value);
    this.store.setUnreadOnly(value);
    this.syncUrl({ unreadOnly: value });
  }

  protected onPageChange(event: { page: number; size: number }): void {
    this.store.load({ page: event.page, size: event.size });
    this.syncUrl({ page: event.page, size: event.size });
  }  protected onMarkRead(id: number): void {
    this.store.markRead(id).subscribe({
      next: () => this.polling.refreshNow(),
      error: () => this.store.load({ unreadOnly: this.store.unreadOnly() }),
    });
  }

  protected onMarkAllRead(): void {
    this.store.markAllRead().subscribe({
      next: () => this.polling.refreshNow(),
    });
  }

  protected onCreated(): void {
    this.createOpen.set(false);
    this.store.load({ unreadOnly: this.store.unreadOnly() });
    this.polling.refreshNow();
  }

  protected refresh(): void {
    this.store.load({ unreadOnly: this.store.unreadOnly() });
  }

  private loadEmployees(): void {
    if (!this.canCreate()) {
      return;
    }
    this.employeesApi
      .list({ page: 0, size: 100 })
      .pipe(finalize(() => undefined))
      .subscribe({
        next: (page) => this.employees.set(page.content),
        error: () => this.employees.set([]),
      });
  }

  private syncUrl(query: Record<string, string | number | boolean | null>): void {
    void this.router.navigate([], {
      queryParams: compactParams(query),
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  }
}
