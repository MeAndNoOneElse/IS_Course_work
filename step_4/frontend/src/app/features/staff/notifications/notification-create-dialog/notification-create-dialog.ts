import { Component, OnInit, inject, input, output, signal } from '@angular/core';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize } from 'rxjs';

import { RU } from '@core/i18n/ru';
import { NotificationApi } from '@api/notification.api';
import type { Employee } from '@models/employee.model';
import type { Notification, NotificationCreateRequest } from '@models/notification.model';
import { DialogShell } from '@shared/ui/dialog-shell/dialog-shell';

interface EmployeeOption {
  id: number;
  label: string;
}

/** Создание уведомления сотрудникам (FR-UI-NTF-03) — только MANAGER. */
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
  protected readonly employeeTerm = signal('');
  protected readonly selectedIds = signal<Set<number>>(new Set());
  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);

  protected readonly form = this.fb.nonNullable.group({
    message: this.fb.nonNullable.control('', [
      Validators.required,
      Validators.maxLength(2000),
    ]),
  });

  ngOnInit(): void {
    this.employeeOptions.set(
      this.employees().map((employee) => ({
        id: employee.id,
        label: `${employee.name ?? '(без имени)'} — ${employee.email ?? ''}`,
      })),
    );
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

  protected close(): void {
    this.closed.emit();
  }

  protected submit(): void {
    this.form.markAllAsTouched();
    this.errorMessage.set(null);

    const message = this.form.getRawValue().message.trim();
    const employeeIds = [...this.selectedIds()];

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
