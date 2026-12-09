import { Component, OnInit, inject, input, output, signal } from '@angular/core';
import { FormsModule, ReactiveFormsModule, FormBuilder, Validators } from '@angular/forms';
import { finalize } from 'rxjs';

import { RU } from '@core/i18n/ru';
import { NotificationApi } from '@api/notification.api';
import type { Employee } from '@models/employee.model';
import type { Notification, NotificationCreateRequest } from '@models/notification.model';
import { DialogShell } from '@shared/ui/dialog-shell/dialog-shell';

interface EmployeeOption {
  id: number;
  label: string;
  spotId: number | null;
  spotLabel: string;
}

interface RecipientSpot {
  id: number;
  label: string;
}

type RecipientMode = 'MANUAL' | 'ALL' | 'SPOT';

/**
 * Создание уведомления (FR-UI-NTF-03) — только MANAGER.
 * fixes #15: рассылка «всем сотрудникам» и «сотрудникам точки».
 */
@Component({
  selector: 'gp-create-notification-dialog',
  standalone: true,
  imports: [DialogShell, ReactiveFormsModule, FormsModule],
  templateUrl: './notification-create-dialog.html',
  styleUrl: './notification-create-dialog.scss',
})
export class CreateNotificationDialog implements OnInit {
  readonly employees = input.required<Employee[]>();
  readonly created = output<Notification>();
  readonly closed = output<void>();

  protected readonly ru = RU;

  private readonly api = inject(NotificationApi);
  private readonly fb = inject(FormBuilder);

  protected readonly employeeOptions = signal<EmployeeOption[]>([]);
  protected readonly spots = signal<RecipientSpot[]>([]);
  protected readonly employeeTerm = signal('');
  protected readonly selectedIds = signal<Set<number>>(new Set());
  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);

  /** fixes #15: режим получателей — вручную, всем или по точке. */
  protected readonly mode = signal<RecipientMode>('MANUAL');
  protected readonly spotId = signal<number | null>(null);

  protected readonly form = this.fb.nonNullable.group({
    message: this.fb.nonNullable.control('', [
      Validators.required,
      Validators.maxLength(2000),
    ]),
  });

  ngOnInit(): void {
    const seen = new Map<number, string>();
    this.employeeOptions.set(
      this.employees().map((employee) => {
        if (employee.spotId != null && !seen.has(employee.spotId)) {
          seen.set(employee.spotId, employee.spotAddress ?? `Точка №${employee.spotId}`);
        }
        return {
          id: employee.id,
          label: `${employee.name ?? '(без имени)'} — ${employee.email ?? ''}`,
          spotId: employee.spotId ?? null,
          spotLabel: employee.spotAddress ?? `Точка №${employee.spotId ?? '—'}`,
        };
      }),
    );
    this.spots.set(
      [...seen.entries()].map(([id, label]) => ({ id, label })),
    );
  }

  protected isManual(): boolean {
    return this.mode() === 'MANUAL';
  }

  protected isSpot(): boolean {
    return this.mode() === 'SPOT';
  }

  protected setMode(mode: RecipientMode): void {
    this.mode.set(mode);
    this.errorMessage.set(null);
  }

  protected filteredOptions(): EmployeeOption[] {
    const term = this.employeeTerm().trim().toLocaleLowerCase('ru-RU');
    if (term.length === 0) {
      return this.employeeOptions();
    }
    return this.employeeOptions().filter((option) =>
      option.label.toLocaleLowerCase('ru-RU').includes(term),
    );
  }

  protected spotOptions(): EmployeeOption[] {
    const spotId = this.spotId();
    if (spotId === null) {
      return this.employeeOptions();
    }
    return this.employeeOptions().filter((option) => option.spotId === spotId);
  }

  protected onSpotChange(value: number | null): void {
    this.spotId.set(value);
  }

  protected toggle(id: number, checked: boolean): void {
    this.selectedIds.update((current) => {
      const next = new Set(current);
      if (checked) {
        next.add(id);
      } else {
        next.delete(id);
      }
      return next;
    });
  }

  protected isChecked(id: number): boolean {
    return this.selectedIds().has(id);
  }

  protected recipientEmployeeIds(): number[] {
    if (this.mode() === 'ALL') {
      return this.employeeOptions().map((option) => option.id);
    }
    if (this.isSpot()) {
      return this.spotOptions().map((option) => option.id);
    }
    return [...this.selectedIds()];
  }

  protected close(): void {
    this.closed.emit();
  }

  protected submit(): void {
    this.form.markAllAsTouched();
    this.errorMessage.set(null);

    const message = this.form.getRawValue().message.trim();
    const employeeIds = this.recipientEmployeeIds();

    if (this.isSpot() && this.spotId() === null) {
      this.errorMessage.set('Выберите точку для рассылки');
      return;
    }
    if (employeeIds.length === 0) {
      this.errorMessage.set('Выберите хотя бы одного получателя');
      return;
    }
    if (message.length === 0 || this.submitting()) {
      return;
    }

    const body: NotificationCreateRequest = { employeeIds, message };

    this.submitting.set(true);
    this.api
      .create(body)
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: (notification) => {
          this.created.emit(notification);
          this.closed.emit();
        },
        error: (error: unknown) => {
          const problem = (error ?? {}) as { detail?: string };
          this.errorMessage.set(problem.detail ?? 'Не удалось отправить уведомление');
        },
      });
  }
}
