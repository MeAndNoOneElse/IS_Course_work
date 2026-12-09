import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule, NgForm } from '@angular/forms';
import { Router } from '@angular/router';
import { finalize } from 'rxjs';

import { ErrorMapper } from '@core/errors/error-mapper';
import { RU } from '@core/i18n/ru';
import { ConfirmService } from '@core/services/confirm.service';
import { DictionaryService } from '@core/services/dictionary.service';
import { DataInvalidationService } from '@core/services/data-invalidation.service';
import { ToastService } from '@core/services/toast.service';
import { CatalogApi } from '@api/catalog.api';
import type { ApiProblem } from '@models/api.model';
import type { Spot } from '@models/catalog.model';
import { toApiProblem } from '@features/public/api-problem.util';
import { DialogShell } from '@shared/ui/dialog-shell/dialog-shell';
import { EmptyState } from '@shared/ui/empty-state/empty-state';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { LoadingSkeleton } from '@shared/ui/loading-skeleton/loading-skeleton';
import { PageHeader } from '@shared/ui/page-header/page-header';

/** Точки проката: CRUD (FR-UI-ADM-06). API `/spots*`. */
@Component({
  selector: 'gp-spots-page',
  standalone: true,
  imports: [PageHeader, EmptyState, ErrorPanel, LoadingSkeleton, FormsModule, DialogShell],
  templateUrl: './spots-page.html',
  styleUrl: './spots-page.scss',
})
export class SpotsPage implements OnInit {
  protected readonly ru = RU;

  private readonly api = inject(CatalogApi);
  private readonly dictionary = inject(DictionaryService);
  private readonly invalidation = inject(DataInvalidationService);
  private readonly confirm = inject(ConfirmService);
  private readonly toast = inject(ToastService);
  private readonly errorMapper = inject(ErrorMapper);
  private readonly router = inject(Router);

  protected readonly items = signal<Spot[]>([]);
  protected readonly loading = signal(false);
  protected readonly error = signal<ApiProblem | null>(null);
  protected readonly busy = signal(false);
  protected readonly editing = signal<Spot | null>(null);
  protected readonly creating = signal(false);

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.api
      .listSpots()
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (spots) => this.items.set(spots),
        error: (err: unknown) => this.error.set(toApiProblem(err)),
      });
  }

  protected openCreate(): void {
    this.creating.set(true);
  }

  protected async submitCreate(form: NgForm): Promise<void> {
    if (form.invalid) {
      form.control.markAllAsTouched();
      return;
    }
    const value = form.value as { address: string };
    this.busy.set(true);
    this.api
      .createSpot({ address: value.address.trim() })
      .pipe(finalize(() => this.busy.set(false)))
      .subscribe({
        next: () => {
          this.creating.set(false);
          this.toast.success('Точка создана');
          this.refresh();
        },
        error: (err: unknown) => this.onError(err, form),
      });
  }

  protected async submitEdit(form: NgForm, spot: Spot): Promise<void> {
    if (form.invalid) {
      form.control.markAllAsTouched();
      return;
    }
    const value = form.value as { address: string };
    this.busy.set(true);
    this.api
      .updateSpot(spot.id, { address: value.address.trim() })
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

  protected async onDelete(spot: Spot): Promise<void> {
    const confirmed = await this.confirm.confirm({
      header: 'Удаление точки',
      message: 'Удалить точку проката? Связанные данные не позволяют удалить занятую точку.',
      acceptLabel: 'Удалить',
      destructive: true,
    });
    if (!confirmed || this.busy()) {
      return;
    }
    this.busy.set(true);
    this.api
      .deleteSpot(spot.id)
      .pipe(finalize(() => this.busy.set(false)))
      .subscribe({
        next: () => {
          this.toast.success(RU.messages.deleted);
          this.refresh();
        },
        error: (err: unknown) => this.onError(err),
      });
  }

  protected onProblem(problem: unknown): void {
    void problem;
  }

  private onError(error: unknown, form?: NgForm): void {
    const problem = toApiProblem(error);
    const presentation = this.errorMapper.present(problem);
    this.toast.error(presentation.message, presentation.detail, presentation.code);
    if (form && presentation.action !== 'inline') {
      this.creating.set(false);
      this.editing.set(null);
    }
  }

  private refresh(): void {
    this.dictionary.invalidate('spots');
    this.invalidation.invalidate('inventory');
    this.load();
  }
}
