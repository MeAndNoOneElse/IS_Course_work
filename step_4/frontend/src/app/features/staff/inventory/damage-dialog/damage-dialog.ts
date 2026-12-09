import { Component, OnInit, inject, input, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize } from 'rxjs';

import { InventoryApi } from '@api/inventory.api';
import { ErrorMapper } from '@core/errors/error-mapper';
import { RU } from '@core/i18n/ru';
import { ToastService } from '@core/services/toast.service';
import type { ApiProblem } from '@models/api.model';
import type { RepairRequest } from '@models/repair.model';
import type { InventoryItem } from '@models/inventory.model';
import type { RepairCenter } from '@models/catalog.model';
import { DialogShell } from '@shared/ui/dialog-shell/dialog-shell';

/** Фиксация повреждения (U009, FR-UI-INV-04, `POST /inventory/{id}/damage`). */
@Component({
  selector: 'gp-damage-dialog',
  standalone: true,
  imports: [DialogShell, ReactiveFormsModule],
  templateUrl: './damage-dialog.html',
  styleUrl: './damage-dialog.scss',
})
export class DamageDialog implements OnInit {
  readonly inventory = input.required<InventoryItem>();
  readonly repairCenters = input.required<RepairCenter[]>();
  readonly created = output<RepairRequest>();
  readonly closed = output<void>();

  protected readonly ru = RU;

  private readonly api = inject(InventoryApi);
  private readonly toast = inject(ToastService);
  private readonly mapper = inject(ErrorMapper);
  private readonly fb = inject(FormBuilder);

  protected readonly form = this.fb.nonNullable.group({
    description: this.fb.nonNullable.control('', [
      Validators.required,
      Validators.maxLength(2000),
    ]),
    repairCenterId: this.fb.control<number | null>(null),
  });

  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly errorDetail = signal<string | null>(null);

  ngOnInit(): void {
    // fixes #17: пункт ремонта НЕ обязателен — по умолчанию «Не выбран».
    this.form.controls.repairCenterId.setValue(null, { emitEvent: false });
  }

  protected close(): void {
    this.closed.emit();
  }

  protected async submit(): Promise<void> {
    this.form.markAllAsTouched();
    this.errorMessage.set(null);
    this.errorDetail.set(null);

    if (this.form.invalid || this.submitting()) {
      return;
    }

    const value = this.form.getRawValue();
    this.submitting.set(true);
    this.api
      .reportDamage(this.inventory().id, {
        description: value.description.trim(),
        repairCenterId: value.repairCenterId ?? undefined,
      })
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: (request) => {
          this.toast.success('Повреждение зафиксировано');
          this.created.emit(request);
          this.closed.emit();
        },
        error: (error: unknown) => this.onError(error),
      });
  }

  private onError(error: unknown): void {
    const problem = toProblem(error, 'Не удалось зафиксировать повреждение');
    const presentation = this.mapper.present(problem);
    this.errorMessage.set(
      problem.status === 409
        ? 'По этому предмету уже есть открытая заявка или предмет недоступен'
        : presentation.message,
    );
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
