import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';

import { RU } from '@core/i18n/ru';
import { ErrorMapper } from '@core/errors/error-mapper';
import { PageTitleService } from '@core/services/page-title.service';
import { DictionaryService } from '@core/services/dictionary.service';
import { SessionService } from '@core/auth/session.service';
import type { RepairCenter } from '@models/catalog.model';
import type { RepairUpdateRequest } from '@models/repair.model';
import { toApiProblem } from '@features/public/api-problem.util';
import { MoneyPipe } from '@shared/pipes/money.pipe';
import { RuDatePipe } from '@shared/pipes/ru-date.pipe';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { LoadingSkeleton } from '@shared/ui/loading-skeleton/loading-skeleton';
import { PageHeader } from '@shared/ui/page-header/page-header';
import { StatusBadge } from '@shared/ui/status-badge/status-badge';
import { ToastService } from '@core/services/toast.service';

import { RepairDetailStore } from './repair-detail.store';
import { RepairUpdateForm } from './repair-update-form/repair-update-form';
import { CompleteRepairDialog } from './complete-repair-dialog/complete-repair-dialog';

@Component({
  selector: 'gp-repair-detail-page',
  standalone: true,
  imports: [
    PageHeader,
    LoadingSkeleton,
    ErrorPanel,
    StatusBadge,
    RuDatePipe,
    MoneyPipe,
    RouterLink,
    RepairUpdateForm,
    CompleteRepairDialog,
  ],
  templateUrl: './repair-detail-page.html',
  styleUrl: './repair-detail-page.scss',
})
export class RepairDetailPage implements OnInit {
  protected readonly ru = RU;

  protected readonly store = inject(RepairDetailStore);
  protected readonly session = inject(SessionService);
  private readonly dictionaries = inject(DictionaryService);
  private readonly toast = inject(ToastService);
  private readonly errorMapper = inject(ErrorMapper);
  private readonly titles = inject(PageTitleService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly repairCenters = signal<RepairCenter[]>([]);
  protected readonly completeDialogOpen = signal(false);
  protected readonly submittingUpdate = signal(false);

  protected readonly statusBadge = computed(() => this.store.item()?.status ?? null);

  ngOnInit(): void {
    this.route.paramMap
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((params) => {
        const id = Number(params.get('id'));
        this.store.load(id);
        this.titles.set(`Заявка на ремонт №${id}`);
      });

    this.dictionaries.repairCenters().subscribe({
      next: (centers) => this.repairCenters.set(centers),
      error: () => this.repairCenters.set([]),
    });
  }

  protected isManager(): boolean {
    return this.session.isManager();
  }

  protected onFormSubmit(body: RepairUpdateRequest): void {
    const repair = this.store.item();
    if (!repair || this.submittingUpdate()) {
      return;
    }
    this.submittingUpdate.set(true);
    this.store
      .update(repair.id, body)
      .pipe(finalize(() => this.submittingUpdate.set(false)))
      .subscribe({
        next: (updated) => {
          this.toast.success(RU.messages.saved);
          void updated;
        },
        error: (error: unknown) => this.onUpdateError(error),
      });
  }

  protected onUpdateError(error: unknown): void {
    const problem = toApiProblem(error);
    const presentation = this.errorMapper.present(problem);
    this.toast.error(
      problem.code === 'REPAIR_INVALID_STATE'
        ? 'Недопустимый статус заявки на ремонт'
        : presentation.message,
      problem.detail,
      presentation.code,
    );
    // fixes #19/#1: при ошибке перечитываем заявку, чтобы не показывать несохранённое.
    const id = Number(this.route.snapshot.paramMap.get('id'));
    this.store.refresh(id);
  }

  protected retry(): void {
    const id = Number(this.route.snapshot.paramMap.get('id'));
    this.store.refresh(id);
  }

  protected backToList(): void {
    void this.router.navigate(['/app/repairs']);
  }
}
