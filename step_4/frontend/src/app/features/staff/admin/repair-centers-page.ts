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
import type { RepairCenter } from '@models/catalog.model';
import { toApiProblem } from '@features/public/api-problem.util';
import { DialogShell } from '@shared/ui/dialog-shell/dialog-shell';
import { EmptyState } from '@shared/ui/empty-state/empty-state';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { LoadingSkeleton } from '@shared/ui/loading-skeleton/loading-skeleton';
import { PageHeader } from '@shared/ui/page-header/page-header';

/** Пункты ремонта: CRUD (FR-UI-ADM-08). API `/repair-centers*`. */
@Component({
  selector: 'gp-repair-centers-page',
  standalone: true,
  imports: [PageHeader, EmptyState, ErrorPanel, LoadingSkeleton, FormsModule, DialogShell],
  templateUrl: './repair-centers-page.html',
  styleUrl: './repair-centers-page.scss',
})
export class RepairCentersPage implements OnInit {
  protected readonly ru = RU;

  private readonly api = inject(CatalogApi);
  private readonly dictionary = inject(DictionaryService);
  private readonly invalidation = inject(DataInvalidationService);
  private readonly confirm = inject(ConfirmService);
  private readonly toast = inject(ToastService);
  private readonly errorMapper = inject(ErrorMapper);

  protected readonly items = signal<RepairCenter[]>([]);
  protected readonly loading = signal(false);
  protected readonly error = signal<ApiProblem | null>(null);
  protected readonly busy = signal(false);
  protected readonly editing = signal<RepairCenter | null>(null);
  protected readonly creating = signal(false);

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.api
      .listRepairCenters()
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (centers) => this.items.set(centers),
        error: (err: unknown) => this.error.set(toApiProblem(err)),
      });
  }

  protected async submitCreate(form: NgForm): Promise<void> {
    if (form.invalid) {
      form.control.markAllAsTouched();
      return;
    }
    const value = form.value as { address: string };
    this.busy.set(true);
    this.api
      .createRepairCenter({ address: value.address.trim() })
      .pipe(finalize(() => this.busy.set(false)))
      .subscribe({
        next: () => {
          this.creating.set(false);
          this.toast.success('Пункт ремонта создан');
          this.refresh();
        },
        error: (err: unknown) => this.onError(err, form),
      });
  }

  protected async submitEdit(form: NgForm, center: RepairCenter): Promise<void> {
    if (form.invalid) {
      form.control.markAllAsTouched();
      return;
    }
    const value = form.value as { address: string };
    this.busy.set(true);
    this.api
      .updateRepairCenter(center.id, { address: value.address.trim() })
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

  protected async onDelete(center: RepairCenter): Promise<void> {
    const confirmed = await this.confirm.confirm({
      header: 'Удаление пункта ремонта',
      message: 'Удалить пункт ремонта? Занятый в заявках пункт удалить нельзя.',
      acceptLabel: 'Удалить',
      destructive: true,
    });
    if (!confirmed || this.busy()) {
      return;
    }
    this.busy.set(true);
    this.api
      .deleteRepairCenter(center.id)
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
      return;
    }
    this.creating.set(false);
    this.editing.set(null);
  }

  private refresh(): void {
    this.dictionary.invalidate('repairCenters');
    this.invalidation.invalidate('inventory');
    this.load();
  }
}
