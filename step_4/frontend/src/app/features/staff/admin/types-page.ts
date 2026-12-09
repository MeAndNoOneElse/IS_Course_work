import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule, NgForm } from '@angular/forms';
import { finalize } from 'rxjs';

import { ErrorMapper } from '@core/errors/error-mapper';
import { RU } from '@core/i18n/ru';
import { ConfirmService } from '@core/services/confirm.service';
import { DictionaryService } from '@core/services/dictionary.service';
import { DataInvalidationService } from '@core/services/data-invalidation.service';
import { ToastService } from '@core/services/toast.service';
import { CatalogApi } from '@api/catalog.api';
import type { ApiProblem } from '@models/api.model';
import type { InventoryType } from '@models/catalog.model';
import { toApiProblem } from '@features/public/api-problem.util';
import { DialogShell } from '@shared/ui/dialog-shell/dialog-shell';
import { EmptyState } from '@shared/ui/empty-state/empty-state';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { LoadingSkeleton } from '@shared/ui/loading-skeleton/loading-skeleton';
import { PageHeader } from '@shared/ui/page-header/page-header';

/** Типы инвентаря: CRUD (FR-UI-ADM-07). API `/inventory-types*`. */
@Component({
  selector: 'gp-types-page',
  standalone: true,
  imports: [PageHeader, EmptyState, ErrorPanel, LoadingSkeleton, FormsModule, DialogShell],
  templateUrl: './types-page.html',
  styleUrl: './types-page.scss',
})
export class TypesPage implements OnInit {
  protected readonly ru = RU;

  private readonly api = inject(CatalogApi);
  private readonly dictionary = inject(DictionaryService);
  private readonly invalidation = inject(DataInvalidationService);
  private readonly confirm = inject(ConfirmService);
  private readonly toast = inject(ToastService);
  private readonly errorMapper = inject(ErrorMapper);

  protected readonly items = signal<InventoryType[]>([]);
  protected readonly loading = signal(false);
  protected readonly error = signal<ApiProblem | null>(null);
  protected readonly busy = signal(false);
  protected readonly editing = signal<InventoryType | null>(null);
  protected readonly creating = signal(false);

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.api
      .listInventoryTypes()
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (types) =>
          this.items.set([...types].sort((a, b) => a.name.localeCompare(b.name, 'ru-RU'))),
        error: (err: unknown) => this.error.set(toApiProblem(err)),
      });
  }

  protected durabilityLabel(type: InventoryType): string {
    return type.durabilityDays === null || type.durabilityDays === undefined
      ? '—'
      : `${type.durabilityDays} дн.`;
  }

  protected async submitCreate(form: NgForm): Promise<void> {
    if (form.invalid) {
      form.control.markAllAsTouched();
      return;
    }
    const value = form.value as { name: string; durabilityDays: number | null };
    this.busy.set(true);
    this.api
      .createInventoryType({
        name: value.name.trim(),
        durabilityDays: value.durabilityDays === null ? null : Number(value.durabilityDays),
      })
      .pipe(finalize(() => this.busy.set(false)))
      .subscribe({
        next: () => {
          this.creating.set(false);
          this.toast.success('Тип создан');
          this.refresh();
        },
        error: (err: unknown) => this.onError(err, form),
      });
  }

  protected async submitEdit(form: NgForm, type: InventoryType): Promise<void> {
    if (form.invalid) {
      form.control.markAllAsTouched();
      return;
    }
    const value = form.value as { name: string; durabilityDays: number | null };
    this.busy.set(true);
    this.api
      .updateInventoryType(type.id, {
        name: value.name.trim(),
        durabilityDays: value.durabilityDays === null ? null : Number(value.durabilityDays),
      })
      .pipe(finalize(() => this.busy.set(false)))
      .subscribe({
        next: () => {
          this.editing.set(null);
          this.toast.success(RU.messages.saved);
          this.refresh();
        },
        error: (err: unknown) => this.onError(err, form),
      });
  }

  protected async onDelete(type: InventoryType): Promise<void> {
    const confirmed = await this.confirm.confirm({
      header: 'Удаление типа',
      message: 'Удалить тип инвентаря? Занятый тип удалить нельзя.',
      acceptLabel: 'Удалить',
      destructive: true,
    });
    if (!confirmed || this.busy()) {
      return;
    }
    this.busy.set(true);
    this.api
      .deleteInventoryType(type.id)
      .pipe(finalize(() => this.busy.set(false)))
      .subscribe({
        next: () => {
          this.toast.success(RU.messages.deleted);
          this.refresh();
        },
        error: (err: unknown) => this.onError(err),
      });
  }

  private onError(error: unknown, form?: NgForm): void {
    const problem = toApiProblem(error);
    const presentation = this.errorMapper.present(problem);
    this.toast.error(presentation.message, presentation.detail, presentation.code);
    if (form && problem.status === 409) {
      // Занятая сущность: форма остаётся открытой (inline).
      return;
    }
    this.creating.set(false);
    this.editing.set(null);
  }

  private refresh(): void {
    this.dictionary.invalidate('inventoryTypes');
    this.invalidation.invalidate('inventory');
    this.load();
  }
}
