import { Component, computed, inject, OnInit } from '@angular/core';
import { Router, RouterLink } from '@angular/router';

import { SessionService } from '@core/auth/session.service';
import { EmptyState } from '@shared/ui/empty-state/empty-state';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { LoadingSkeleton } from '@shared/ui/loading-skeleton/loading-skeleton';

import { CatalogStore } from '../catalog.store';

/**
 * fixes #10: лендинг без таблицы «Остатки по сети» — крупные карточки точек
 * с прямыми кнопками к поиску.
 */
@Component({
  selector: 'gp-landing-page',
  standalone: true,
  imports: [RouterLink, EmptyState, ErrorPanel, LoadingSkeleton],
  templateUrl: './landing-page.html',
  styleUrl: './landing-page.scss',
})
export class LandingPage implements OnInit {
  protected readonly catalog = inject(CatalogStore);
  protected readonly session = inject(SessionService);

  private readonly router = inject(Router);

  protected readonly typeCards = computed(() => this.catalog.types().slice(0, 8));

  ngOnInit(): void {
    this.catalog.loadSpots();
    this.catalog.loadTypes();
  }

  protected goSearch(): void {
    void this.router.navigate(['/search']);
  }

  protected goStaff(): void {
    void this.router.navigate(['/app']);
  }

  protected searchOnSpot(spotId: number): void {
    void this.router.navigate(['/search'], { queryParams: { spotId } });
  }

  protected retrySpots(): void {
    this.catalog.loadSpots(true);
  }

  protected retryTypes(): void {
    this.catalog.loadTypes(true);
  }
}
