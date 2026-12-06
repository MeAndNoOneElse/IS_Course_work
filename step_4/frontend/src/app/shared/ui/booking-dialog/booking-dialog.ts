import { Component, effect, inject, input, output, signal } from '@angular/core';
import { finalize } from 'rxjs';

import { BookingApi } from '@api/booking.api';
import { SessionService } from '@core/auth/session.service';
import { ErrorMapper } from '@core/errors/error-mapper';
import { RU } from '@core/i18n/ru';
import { ToastService } from '@core/services/toast.service';
import { DateUtil } from '@core/util/date.util';
import type { ApiProblem } from '@models/api.model';
import type { Booking } from '@models/booking.model';

import { DialogShell } from '../dialog-shell/dialog-shell';

@Component({
  selector: 'gp-booking-dialog',
  standalone: true,
  imports: [DialogShell],
  templateUrl: './booking-dialog.html',
  styleUrl: './booking-dialog.scss',
})
export class BookingDialog {
  readonly inventoryId = input.required<number>();
  readonly start = input<string | null>(null);
  readonly end = input<string | null>(null);
  readonly visible = input(false);
  readonly visibleChange = output<boolean>();
  readonly created = output<Booking>();

  private readonly bookingApi = inject(BookingApi);
  private readonly session = inject(SessionService);
  private readonly toast = inject(ToastService);
  private readonly mapper = inject(ErrorMapper);

  protected readonly startModel = signal('');
  protected readonly endModel = signal('');
  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);

  constructor() {
    effect(() => {
      this.startModel.set(this.toInputValue(this.start()));
    });
    effect(() => {
      this.endModel.set(this.toInputValue(this.end()));
    });
    effect(() => {
      if (this.visible()) {
        this.errorMessage.set(null);
      }
    });
  }

  protected onStartInput(event: Event): void {
    this.startModel.set(this.readInput(event));
  }

  protected onEndInput(event: Event): void {
    this.endModel.set(this.readInput(event));
  }

  protected close(): void {
    this.visibleChange.emit(false);
  }

  protected submit(): void {
    if (!this.session.isAuthenticated()) {
      this.errorMessage.set('Войдите, чтобы забронировать инвентарь');
      return;
    }

    const start = DateUtil.toApiDateTime(this.startModel());
    const end = DateUtil.toApiDateTime(this.endModel());
    if (!start || !end) {
      this.errorMessage.set('Укажите даты начала и окончания');
      return;
    }
    if (end <= start) {
      this.errorMessage.set('Окончание должно быть позже начала');
      return;
    }

    this.submitting.set(true);
    this.bookingApi
      .create({ inventoryId: this.inventoryId(), start, end })
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: (booking) => {
          this.toast.success(RU.messages.bookingCreated);
          this.created.emit(booking);
          this.visibleChange.emit(false);
        },
        error: (problem: ApiProblem) => {
          const presentation = this.mapper.present(problem);
          this.errorMessage.set(presentation.message);
          this.toast.error(presentation.message, presentation.detail, presentation.code);
        },
      });
  }

  private toInputValue(value: string | null): string {
    if (!value) {
      return '';
    }
    return value.slice(0, 16);
  }

  private readInput(event: Event): string {
    const target = event.target;
    return target instanceof HTMLInputElement ? target.value : '';
  }
}
