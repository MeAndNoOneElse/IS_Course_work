import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';

import { RU } from '@core/i18n/ru';
import { PageTitleService } from '@core/services/page-title.service';
import type { TransferAdvice } from '@models/analytics.model';
import { MoneyPipe } from '@shared/pipes/money.pipe';
import { EmptyState } from '@shared/ui/empty-state/empty-state';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { LoadingSkeleton } from '@shared/ui/loading-skeleton/loading-skeleton';
import { PageHeader } from '@shared/ui/page-header/page-header';

import { TransferAdviceStore } from './transfer-advice.store';

/** Рекомендации по перевозкам (U001, FR-UI-ANL-07). */
@Component({
  selector: 'gp-transfer-advice-page',
  standalone: true,
  imports: [PageHeader, LoadingSkeleton, EmptyState, ErrorPanel, MoneyPipe, FormsModule],
  templateUrl: './transfer-advice-page.html',
  styleUrl: './transfer-advice-page.scss',
})
export class TransferAdvicePage implements OnInit {
  protected readonly ru = RU;
  protected readonly list = inject(TransferAdviceStore);
  // Псевдоним для шаблона: store — то же хранилище рекомендаций.
  protected readonly store = this.list;

  protected readonly spotNames = signal<Record<number, string>>({});
  protected readonly horizonDays = signal(3);

  private readonly titles = inject(PageTitleService);
  private readonly router = inject(Router);

  ngOnInit(): void {
    this.titles.set('Рекомендации по перевозкам');
    this.store.load();
  }

  protected onApplyHorizon(): void {
    this.store.load(this.horizonDays());
  }

  protected async openTransfer(item: TransferAdvice): Promise<void> {
    const prefill = this.store.createTransferPrefill(item);
    await this.router.navigate(['/app/transfers/new'], {
      queryParams: {
        senderSpotId: prefill.senderSpotId,
        recipientSpotId: prefill.recipientSpotId,
      },
    });
  }
}
