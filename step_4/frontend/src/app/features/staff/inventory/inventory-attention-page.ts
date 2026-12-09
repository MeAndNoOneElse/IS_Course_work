import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';

import { RU } from '@core/i18n/ru';
import { SessionService } from '@core/auth/session.service';
import { DictionaryService } from '@core/services/dictionary.service';
import type { Spot } from '@models/catalog.model';
import { EmptyState } from '@shared/ui/empty-state/empty-state';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { LoadingSkeleton } from '@shared/ui/loading-skeleton/loading-skeleton';
import { PageHeader } from '@shared/ui/page-header/page-header';
import { StatusBadge } from '@shared/ui/status-badge/status-badge';

import { AttentionStore } from './attention.store';

@Component({
  selector: 'gp-inventory-attention-page',
  standalone: true,
  imports: [PageHeader, EmptyState, ErrorPanel, LoadingSkeleton, StatusBadge, FormsModule],
  templateUrl: './inventory-attention-page.html',
  styleUrl: './inventory-attention-page.scss',
})
export class InventoryAttentionPage implements OnInit {
  protected readonly ru = RU;

  protected readonly store = inject(AttentionStore);
  protected readonly session = inject(SessionService);
  private readonly dictionaries = inject(DictionaryService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  protected readonly spots = signal<Spot[]>([]);
  protected readonly searchTerm = signal('');
  protected readonly searchInput = signal('');

  ngOnInit(): void {
    this.store.load(null);
    this.dictionaries.spots().subscribe({
      next: (spots) => this.spots.set(spots),
      error: () => this.spots.set([]),
    });
  }

  protected onSpotChange(value: number | null): void {
    this.store.load(value);
  }

  protected onSearch(value: string): void {
    this.searchTerm.set(value);
  }

  protected filteredItems() {
    const term = this.searchTerm().trim().toLocaleLowerCase('ru-RU');
    if (term.length === 0) {
      return this.store.items();
    }
    return this.store
      .items()
      .filter((item) => (item.typeName ?? '').toLocaleLowerCase('ru-RU').includes(term));
  }

  protected onRowClick(row: unknown): void {
    const item = row as { inventoryId: number };
    void this.router.navigate(['/app/inventory', item.inventoryId]);
  }

  protected trackBy(row: unknown): number {
    return (row as { inventoryId: number }).inventoryId;
  }
}
