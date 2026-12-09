import { Component, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { finalize } from 'rxjs';

import { RU } from '@core/i18n/ru';
import { DictionaryService } from '@core/services/dictionary.service';
import { ToastService } from '@core/services/toast.service';
import { PageHeader } from '@shared/ui/page-header/page-header';
import type { InventoryItem } from '@models/inventory.model';
import type { Spot } from '@models/catalog.model';
import type { TransferCreateRequest } from '@models/transfer.model';
import { InventoryApi } from '@api/inventory.api';

import { TransferDetailStore } from './transfer-detail.store';
import { TransferCreateForm, type TransferCreateQuery } from './transfer-create-form/transfer-create-form';

/** Создание перевозки (U002, FR-UI-TRF-03) — только MANAGER. */
@Component({
  selector: 'gp-transfer-create-page',
  standalone: true,
  imports: [PageHeader, TransferCreateForm],
  templateUrl: './transfer-create-page.html',
  styleUrl: './transfer-create-page.scss',
})
export class TransferCreatePage implements OnInit {
  protected readonly ru = RU;

  protected readonly store = inject(TransferDetailStore);
  private readonly dictionaries = inject(DictionaryService);
  private readonly inventoryApi = inject(InventoryApi);
  private readonly toast = inject(ToastService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  protected readonly spots = signal<Spot[]>([]);
  protected readonly inventoryItems = signal<InventoryItem[]>([]);
  protected readonly submitting = signal(false);
  protected readonly prefill = signal<TransferCreateQuery>({
    senderSpotId: null,
    recipientSpotId: null,
    inventoryIds: [],
  });

  ngOnInit(): void {
    this.dictionaries.spots().subscribe({
      next: (spots) => this.spots.set(spots),
      error: () => this.spots.set([]),
    });

    // Предзаполнение из рекомендации перевозок (U001): ссылки воспроизводимы.
    const params = this.route.snapshot.queryParamMap;
    const senderRaw = params.get('senderSpotId');
    const recipientRaw = params.get('recipientSpotId');
    const senderSpotId = senderRaw === null ? null : Number(senderRaw) || null;
    const recipientSpotId = recipientRaw === null ? null : Number(recipientRaw) || null;

    this.prefill.set({
      senderSpotId,
      recipientSpotId,
      inventoryIds: [], // подбор предметов выполняется вручную
    });

    if (senderSpotId !== null) {
      this.inventoryApi
        .list({ page: 0, size: 100, spotId: senderSpotId, state: 'AVAILABLE' })
        .pipe(finalize(() => undefined))
        .subscribe({
          next: (page) => this.inventoryItems.set(page.content),
          error: () => this.inventoryItems.set([]),
        });
    }
  }

  protected onCreate(body: TransferCreateRequest): void {
    if (this.submitting()) {
      return;
    }
    this.submitting.set(true);
    this.store
      .create(body)
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: (transfer) => {
          this.toast.success('Перевозка создана');
          void this.router.navigate(['/app/transfers', transfer.id]);
        },
        error: (error: unknown) => {
          const problem = (error ?? {}) as { detail?: string; status?: number };
          this.toast.error(
            problem.detail ?? 'Не удалось создать перевозку',
            undefined,
            problem.status === 409 ? 'INVENTORY_NOT_ON_SPOT' : undefined,
          );
        },
      });
  }

  protected backToList(): void {
    void this.router.navigate(['/app/transfers']);
  }
}
