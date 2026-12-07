import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';

import { RentApi } from '@api/rent.api';
import { ErrorMapper } from '@core/errors/error-mapper';
import { RU } from '@core/i18n/ru';
import { PageTitleService } from '@core/services/page-title.service';
import type { ApiProblem } from '@models/api.model';
import type { Rent } from '@models/rent.model';
import type { ReturnResponse } from '@models/rent.model';
import { toApiProblem } from '@features/public/api-problem.util';
import { MoneyPipe } from '@shared/pipes/money.pipe';
import { RuDatePipe } from '@shared/pipes/ru-date.pipe';
import { DurationPipe } from '@shared/pipes/duration.pipe';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { LoadingSkeleton } from '@shared/ui/loading-skeleton/loading-skeleton';
import { PageHeader } from '@shared/ui/page-header/page-header';
import { StatusBadge } from '@shared/ui/status-badge/status-badge';

import { ReturnRentDialog } from './return-dialog/return-dialog';

@Component({
  selector: 'gp-staff-rent-detail-page',
  standalone: true,
  imports: [
    PageHeader,
    LoadingSkeleton,
    ErrorPanel,
    StatusBadge,
    RuDatePipe,
    DurationPipe,
    MoneyPipe,
    RouterLink,
    ReturnRentDialog,
  ],
  templateUrl: './staff-rent-detail-page.html',
  styleUrl: './staff-rent-detail-page.scss',
})
export class StaffRentDetailPage implements OnInit {
  protected readonly ru = RU;

  protected readonly item = signal<Rent | null>(null);
  protected readonly loading = signal(false);
  protected readonly error = signal<ApiProblem | null>(null);
  protected readonly returnDialogOpen = signal(false);
  protected readonly returnResult = signal<ReturnResponse | null>(null);

  private readonly api = inject(RentApi);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly errorMapper = inject(ErrorMapper);
  private readonly titles = inject(PageTitleService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly canReturn = computed(() => {
    const state = this.item()?.state;
    return state === 'ACTIVE' || state === 'OVERDUE';
  });

  ngOnInit(): void {
    this.route.paramMap
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((params) => this.load(Number(params.get('id'))));
  }

  protected onReturned(response: ReturnResponse): void {
    this.returnResult.set(response);
    this.reload();
  }

  protected retry(): void {
    this.reload();
  }

  protected backToList(): void {
    void this.router.navigate(['/app/rents']);
  }

  protected onProblem(problem: ApiProblem): void {
    if (this.errorMapper.present(problem).action === 'forbidden') {
      void this.router.navigate(['/forbidden']);
    }
  }

  private load(id: number): void {
    this.loading.set(true);
    this.error.set(null);

    this.api
      .get(id)
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (rent) => {
          this.item.set(rent);
          this.titles.set(`Аренда №${rent.id}`);
        },
        error: (error: unknown) => {
          const problem = toApiProblem(error);
          this.error.set(problem);
          this.onProblem(problem);
        },
      });
  }

  private reload(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (id) {
      this.load(Number(id));
    }
  }
}
