import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import { RU } from '@core/i18n/ru';
import { SessionService } from '@core/auth/session.service';
import { DictionaryService } from '@core/services/dictionary.service';
import type { Spot } from '@models/catalog.model';
import { RuDatePipe } from '@shared/pipes/ru-date.pipe';
import { EmptyState } from '@shared/ui/empty-state/empty-state';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { LoadingSkeleton } from '@shared/ui/loading-skeleton/loading-skeleton';
import { PageHeader } from '@shared/ui/page-header/page-header';
import { StatusBadge } from '@shared/ui/status-badge/status-badge';

import { OverviewStore } from './overview.store';

@Component({
  selector: 'gp-overview-page',
  standalone: true,
  imports: [
    PageHeader,
    RouterLink,
    FormsModule,
    RuDatePipe,
    EmptyState,
    ErrorPanel,
    LoadingSkeleton,
    StatusBadge,
  ],
  templateUrl: './overview-page.html',
  styleUrl: './overview-page.scss',
})
export class OverviewPage implements OnInit {
  protected readonly ru = RU;

  protected readonly store = inject(OverviewStore);
  protected readonly session = inject(SessionService);
  private readonly dictionaries = inject(DictionaryService);
  private readonly router = inject(Router);

  protected readonly spots = signal<Spot[]>([]);
  protected readonly spotId = signal<number | null>(null);

  ngOnInit(): void {
    this.store.load();
    if (this.session.isManager()) {
      this.dictionaries.spots().subscribe({
        next: (spots) => this.spots.set(spots),
        error: () => this.spots.set([]),
      });
    }
  }

  protected onSpotChange(value: number | null): void {
    const spotId = value ?? null;
    this.spotId.set(spotId);
    this.store.load(spotId ?? undefined);
  }

  protected openRents(state: 'ACTIVE' | 'OVERDUE'): void {
    void this.router.navigate(['/app/rents'], { queryParams: { state } });
  }

  protected openRepairs(): void {
    void this.router.navigate(['/app/repairs'], { queryParams: { status: 'PENDING' } });
  }

  protected openNotifications(): void {
    void this.router.navigate(['/app/notifications']);
  }
}
