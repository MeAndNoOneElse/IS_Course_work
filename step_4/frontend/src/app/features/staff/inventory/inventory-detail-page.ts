import {
  Component,
  DestroyRef,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';

import { CatalogApi } from '@api/catalog.api';
import { ErrorMapper } from '@core/errors/error-mapper';
import { RU } from '@core/i18n/ru';
import { SessionService } from '@core/auth/session.service';
import { PageTitleService } from '@core/services/page-title.service';
import { DictionaryService } from '@core/services/dictionary.service';
import type { ApiProblem } from '@models/api.model';
import type { RepairCenter, Spot } from '@models/catalog.model';
import { MoneyPipe } from '@shared/pipes/money.pipe';
import { RuDatePipe } from '@shared/pipes/ru-date.pipe';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { LoadingSkeleton } from '@shared/ui/loading-skeleton/loading-skeleton';
import { PageHeader } from '@shared/ui/page-header/page-header';
import { StatusBadge } from '@shared/ui/status-badge/status-badge';
import { TableModule } from 'primeng/table';

import { InventoryDetailStore } from './inventory-detail.store';
import { DamageDialog } from './damage-dialog/damage-dialog';
import { PricingDialog } from './pricing-dialog/pricing-dialog';
import { RecommendationCard } from './recommendation-card/recommendation-card';
import { WriteOffDialog } from './write-off-dialog/write-off-dialog';

const HISTORY_LABELS: Record<string, string> = {
  PURCHASE: 'Закупка',
  RENT: 'Аренда',
  REPAIR: 'Ремонт',
  WRITE_OFF: 'Списание',
};

function historyLabel(type: string): string {
  return HISTORY_LABELS[type] ?? type;
}

@Component({
  selector: 'gp-inventory-detail-page',
  standalone: true,
  imports: [
    PageHeader,
    LoadingSkeleton,
    ErrorPanel,
    StatusBadge,
    RuDatePipe,
    MoneyPipe,
    TableModule,
    RouterLink,
    DamageDialog,
    PricingDialog,
    WriteOffDialog,
    RecommendationCard,
  ],
  templateUrl: './inventory-detail-page.html',
  styleUrl: './inventory-detail-page.scss',
})
export class InventoryDetailPage implements OnInit {
  protected readonly ru = RU;
  protected readonly historyLabel = historyLabel;

  protected readonly store = inject(InventoryDetailStore);
  protected readonly session = inject(SessionService);
  private readonly api = inject(CatalogApi);
  private readonly dictionaries = inject(DictionaryService);
  private readonly titles = inject(PageTitleService);
  private readonly errorMapper = inject(ErrorMapper);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly repairCenters = signal<RepairCenter[]>([]);
  protected readonly spots = signal<Spot[]>([]);

  protected readonly damageOpen = signal(false);
  protected readonly pricingOpen = signal(false);
  protected readonly writeOffOpen = signal(false);

  protected readonly isManager = computed(() => this.session.isManager());

  ngOnInit(): void {
    this.route.paramMap
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((params) => {
        const id = Number(params.get('id'));
        this.store.load(id);
        this.titles.set(`Инвентарь №${id}`);
        this.loadDictionaries();
      });
  }

  protected onDamageCreated(): void {
    this.damageOpen.set(false);
    this.reload();
  }

  protected onPricingSaved(): void {
    this.pricingOpen.set(false);
    this.reload();
  }

  protected onWrittenOff(): void {
    this.writeOffOpen.set(false);
    this.reload();
  }

  protected goList(): void {
    void this.router.navigate(['/app/inventory']);
  }

  protected goRepairs(): void {
    void this.router.navigate(['/app/repairs']);
  }

  protected retry(): void {
    this.reload();
  }

  protected onProblem(problem: ApiProblem): void {
    if (this.errorMapper.present(problem).action === 'forbidden') {
      void this.router.navigate(['/forbidden']);
    }
  }

  protected reload(): void {
    const id = Number(this.route.snapshot.paramMap.get('id'));
    if (Number.isFinite(id)) {
      this.store.refresh(id);
    }
  }

  private loadDictionaries(): void {
    this.api
      .listRepairCenters()
      .pipe(finalize(() => undefined))
      .subscribe({
        next: (centers) => this.repairCenters.set(centers),
        error: () => this.repairCenters.set([]),
      });
    if (this.isManager()) {
      this.dictionaries.spots().subscribe({
        next: (spots) => this.spots.set(spots),
        error: () => this.spots.set([]),
      });
    }
  }
}
