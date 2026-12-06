import {
  Component,
  DestroyRef,
  OnInit,
  effect,
  inject,
  signal,
} from '@angular/core';
import { FormsModule, NgForm } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { finalize } from 'rxjs';

import { ErrorMapper } from '@core/errors/error-mapper';
import { ENUM_LABELS } from '@core/i18n/enum-labels';
import { RU } from '@core/i18n/ru';
import { SessionService } from '@core/auth/session.service';
import { ConfirmService } from '@core/services/confirm.service';
import { DictionaryService } from '@core/services/dictionary.service';
import { ToastService } from '@core/services/toast.service';
import { compactParams, parseOptionalInt, parsePage, parsePageSize } from '@core/util/query.util';
import type { ApiProblem } from '@models/api.model';
import type { EmployeePosition } from '@models/enums';
import type { Employee } from '@models/employee.model';
import type { Spot } from '@models/catalog.model';
import { toApiProblem } from '@features/public/api-problem.util';
import { DataTable } from '@shared/ui/data-table/data-table';
import { DialogShell } from '@shared/ui/dialog-shell/dialog-shell';
import { EmptyState } from '@shared/ui/empty-state/empty-state';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { PageHeader } from '@shared/ui/page-header/page-header';
import { SearchInput } from '@shared/ui/search-input/search-input';
import { TableModule } from 'primeng/table';

import { EmployeesStore } from './employees.store';

interface PositionOption {
  value: EmployeePosition | '';
  label: string;
}

const POSITION_OPTIONS: PositionOption[] = [
  { value: '', label: 'Все должности' },
  { value: 'MANAGER', label: ENUM_LABELS['employeePosition']['MANAGER'] },
  { value: 'CASHIER', label: ENUM_LABELS['employeePosition']['CASHIER'] },
  { value: 'TECHNICIAN', label: ENUM_LABELS['employeePosition']['TECHNICIAN'] },
];

/** Сотрудники (U005–U008 поддержанное подмножество, FR-UI-ADM-01..05). */
@Component({
  selector: 'gp-employees-page',
  standalone: true,
  imports: [
    PageHeader,
    DataTable,
    EmptyState,
    ErrorPanel,
    FormsModule,
    SearchInput,
    TableModule,
    DialogShell,
  ],
  templateUrl: './employees-page.html',
  styleUrl: './employees-page.scss',
})
export class EmployeesPage implements OnInit {
  protected readonly ru = RU;
  protected readonly positionOptions = POSITION_OPTIONS;
  protected readonly positionLabels = ENUM_LABELS.employeePosition;

  protected readonly store = inject(EmployeesStore);
  protected readonly session = inject(SessionService);
  private readonly dictionaries = inject(DictionaryService);
  private readonly confirm = inject(ConfirmService);
  private readonly toast = inject(ToastService);
  private readonly errorMapper = inject(ErrorMapper);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly spots = signal<Spot[]>([]);
  protected readonly position = signal<EmployeePosition | ''>('');
  protected readonly createOpen = signal(false);
  protected readonly editing = signal<Employee | null>(null);
  protected readonly resettingPassword = signal<Employee | null>(null);
  protected readonly busy = signal(false);

  ngOnInit(): void {
    const params = this.route.snapshot.queryParamMap;
    this.position.set((params.get('position') as EmployeePosition | null) ?? '');

    this.store.load({
      page: parsePage(params.get('page')),
      size: parsePageSize(params.get('size')),
      position: (params.get('position') as EmployeePosition | null) ?? undefined,
      spotId: parseOptionalInt(params.get('spotId')) ?? undefined,
      search: params.get('search') ?? undefined,
    });

    this.dictionaries.spots().subscribe({
      next: (spots) => this.spots.set(spots),
      error: () => this.spots.set([]),
    });
  }

  constructor() {
    // 403 при загрузке списка — страница «Недостаточно прав» (§3.3 Requirements).
    effect(() => {
      const problem = this.store.error();
      if (problem && this.errorMapper.present(problem).action === 'forbidden') {
        void this.router.navigate(['/forbidden']);
      }
    });
  }

  protected onFilterPosition(value: string): void {
    const position = value === '' ? '' : (value as EmployeePosition);
    this.position.set(position);
    this.store.patchQuery({
      position: position === '' ? undefined : (position as EmployeePosition),
    });
    this.store.load();
    this.syncUrl();
  }

  protected onFilterSpot(value: number | null): void {
    this.store.patchQuery({ spotId: value ?? undefined });
    this.store.load();
    this.syncUrl();
  }

  protected onSearch(value: string): void {
    this.store.patchQuery({ search: value.trim().length === 0 ? undefined : value.trim() });
    this.store.load();
    this.syncUrl();
  }

