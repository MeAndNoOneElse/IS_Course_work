import { Component, OnInit, computed, inject, input, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize } from 'rxjs';

import { ErrorMapper } from '@core/errors/error-mapper';
import { RU } from '@core/i18n/ru';
import { FormatService } from '@core/services/format.service';
import { ToastService } from '@core/services/toast.service';
import type { ApiProblem } from '@models/api.model';
import type { Rent } from '@models/rent.model';
import type { ReturnRequest, ReturnResponse } from '@models/rent.model';
import { RuDatePipe } from '@shared/pipes/ru-date.pipe';
import { DialogShell } from '@shared/ui/dialog-shell/dialog-shell';

import { StaffRentsStore } from '../staff-rents.store';

/** Диалог приёма возврата (U018, FR-UI-ERNT-03). U019 API не поддержан — обходных действий нет. */
@Component({
  selector: 'gp-return-rent-dialog',
  standalone: true,
  imports: [DialogShell, ReactiveFormsModule, RuDatePipe],
  templateUrl: './return-dialog.html',
  styleUrl: './return-dialog.scss',
})
export class ReturnRentDialog implements OnInit {
  readonly rent = input.required<Rent>();
  readonly returned = output<ReturnResponse>();
  readonly closed = output<void>();

  protected readonly ru = RU;

  private readonly store = inject(StaffRentsStore);
  private readonly toast = inject(ToastService);
  private readonly mapper = inject(ErrorMapper);
  private readonly format = inject(FormatService);
  private readonly fb = inject(FormBuilder);

  protected readonly form = this.fb.nonNullable.group({
    damaged: this.fb.nonNullable.control(false),
    earlyReturn: this.fb.nonNullable.control(false),
    description: this.fb.control('', {
      validators: [Validators.required, Validators.maxLength(2000)],
      nonNullable: false,
    }),
  });

  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly errorDetail = signal<string | null>(null);

  /** fixes #16: флаг досрочного возврата имеет смысл только для активной аренды. */
  protected readonly earlyReturnAvailable = computed(() => this.rent().state === 'ACTIVE');

  ngOnInit(): void {
    // Описание обязательно только при damaged=true.
    this.form.controls.damaged.valueChanges.subscribe((damaged) => {
      const description = this.form.controls.description;
      if (damaged) {
        description.setValidators([Validators.required, Validators.maxLength(2000)]);
      } else {
        description.setValidators([Validators.maxLength(2000)]);
        description.reset('', { emitEvent: false });
      }
      description.updateValueAndValidity({ emitEvent: false });
    });
  }

  protected close(): void {
    this.closed.emit();
  }

  protected submit(): void {
    this.errorMessage.set(null);
    this.errorDetail.set(null);

    const { damaged } = this.form.getRawValue();
    const description = (this.form.getRawValue().description ?? '').trim();

    if (damaged && description.length === 0) {
      this.form.controls.description.markAsTouched();
      this.errorMessage.set('Опишите повреждение');
      return;
    }

    if (this.form.controls.description.invalid && damaged) {
      this.form.controls.description.markAsTouched();
      this.errorMessage.set('Опишите повреждение');
      return;
    }

    if (this.submitting()) {
      return;
    }

    const body = damaged
      ? { damaged: true, description }
      : { damaged: false, description: null };

    if (this.earlyReturnAvailable()) {
      (body as ReturnRequest).earlyReturn = this.form.getRawValue().earlyReturn;
    }

    this.submitting.set(true);
    this.store
      .returnRent(this.rent().id, body)
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: (response) => {
          const paid = response.paidPrice;
          this.toast.success(
            paid == null
              ? RU.messages.rentReturned
              : `${RU.messages.rentReturned}, к оплате ${this.format.money(paid)}`,
          );
          this.returned.emit(response);
          this.closed.emit();
        },
        error: (error: unknown) => this.onError(error),
      });
  }

  private onError(error: unknown): void {
    const problem = toProblem(error);
    const presentation = this.mapper.present(problem);
    const fieldMessages = problem.errors.map((item) => item.message);
    const text = fieldMessages[0] ?? presentation.message;
    this.errorMessage.set(text || 'Не удалось принять возврат');
    this.errorDetail.set(problem.detail ?? null);
    this.toast.error(presentation.message, presentation.detail, presentation.code);
  }
}

function toProblem(error: unknown): ApiProblem {
  if (error && typeof error === 'object' && 'status' in error) {
    return error as ApiProblem;
  }
  return {
    status: 0,
    code: 'UNKNOWN',
    detail: 'Не удалось принять возврат',
    errors: [],
    network: false,
  };
}
