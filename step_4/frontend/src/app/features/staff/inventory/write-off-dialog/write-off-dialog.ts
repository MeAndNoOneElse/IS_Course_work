import { Component, inject, input, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize } from 'rxjs';

import { InventoryApi } from '@api/inventory.api';
import { ErrorMapper } from '@core/errors/error-mapper';
import { ENUM_LABELS } from '@core/i18n/enum-labels';
import { RU } from '@core/i18n/ru';
import { DataInvalidationService } from '@core/services/data-invalidation.service';
import { ConfirmService } from '@core/services/confirm.service';
import { ToastService } from '@core/services/toast.service';
import type { ApiProblem } from '@models/api.model';
import type { WriteOffReason } from '@models/enums';
import type { InventoryItem } from '@models/inventory.model';
import { DialogShell } from '@shared/ui/dialog-shell/dialog-shell';

interface ReasonOption {
  value: WriteOffReason;
  label: string;
}

const REASON_OPTIONS: ReasonOption[] = [
  { value: 'OVER_WORN', label: ENUM_LABELS['writeOffReason']['OVER_WORN'] },
  { value: 'BROKEN_BEYOND_REPAIR', label: ENUM_LABELS['writeOffReason']['BROKEN_BEYOND_REPAIR'] },
  { value: 'LOST', label: ENUM_LABELS['writeOffReason']['LOST'] },
  { value: 'EXPIRED', label: ENUM_LABELS['writeOffReason']['EXPIRED'] },
];

/** Списание (U014, FR-UI-INV-08, `POST /inventory/{id}/write-off`) — только MANAGER. */
@Component({
  selector: 'gp-write-off-dialog',
  standalone: true,
  imports: [DialogShell, ReactiveFormsModule],
  templateUrl: './write-off-dialog.html',
  styleUrl: './write-off-dialog.scss',
})
export class WriteOffDialog {
  readonly inventory = input.required<InventoryItem>();
  readonly writtenOff = output<void>();
  readonly closed = output<void>();

  protected readonly ru = RU;
  protected readonly reasonOptions = REASON_OPTIONS;

  private readonly api = inject(InventoryApi);
  private readonly toast = inject(ToastService);
  private readonly mapper = inject(ErrorMapper);
  private readonly invalidation = inject(DataInvalidationService);
  private readonly confirm = inject(ConfirmService);
  private readonly fb = inject(FormBuilder);

  protected readonly form = this.fb.nonNullable.group({
    reason: this.fb.nonNullable.control<WriteOffReason | null>(null, Validators.required),
    exploitationDays: this.fb.control<number | null>(null, [Validators.min(0)]),
  });

  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly errorDetail = signal<string | null>(null);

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

    const confirmed = await this.confirm.confirm({
      header: 'Списание инвентаря',
      message:
        'Списание снимет предмет с остатков и удалит будущие брони. Действие необратимо.',
      acceptLabel: 'Списать',
      rejectLabel: RU.common.cancel,
      destructive: true,
    });
    if (!confirmed) {
      return;
    }

    const value = this.form.getRawValue();
    if (value.reason === null) {
      return;
    }

    this.submitting.set(true);
    this.api
      .writeOff(this.inventory().id, {
        reason: value.reason,
        exploitationDays: value.exploitationDays ?? undefined,
      })
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: () => {
          this.toast.success('Предмет списан');
          this.invalidation.invalidate('inventory', 'analytics');
          this.writtenOff.emit();
          this.closed.emit();
        },
        error: (error: unknown) => this.onError(error),
      });
  }

  private onError(error: unknown): void {
    const problem = toProblem(error, 'Не удалось списать предмет');
    const presentation = this.mapper.present(problem);
    this.errorMessage.set(
      problem.status === 409
        ? 'Нельзя списать: предмет в аренде, в перевозке или уже списан'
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
