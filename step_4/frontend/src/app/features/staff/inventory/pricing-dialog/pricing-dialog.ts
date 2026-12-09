import { Component, inject, input, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize } from 'rxjs';

import { InventoryApi } from '@api/inventory.api';
import { ErrorMapper } from '@core/errors/error-mapper';
import { RU } from '@core/i18n/ru';
import { ToastService } from '@core/services/toast.service';
import type { ApiProblem } from '@models/api.model';
import type { Spot } from '@models/catalog.model';
import type { InventoryItem } from '@models/inventory.model';
import { DialogShell } from '@shared/ui/dialog-shell/dialog-shell';

/** Тариф на точке (FR-UI-INV-07, `PUT /inventory/{id}/pricing`) — только MANAGER. */
@Component({
  selector: 'gp-pricing-dialog',
  standalone: true,
  imports: [DialogShell, ReactiveFormsModule],
  templateUrl: './pricing-dialog.html',
  styleUrl: './pricing-dialog.scss',
})
export class PricingDialog {
  readonly inventory = input.required<InventoryItem>();
  readonly spots = input.required<Spot[]>();
  readonly saved = output<void>();
  readonly closed = output<void>();

  protected readonly ru = RU;

  private readonly api = inject(InventoryApi);
  private readonly toast = inject(ToastService);
  private readonly mapper = inject(ErrorMapper);
  private readonly fb = inject(FormBuilder);

  protected readonly form = this.fb.nonNullable.group({
    spotId: this.fb.nonNullable.control<number | null>(null, Validators.required),
    price: this.fb.nonNullable.control<number | null>(null, [
      Validators.required,
      Validators.min(0),
    ]),
  });

  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly errorDetail = signal<string | null>(null);

  protected close(): void {
    this.closed.emit();
  }

  protected submit(): void {
    this.form.markAllAsTouched();
    this.errorMessage.set(null);
    this.errorDetail.set(null);

    if (this.form.invalid || this.submitting()) {
      return;
    }

    const value = this.form.getRawValue();
    if (value.price === null || value.spotId === null) {
      return;
    }

    this.submitting.set(true);
    this.api
      .setPricing(this.inventory().id, { spotId: value.spotId, price: value.price })
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: () => {
          this.toast.success('Тариф сохранён');
          this.saved.emit();
          this.closed.emit();
        },
        error: (error: unknown) => this.onError(error),
      });
  }

  private onError(error: unknown): void {
    const problem = toProblem(error, 'Не удалось сохранить тариф');
    const presentation = this.mapper.present(problem);
    this.errorMessage.set(presentation.message);
    this.errorDetail.set(problem.detail ?? null);
    this.toast.error(presentation.message, presentation.detail, presentation.code);
  }
}

function toProblem(error: unknown, fallback: string): ApiProblem {
  if (error && typeof error === 'object' && 'status' in error) {
    return error as ApiProblem;
  }
  return { status: 0, code: 'UNKNOWN', detail: fallback, errors: [], network: false };
}
