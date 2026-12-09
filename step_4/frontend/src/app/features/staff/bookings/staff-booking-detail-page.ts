import { Component, DestroyRef, OnInit, computed, effect, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';
import { finalize } from 'rxjs';
import { FormsModule } from '@angular/forms';

import { BookingApi } from '@api/booking.api';
import { ErrorMapper } from '@core/errors/error-mapper';
import { RU } from '@core/i18n/ru';
import { SessionService } from '@core/auth/session.service';
import { ConfirmService } from '@core/services/confirm.service';
import { ToastService } from '@core/services/toast.service';
import { PageTitleService } from '@core/services/page-title.service';
import type { ApiProblem } from '@models/api.model';
import type { Booking } from '@models/booking.model';
import { toApiProblem } from '@features/public/api-problem.util';
import { MoneyPipe } from '@shared/pipes/money.pipe';
import { RuDatePipe } from '@shared/pipes/ru-date.pipe';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { LoadingSkeleton } from '@shared/ui/loading-skeleton/loading-skeleton';
import { PageHeader } from '@shared/ui/page-header/page-header';
import { StatusBadge } from '@shared/ui/status-badge/status-badge';

import { IssueRentDialog } from './issue-rent-dialog/issue-rent-dialog';
import { StaffBookingsStore } from './staff-bookings.store';

@Component({
  selector: 'gp-staff-booking-detail-page',
  standalone: true,
  imports: [
    PageHeader,
    LoadingSkeleton,
    ErrorPanel,
    StatusBadge,
    RuDatePipe,
    MoneyPipe,
    FormsModule,
    IssueRentDialog,
  ],
  templateUrl: './staff-booking-detail-page.html',
  styleUrl: './staff-booking-detail-page.scss',
})
export class StaffBookingDetailPage implements OnInit {
  protected readonly ru = RU;

  protected readonly item = signal<Booking | null>(null);
  protected readonly loading = signal(false);
  protected readonly error = signal<ApiProblem | null>(null);
  protected readonly cancelling = signal(false);
  /** fixes #4: сообщение клиенту при отмене брони. */
  protected readonly cancelMessage = signal('');
  protected readonly cancelDialogOpen = signal(false);
  protected readonly issueDialogOpen = signal(false);

  protected readonly store = inject(StaffBookingsStore);
  protected readonly session = inject(SessionService);

  private readonly api = inject(BookingApi);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly confirm = inject(ConfirmService);
  private readonly toast = inject(ToastService);
  private readonly errorMapper = inject(ErrorMapper);
  private readonly titles = inject(PageTitleService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly notFinished = computed(() => this.item()?.status !== 'FINISHED');

  /** Кнопка «Выдать»: только для точки сотрудника (менеджер видит всегда). */
  protected readonly canIssue = computed(() => {
    const booking = this.item();
    if (!booking || (booking.spotId ?? null) === null) {
      return false;
    }
    if (this.session.isManager()) {
      return true;
    }
    const userSpotId = this.session.user()?.spotId ?? null;
    return userSpotId !== null && userSpotId === booking.spotId;
  });

  protected readonly spotMissing = computed(() => {
    const booking = this.item();
    return booking !== null && !this.canIssue() && (booking.spotId ?? null) === null;
  });

  constructor() {
    // 403 при загрузке -> страница «Недостаточно прав» (§3.3 Requirements).
    effect(() => {
      const problem = this.store.error();
      if (problem && this.errorMapper.present(problem).action === 'forbidden') {
        void this.router.navigate(['/forbidden']);
      }
    });
  }

  ngOnInit(): void {
    this.route.paramMap
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((params) => this.load(Number(params.get('id'))));
  }

  protected onIssueIssued(rentId: number): void {
    this.issueDialogOpen.set(false);
    void this.router.navigate(['/app/rents', rentId]);
  }

  protected async onCancel(): Promise<void> {
    const booking = this.item();
    if (!booking || this.cancelling() || booking.status === 'FINISHED') {
      return;
    }

    this.cancelMessage.set('');
    this.cancelDialogOpen.set(true);
  }

  protected cancelConfirmed(): void {
    const booking = this.item();
    if (!booking || this.cancelling()) {
      return;
    }

    this.cancelling.set(true);
    this.cancelDialogOpen.set(false);
    this.api
      .cancel(booking.id, this.cancelMessage())
      .pipe(finalize(() => this.cancelling.set(false)))
      .subscribe({
        next: () => {
          this.toast.success(RU.messages.bookingCancelled);
          void this.router.navigate(['/app/bookings']);
        },
        error: (error: unknown) => {
          const problem = toApiProblem(error);
          const presentation = this.errorMapper.present(problem);
          this.toast.error(presentation.message, presentation.detail, presentation.code);
          this.reload();
        },
      });
  }

  protected retry(): void {
    this.reload();
  }

  protected backToList(): void {
    void this.router.navigate(['/app/bookings']);
  }

  protected userSpotId(): number | null {
    return this.session.user()?.spotId ?? null;
  }

  private onProblem(problem: ApiProblem | null): void {
    if (problem && this.errorMapper.present(problem).action === 'forbidden') {
      void this.router.navigate(['/forbidden']);
    }
  }

  private load(id: number): void {
    this.loading.set(true);
    this.error.set(null);

    this.api
      .get(id)
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (booking) => {
          this.item.set(booking);
          this.titles.set(`Бронь №${booking.id}`);
        },
        error: (error: unknown) => {
          const problem = toApiProblem(error);
          this.error.set(problem);
          this.onProblem(problem);
        },
      });
  }

  private reload(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (id) {
      this.load(Number(id));
    }
  }
}
