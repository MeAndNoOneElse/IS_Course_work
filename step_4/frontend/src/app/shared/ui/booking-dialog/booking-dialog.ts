import { HttpErrorResponse } from '@angular/common/http';
import {
  Component,
  computed,
  effect,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import {
  AbstractControl,
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { finalize } from 'rxjs';

import { BookingApi } from '@api/booking.api';
import { SessionService } from '@core/auth/session.service';
import { ErrorMapper } from '@core/errors/error-mapper';
import { parseProblemBody } from '@core/http/problem-parser';
import { RU } from '@core/i18n/ru';
import { FormatService } from '@core/services/format.service';
import { ToastService } from '@core/services/toast.service';
import { DateUtil } from '@core/util/date.util';
import type { ApiProblem } from '@models/api.model';
import type { Booking } from '@models/booking.model';

import { DialogShell } from '../dialog-shell/dialog-shell';

function isApiProblem(value: unknown): value is ApiProblem {
  if (typeof value !== 'object' || value === null) {
    return false;
  }
  const candidate = value as Partial<ApiProblem>;
  return (
    typeof candidate.status === 'number' &&
    typeof candidate.code === 'string' &&
    Array.isArray(candidate.errors)
  );
}

function toApiProblem(error: unknown): ApiProblem {
  if (isApiProblem(error)) {
    return error;
  }
  if (error instanceof HttpErrorResponse) {
    return parseProblemBody(error.error, error.status);
  }
  return {
    status: 0,
    code: 'UNKNOWN',
    detail: 'Не удалось выполнить операцию. Попробуйте позже.',
    errors: [],
    network: false,
  };
}

const END_AFTER_START_MESSAGE = 'Время окончания должно быть позже начала';
const REQUIRED_MESSAGE = 'Укажите даты начала и окончания';
const START_IN_PAST_MESSAGE = 'Время начала не может быть в прошлом';

function startNotPast(control: AbstractControl): ValidationErrors | null {
  const value: unknown = control.value;
  if (typeof value !== 'string' || value.length === 0) {
    return null;
  }
  const date = DateUtil.parseApiDateTime(value);
  if (!date) {
    return { invalidDate: true };
  }
  return date.getTime() < Date.now() ? { startInPast: true } : null;
}

function endAfterStart(group: AbstractControl): ValidationErrors | null {
  const startValue: unknown = group.get('start')?.value;
  const endValue: unknown = group.get('end')?.value;
  if (typeof startValue !== 'string' || typeof endValue !== 'string') {
    return null;
  }
  if (startValue.length === 0 || endValue.length === 0) {
    return null;
  }
  const start = DateUtil.parseApiDateTime(startValue);
  const end = DateUtil.parseApiDateTime(endValue);
  if (!start || !end) {
    return null;
  }
  return end.getTime() > start.getTime() ? null : { endBeforeStart: true };
}

function toInputValue(value: string | null): string {
  return value ? value.slice(0, 16) : '';
}

@Component({
  selector: 'gp-booking-dialog',
  standalone: true,
  imports: [DialogShell, ReactiveFormsModule],
  templateUrl: './booking-dialog.html',
  styleUrl: './booking-dialog.scss',
})
export class BookingDialog {
  readonly inventoryId = input.required<number>();
  /** fixes #3: название конкретного инвентаря вместо «Предмет #N». */
  readonly typeName = input<string | null | undefined>(null);
  readonly start = input<string | null>(null);
  readonly end = input<string | null>(null);
  readonly visible = input(false);
  readonly visibleChange = output<boolean>();
  readonly created = output<Booking>();
  readonly stale = output<void>();

  private readonly bookingApi = inject(BookingApi);
  private readonly session = inject(SessionService);
  private readonly toast = inject(ToastService);
  private readonly mapper = inject(ErrorMapper);

  protected readonly form = new FormGroup(
    {
      start: new FormControl('', {
        nonNullable: true,
        validators: [Validators.required, startNotPast],
      }),
      end: new FormControl('', {
        nonNullable: true,
        validators: [Validators.required],
      }),
    },
    { validators: [endAfterStart] },
  );

  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly errorDetail = signal<string | null>(null);
  protected readonly errorFields = signal<string[]>([]);

  protected readonly endAfterStartMessage = END_AFTER_START_MESSAGE;
  protected readonly requiredMessage = REQUIRED_MESSAGE;
  protected readonly startInPastMessage = START_IN_PAST_MESSAGE;

  private readonly format = inject(FormatService);
  protected readonly startLabel = computed(() => this.format.dateTime(this.start()));
  protected readonly endLabel = computed(() => this.format.dateTime(this.end()));

  constructor() {
    effect(() => {
      const start = toInputValue(this.start());
      const end = toInputValue(this.end());
      this.form.setValue({ start, end }, { emitEvent: false });
    });

    effect(() => {
      if (this.visible()) {
        this.clearErrors();
      }
    });
  }

  protected get showEndAfterStart(): boolean {
    const { start, end } = this.form.controls;
    return this.form.hasError('endBeforeStart') && (start.touched || end.touched);
  }

  protected get showStartInPast(): boolean {
    const start = this.form.controls.start;
    return start.hasError('startInPast') && start.touched;
  }

  protected get showRequired(): boolean {
    const { start, end } = this.form.controls;
    return (start.hasError('required') || end.hasError('required')) && (start.touched || end.touched);
  }

  protected close(): void {
    this.visibleChange.emit(false);
  }

  protected submit(): void {
    if (this.submitting()) {
      return;
    }

    this.form.markAllAsTouched();
    this.clearErrors();

    if (!this.session.isAuthenticated()) {
      this.errorMessage.set('Войдите, чтобы забронировать инвентарь');
      return;
    }

    if (this.form.invalid) {
      return;
    }

    const value = this.form.getRawValue();
    const start = DateUtil.toApiDateTime(value.start);
    const end = DateUtil.toApiDateTime(value.end);
    if (!start || !end) {
      this.errorMessage.set(REQUIRED_MESSAGE);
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
        error: (error: unknown) => this.onError(error),
      });
  }

  private onError(error: unknown): void {
    const problem: ApiProblem = toApiProblem(error);
    const presentation = this.mapper.present(problem);

    this.errorMessage.set(presentation.message || 'Не удалось создать бронь');
    this.errorDetail.set(problem.detail || null);
    this.errorFields.set(Object.values(presentation.fieldErrors));
    this.toast.error(presentation.message, presentation.detail, presentation.code);

    if (problem.status === 409 || problem.status === 404) {
      this.stale.emit();
    }
  }

  private clearErrors(): void {
    this.errorMessage.set(null);
    this.errorDetail.set(null);
    this.errorFields.set([]);
  }
}
