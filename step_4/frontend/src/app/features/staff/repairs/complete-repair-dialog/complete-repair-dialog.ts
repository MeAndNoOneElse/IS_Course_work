import { Component, OnInit, inject, input, output, signal } from '@angular/core';
import {
  FormBuilder,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { finalize, switchMap } from 'rxjs';

import { RU } from '@core/i18n/ru';
import type { RepairRequest } from '@models/repair.model';
import { toApiProblem } from '@features/public/api-problem.util';
import { DialogShell } from '@shared/ui/dialog-shell/dialog-shell';

import { RepairDetailStore } from '../repair-detail.store';

/**
 * Завершение ремонта (U013, FR-UI-REP-03, `POST /repair-requests/{id}/complete`).
 * fixes #1: стоимость ремонта задаётся перед завершением (PATCH `price`),
 * после чего заявка закрывается; расход попадает в финансовые показатели.
 */
@Component({
  selector: 'gp-complete-repair-dialog',
  standalone: true,
  imports: [DialogShell, ReactiveFormsModule],
  templateUrl: './complete-repair-dialog.html',
  styleUrl: './complete-repair-dialog.scss',
})
export class CompleteRepairDialog implements OnInit {
  readonly repair = input.required<RepairRequest>();
  readonly completed = output<RepairRequest>();
  readonly closed = output<void>();

  protected readonly ru = RU;

  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);

  private readonly store = inject(RepairDetailStore);
  private readonly fb = inject(FormBuilder);

  protected readonly form = this.fb.nonNullable.group({
    price: this.fb.nonNullable.control<number | null>(0, {
      validators: [Validators.required, Validators.min(0)],
    }),
  });

  ngOnInit(): void {
    // Цена предзаполняется на этапе OnInit: input.required недоступен в конструкторе.
    this.form.controls.price.setValue(this.repair().price ?? 0, { emitEvent: false });
  }

  protected close(): void {
    this.closed.emit();
  }

  protected confirmComplete(): void {
    if (this.submitting()) {
      return;
    }
    this.form.markAllAsTouched();
    this.errorMessage.set(null);

    if (this.form.invalid) {
      this.errorMessage.set('Укажите корректную стоимость ремонта');
      return;
    }

    const price = this.form.getRawValue().price ?? 0;
    const currentPrice = this.repair().price ?? 0;
    const repairId = this.repair().id;

    this.submitting.set(true);

    // fixes #1: цена сохраняется отдельным PATCH (presence-контракт), затем завершение.
    const complete$ = price === currentPrice
      ? this.store.complete(repairId)
      : this.store.update(repairId, { price }).pipe(
          switchMap(() => this.store.complete(repairId)),
        );

    complete$
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: (request) => {
          this.completed.emit(request);
          this.closed.emit();
        },
        error: (error: unknown) => {
          const problem = toApiProblem(error);
          this.errorMessage.set(
            problem.status === 409
              ? 'Заявка уже завершена или отменена'
              : (problem.detail ?? 'Не удалось завершить ремонт'),
          );
        },
      });
  }
}