  protected onPageChange(event: { page: number; size: number }): void {
    this.store.load({ page: event.page, size: event.size });
    this.syncUrl();
  }

  protected onCreated(employee: Employee): void {
    this.createOpen.set(false);
    this.toast.success('Сотрудник создан');
    this.store.load();
    void employee;
  }

  protected onUpdated(): void {
    this.editing.set(null);
    this.toast.success(RU.messages.saved);
    this.store.load();
  }

  protected onPasswordReset(): void {
    this.resettingPassword.set(null);
    this.toast.success('Пароль изменён');
    this.store.load();
  }

  protected async onDelete(employee: Employee): Promise<void> {
    const confirmed = await this.confirm.confirm({
      header: 'Удаление сотрудника',
      message: 'Удалить сотрудника? Это действие нельзя отменить.',
      acceptLabel: 'Удалить',
      destructive: true,
    });
    if (!confirmed || this.busy()) {
      return;
    }
    this.busy.set(true);
    this.store
      .remove(employee.id)
      .pipe(finalize(() => this.busy.set(false)))
      .subscribe({
        next: () => this.toast.success(RU.messages.deleted),
        error: (error: unknown) => this.onError(error),
      });
  }

  protected retry(): void {
    this.store.reload();
  }

  /** Создание сотрудника (POST /employees). Ошибки полей — inline. */
  protected submitCreate(form: NgForm): void {
    if (form.invalid) {
      form.control.markAllAsTouched();
      return;
    }
    const value = form.value as {
      name: string;
      email: string;
      password: string;
      position: EmployeePosition;
      spotId: number;
    };
    this.busy.set(true);
    this.store
      .create({
        name: value.name.trim(),
        email: value.email.trim(),
        password: value.password,
        position: value.position,
        spotId: Number(value.spotId),
      })
      .pipe(finalize(() => this.busy.set(false)))
      .subscribe({
        next: (employee) => this.onCreated(employee),
        error: (error: unknown) => this.onError(error, form),
      });
  }

  /** Изменение сотрудника (PATCH /employees/{id}). */
  protected submitEdit(form: NgForm, employee: Employee): void {
    if (form.invalid) {
      form.control.markAllAsTouched();
      return;
    }
    const value = form.value as {
      name: string;
      email: string;
      position: EmployeePosition;
      spotId: number | null;
    };
    this.busy.set(true);
    this.store
      .update(employee.id, {
        name: (value.name ?? '').trim() || undefined,
        email: (value.email ?? '').trim() || undefined,
        position: value.position,
        spotId: value.spotId === null ? null : Number(value.spotId),
      })
      .pipe(finalize(() => this.busy.set(false)))
      .subscribe({
        next: () => this.onUpdated(),
        error: (error: unknown) => this.onError(error, form),
      });
  }

  /** Сброс пароля (POST /employees/{id}/reset-password). */
  protected submitReset(form: NgForm, employee: Employee): void {
    if (form.invalid) {
      form.control.markAllAsTouched();
      return;
    }
    const value = form.value as { newPassword: string };
    this.busy.set(true);
    this.store
      .resetPassword(employee.id, { newPassword: value.newPassword })
      .pipe(finalize(() => this.busy.set(false)))
      .subscribe({
        next: () => this.onPasswordReset(),
        error: (error: unknown) => this.onError(error, form),
      });
  }

  protected first(): number {
    return this.store.query().page * this.store.query().size;
  }

  private onProblem(problem: ApiProblem | null): void {
    if (problem && this.errorMapper.present(problem).action === 'forbidden') {
      void this.router.navigate(['/forbidden']);
    }
  }

  private onError(error: unknown, form?: NgForm): void {
    const problem = toApiProblem(error);
    const presentation = this.errorMapper.present(problem);
    this.toast.error(presentation.message, presentation.detail, presentation.code);
    // Inline-ошибки полей: EMAIL_TAKEN → email, VALIDATION_ERROR → errors[].
    if (form && problem.errors.length > 0 && presentation.action === 'inline') {
      for (const fieldError of problem.errors) {
        const field = fieldError.field.split('.')[0];
        const control = form.control.get(field);
        if (control) {
          control.setErrors({ server: fieldError.message });
        }
      }
      return;
    }
    this.store.load();
  }

  private syncUrl(): void {
    const query = this.store.query();
    void this.router.navigate([], {
      queryParams: compactParams({
        page: query.page,
        size: query.size,
        position: this.position() === '' ? null : this.position(),
        spotId: query.spotId,
        search: query.search && query.search.length > 0 ? query.search : null,
      }),
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  }
}
