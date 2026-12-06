import { Component, computed, inject, OnInit } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { TableModule } from 'primeng/table';

import { SessionService } from '@core/auth/session.service';
import { DataTable } from '@shared/ui/data-table/data-table';
import { EmptyState } from '@shared/ui/empty-state/empty-state';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { LoadingSkeleton } from '@shared/ui/loading-skeleton/loading-skeleton';

import { CatalogStore } from '../catalog.store';

@Component({
  selector: 'gp-landing-page',
  standalone: true,
  imports: [
    RouterLink,
    TableModule,
    DataTable,
    EmptyState,
    ErrorPanel,
    LoadingSkeleton,
  ],
  templateUrl: './landing-page.html',
  styleUrl: './landing-page.scss',
})
export class LandingPage implements OnInit {
  protected readonly catalog = inject(CatalogStore);
  protected readonly session = inject(SessionService);

  private readonly router = inject(Router);

  protected readonly stockRows = computed(() => this.catalog.stockSummary().slice(0, 6));
  protected readonly typeCards = computed(() => this.catalog.types().slice(0, 8));

  ngOnInit(): void {
    this.catalog.loadStockSummary();
    this.catalog.loadSpots();
    this.catalog.loadTypes();
  }

  protected goSearch(): void {
    void this.router.navigate(['/search']);
  }

  protected goStaff(): void {
    void this.router.navigate(['/app']);
  }

  protected retryStock(): void {
    this.catalog.loadStockSummary(undefined, true);
  }

  protected retrySpots(): void {
    this.catalog.loadSpots(true);
  }

  protected retryTypes(): void {
    this.catalog.loadTypes(true);
  }
}
