import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { TableModule } from 'primeng/table';

import { CatalogApi } from '@api/catalog.api';
import type { ApiProblem } from '@models/api.model';
import type { Spot } from '@models/catalog.model';
import { DataTable } from '@shared/ui/data-table/data-table';
import { EmptyState } from '@shared/ui/empty-state/empty-state';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { LoadingSkeleton } from '@shared/ui/loading-skeleton/loading-skeleton';
import { PageHeader } from '@shared/ui/page-header/page-header';

import { toApiProblem } from '../api-problem.util';
import { CatalogStore } from '../catalog.store';

@Component({
  selector: 'gp-spot-detail-page',
  standalone: true,
  imports: [
    ReactiveFormsModule,
    TableModule,
    DataTable,
    EmptyState,
    ErrorPanel,
    LoadingSkeleton,
    PageHeader,
  ],
  templateUrl: './spot-detail-page.html',
  styleUrl: './spot-detail-page.scss',
})
export class SpotDetailPage implements OnInit {
  protected readonly catalog = inject(CatalogStore);

  private readonly api = inject(CatalogApi);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly spot = signal<Spot | null>(null);
  protected readonly spotLoading = signal(false);
  protected readonly spotError = signal<ApiProblem | null>(null);

  protected readonly sizes = signal<number[]>([]);
  protected readonly sizing = signal(false);

  protected readonly hintForm = new FormGroup({
    typeId: new FormControl<number | null>(null),
  });

  private spotId: number | null = null;

  ngOnInit(): void {
    this.route.paramMap
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((params) => {
        const id = Number.parseInt(params.get('id') ?? '', 10);
        if (Number.isNaN(id)) {
          this.spotError.set({
            status: 404,
            code: 'NOT_FOUND',
            detail: 'Точка не найдена',
            errors: [],
            network: false,
          });
          return;
        }
        if (id === this.spotId) {
          return;
        }
        this.spotId = id;
        this.loadSpot(id);
        this.catalog.loadStockSummary(id);
        this.catalog.loadTypes();
      });

    this.hintForm.controls.typeId.valueChanges
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((typeId) => {
        if (typeof typeId === 'number' && this.spotId !== null) {
          this.loadSizes(this.spotId, typeId);
        }
      });
  }

  protected goSearch(): void {
    if (this.spotId === null) {
      return;
    }
    void this.router.navigate(['/search'], { queryParams: { spotId: this.spotId } });
  }

  protected goList(): void {
    void this.router.navigateByUrl('/spots');
  }

  protected retry(): void {
    if (this.spotId !== null) {
      this.loadSpot(this.spotId);
      this.catalog.loadStockSummary(this.spotId, true);
      this.catalog.loadTypes(true);
    }
  }

  protected isNotFound(): boolean {
    return this.spotError()?.status === 404;
  }

  private loadSpot(id: number): void {
    this.spotLoading.set(true);
    this.spotError.set(null);
    this.api.getSpot(id).subscribe({
      next: (spot) => {
        this.spot.set(spot);
        this.spotLoading.set(false);
      },
      error: (error: unknown) => {
        this.spot.set(null);
        this.spotError.set(toApiProblem(error));
        this.spotLoading.set(false);
      },
    });
  }

  private loadSizes(spotId: number, typeId: number): void {
    this.sizing.set(true);
    this.sizes.set([]);
    this.api.getSizes(spotId, typeId).subscribe({
      next: (sizes) => {
        this.sizes.set(sizes);
        this.sizing.set(false);
      },
      error: () => {
        this.sizes.set([]);
        this.sizing.set(false);
      },
    });
  }
}
