import { Component, inject, input, output, signal } from '@angular/core';
import { finalize } from 'rxjs';

import { RU } from '@core/i18n/ru';
import type { RepairRequest } from '@models/repair.model';
import { DialogShell } from '@shared/ui/dialog-shell/dialog-shell';

import { RepairDetailStore } from '../repair-detail.store';

/** Завершение ремонта (U013, FR-UI-REP-03, `POST /repair-requests/{id}/complete`). */
@Component({
  selector: 'gp-complete-repair-dialog',
  standalone: true,
  imports: [DialogShell],
  templateUrl: './complete-repair-dialog.html',
  styleUrl: './complete-repair-dialog.scss',
})
export class CompleteRepairDialog {
  readonly repair = input.required<RepairRequest>();
  readonly completed = output<RepairRequest>();
  readonly closed = output<void>();

  protected readonly ru = RU;

  private readonly store = inject(RepairDetailStore);
  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);

  protected close(): void {
    this.closed.emit();
  }

  protected confirmComplete(): void {
    if (this.submitting()) {
      return;
    }
    this.submitting.set(true);
    this.errorMessage.set(null);
    this.store
      .complete(this.repair().id)
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: (request) => {
          this.completed.emit(request);
          this.closed.emit();
        },
        error: (error: unknown) => {
          const problem = (error ?? {}) as { status?: number; detail?: string };
          this.errorMessage.set(
            problem.status === 409
              ? 'Заявка уже завершена или отменена'
              : (problem.detail ?? 'Не удалось завершить ремонт'),
          );
        },
      });
  }
}
