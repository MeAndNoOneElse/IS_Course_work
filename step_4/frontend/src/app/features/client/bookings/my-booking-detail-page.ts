import { Component, DestroyRef, OnInit, inject, signal, computed } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';
import { finalize } from 'rxjs';

import { BookingApi } from '@api/booking.api';
import { ErrorMapper } from '@core/errors/error-mapper';
import { RU } from '@core/i18n/ru';
import { ToastService } from '@core/services/toast.service';
import { PageTitleService } from '@core/services/page-title.service';
import type { ApiProblem } from '@models/api.model';
import type { Booking } from '@models/booking.model';
import { toApiProblem } from '@features/public/api-problem.util';
import { MoneyPipe } from '@shared/pipes/money.pipe';
import { RuDatePipe } from '@shared/pipes/ru-date.pipe';
import { EmptyState } from '@shared/ui/empty-state/empty-state';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { LoadingSkeleton } from '@shared/ui/loading-skeleton/loading-skeleton';
import { PageHeader } from '@shared/ui/page-header/page-header';
import { StatusBadge } from '@shared/ui/status-badge/status-badge';
import { FormsModule } from '@angular/forms';

const CANCELLED_CONFLICT_MESSAGE = 'Бронь уже началась — отмена невозможна';

@Component({
  selector: 'gp-my-booking-detail-page',
  standalone: true,
  imports: [
    PageHeader,
    LoadingSkeleton,
    EmptyState,
    ErrorPanel,
    StatusBadge,
    RuDatePipe,
    MoneyPipe,
    FormsModule,
  ],
  templateUrl: './my-booking-detail-page.html',
  styleUrl: './my-booking-detail-page.scss',
})
export class MyBookingDetailPage implements OnInit {
  protected readonly ru = RU;

  protected readonly item = signal<Booking | null>(null);
  protected readonly loading = signal(false);
  protected readonly error = signal<ApiProblem | null>(null);
  protected readonly conflictMessage = signal<string | null>(null);
  protected readonly cancelling = signal(false);
  /** fixes #4: сообщение сотруднику при отмене брони. */
  protected readonly cancelMessage = signal('');
  protected readonly cancelDialogOpen = signal(false);

  private readonly api = inject(BookingApi);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly toast = inject(ToastService);
  private readonly errorMapper = inject(ErrorMapper);
  private readonly titles = inject(PageTitleService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly canCancel = computed(() => this.item()?.status === 'UPCOMING');

  ngOnInit(): void {
    this.route.paramMap
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((params) => this.load(Number(params.get('id'))));
  }

  protected onProblem(problem: ApiProblem): void {
    const presentation = this.errorMapper.present(problem);
    if (presentation.action === 'forbidden') {
      void this.router.navigate(['/forbidden']);
    }
  }

  protected async onCancel(): Promise<void> {
    const booking = this.item();
    if (!booking || this.cancelling()) {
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
          void this.router.navigate(['/my/bookings']);
        },
        error: (error: unknown) => this.onCancelError(error),
      });
  }

  protected retry(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (id) {
      this.load(Number(id));
    }
  }

  protected backToList(): void {
    void this.router.navigate(['/my/bookings']);
  }

  private onCancelError(error: unknown): void {
    const problem = toApiProblem(error);
    const presentation = this.errorMapper.present(problem);

    if (problem.code === 'BOOKING_CONFLICT') {
      this.conflictMessage.set(CANCELLED_CONFLICT_MESSAGE);
      this.toast.warn(CANCELLED_CONFLICT_MESSAGE, problem.detail);
      this.refetchCurrent();
      return;
    }

    this.conflictMessage.set(null);
    this.error.set(problem);
    this.toast.error(presentation.message, presentation.detail, presentation.code);
  }

  private refetchCurrent(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (id) {
      this.load(Number(id));
    }
  }

  private load(id: number): void {
    this.loading.set(true);
    this.error.set(null);
    this.conflictMessage.set(null);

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
}
