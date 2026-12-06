import {
  Component,
  OnInit,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize } from 'rxjs';

import { ErrorMapper } from '@core/errors/error-mapper';
import { RU } from '@core/i18n/ru';
import { DateUtil } from '@core/util/date.util';
import { ToastService } from '@core/services/toast.service';
import type { ApiProblem } from '@models/api.model';
import type { Booking } from '@models/booking.model';
import type { Rent } from '@models/rent.model';
import { RuDatePipe } from '@shared/pipes/ru-date.pipe';
import { DialogShell } from '@shared/ui/dialog-shell/dialog-shell';

import { StaffBookingsStore } from '../staff-bookings.store';

const FOREIGN_SPOT_MESSAGE =
  'Бронь относится к другой точке проката — выдача недоступна';

/**
 * Диалог выдачи инвентаря из брони (U017, FR-UI-EBKG-03).
 * Client/inventory/spot — только чтение, из брони; отдельного поиска клиентов нет.
 */
@Component({
  selector: 'gp-issue-rent-dialog',
  standalone: true,
  imports: [DialogShell, ReactiveFormsModule, RuDatePipe],
  templateUrl: './issue-rent-dialog.html',
  styleUrl: './issue-rent-dialog.scss',
})
export class IssueRentDialog implements OnInit {
  readonly booking = input.required<Booking>();
  readonly userSpotId = input<number | null>(null);
  readonly issued = output<Rent>();
  readonly closed = output<void>();

  protected readonly ru = RU;

  private readonly store = inject(StaffBookingsStore);
  private readonly toast = inject(ToastService);
  private readonly mapper = inject(ErrorMapper);
  private readonly fb = inject(FormBuilder);

  protected readonly form = this.fb.nonNullable.group({
    durationHours: this.fb.nonNullable.control(1, [
      Validators.required,
      Validators.min(1),
      Validators.max(24 * 30),
      Validators.pattern(/^\d+$/),
    ]),
  });

  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly errorDetail = signal<string | null>(null);

  protected readonly foreignSpot = computed(() => {
    const userSpotId = this.userSpotId();
    const spotId = this.booking().spotId ?? null;
    return userSpotId !== null && spotId !== null && userSpotId !== spotId;
  });

  protected readonly canIssue = computed(
    () => !this.foreignSpot() && (this.booking().spotId ?? null) !== null,
  );

  protected readonly spotMissing = computed(
    () => !this.foreignSpot() && (this.booking().spotId ?? null) === null,
  );

  ngOnInit(): void {
    // Предзаполнение длительности из интервала брони: max(1, ceil((end-start)/1ч)).
    this.form.controls.durationHours.setValue(prefillDuration(this.booking()), {
      emitEvent: false,
    });
  }

  protected close(): void {
    this.closed.emit();
  }

  protected submit(): void {
    this.errorMessage.set(null);
    this.errorDetail.set(null);

    if (!this.canIssue()) {
      this.errorMessage.set(
        this.foreignSpot() ? FOREIGN_SPOT_MESSAGE : 'Точка брони не определена — выдача недоступна',
      );
      return;
    }

    this.form.markAllAsTouched();
    if (this.form.invalid || this.submitting()) {
      return;
    }

    const durationHours = this.form.getRawValue().durationHours;
    const booking = this.booking();

    this.submitting.set(true);
    this.store
      .issueRent(booking, durationHours)
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: (rent) => {
          this.toast.success(RU.messages.rentIssued);
          this.issued.emit(rent);
          this.closed.emit();
        },
        error: (error: unknown) => this.onError(error),
      });
  }

  private onError(error: unknown): void {
    const problem = toProblem(error);
    const presentation = this.mapper.present(problem);
    this.errorMessage.set(presentation.message || 'Не удалось выдать инвентарь');
    this.errorDetail.set(problem.detail ?? null);
    this.toast.error(presentation.message, presentation.detail, presentation.code);
  }
}

function prefillDuration(booking: Booking): number {
  return DateUtil.ceilHours(booking.start, booking.end);
}

function toProblem(error: unknown): ApiProblem {
  if (error && typeof error === 'object' && 'status' in error) {
    return error as ApiProblem;
  }
  return {
    status: 0,
    code: 'UNKNOWN',
    detail: 'Не удалось выдать инвентарь',
    errors: [],
    network: false,
  };
}
