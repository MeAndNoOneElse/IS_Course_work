import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';
import { finalize } from 'rxjs';

import { RU } from '@core/i18n/ru';
import { ErrorMapper } from '@core/errors/error-mapper';
import { PageTitleService } from '@core/services/page-title.service';
import { SessionService } from '@core/auth/session.service';
import { ConfirmService } from '@core/services/confirm.service';
import { ToastService } from '@core/services/toast.service';
import type { InventoryItem } from '@models/inventory.model';
import { toApiProblem } from '@features/public/api-problem.util';
import { MoneyPipe } from '@shared/pipes/money.pipe';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { LoadingSkeleton } from '@shared/ui/loading-skeleton/loading-skeleton';
import { PageHeader } from '@shared/ui/page-header/page-header';
import { StatusBadge } from '@shared/ui/status-badge/status-badge';

import { TransferDetailStore } from './transfer-detail.store';
import { AddItemsDialog } from './add-transfer-items-dialog/add-transfer-items-dialog';

@Component({
  selector: 'gp-transfer-detail-page',
  standalone: true,
  imports: [
    PageHeader,
    LoadingSkeleton,
    ErrorPanel,
    StatusBadge,
    MoneyPipe,
    AddItemsDialog,
  ],
  templateUrl: './transfer-detail-page.html',
  styleUrl: './transfer-detail-page.scss',
})
export class TransferDetailPage implements OnInit {
  protected readonly ru = RU;

  protected readonly store = inject(TransferDetailStore);
  protected readonly session = inject(SessionService);
  private readonly confirm = inject(ConfirmService);
  private readonly toast = inject(ToastService);
  private readonly titles = inject(PageTitleService);
  private readonly errorMapper = inject(ErrorMapper);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly addItemsOpen = signal(false);
  protected readonly candidates = signal<InventoryItem[]>([]);
  protected readonly candidatesLoading = signal(false);
  protected readonly busy = signal(false);

  ngOnInit(): void {
    this.route.paramMap
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((params) => {
        const id = Number(params.get('id'));
        this.store.load(id);
        this.titles.set(`Перевозка №${id}`);
      });
  }

  /** Сотрудник своей точки-отправителя (или менеджер) может менять состав. */
  protected readonly canManageItems = computed(() => {
    const transfer = this.store.item();
    if (!transfer) {
      return false;
    }
    if (this.session.isManager()) {
      return statusAllows(transfer.status, ['CREATED']);
    }
    const spotId = this.session.user()?.spotId ?? null;
    return (
      spotId !== null &&
      spotId === transfer.senderSpotId &&
      statusAllows(transfer.status, ['CREATED'])
    );
  });

  protected readonly canShip = computed(() => {
    const transfer = this.store.item();
    if (!transfer) {
      return false;
    }
    if (this.session.isManager()) {
      return statusAllows(transfer.status, ['CREATED']) && transfer.items.length > 0;
    }
    const spotId = this.session.user()?.spotId ?? null;
    return (
      spotId !== null &&
      spotId === transfer.senderSpotId &&
      statusAllows(transfer.status, ['CREATED']) &&
      transfer.items.length > 0
    );
  });

  protected readonly canDeliver = computed(() => {
    const transfer = this.store.item();
    if (!transfer) {
      return false;
    }
    if (this.session.isManager()) {
      return statusAllows(transfer.status, ['IN_TRANSIT']);
    }
    const spotId = this.session.user()?.spotId ?? null;
    return (
      spotId !== null &&
      spotId === transfer.recipientSpotId &&
      statusAllows(transfer.status, ['IN_TRANSIT'])
    );
  });

  protected readonly canCancel = computed(() => {
    const transfer = this.store.item();
    if (!transfer || !this.session.isManager()) {
      return false;
    }
    return statusAllows(transfer.status, ['CREATED', 'IN_TRANSIT']);
  });

  protected openAddItems(): void {
    const transfer = this.store.item();
    if (!transfer) {
      return;
    }
    this.candidatesLoading.set(true);
    this.addItemsOpen.set(true);
    this.store
      .loadCandidates(transfer.senderSpotId)
      .pipe(finalize(() => this.candidatesLoading.set(false)))
      .subscribe({
        next: (items) => this.candidates.set(items),
        error: () => this.candidates.set([]),
      });
  }

  protected onItemsAdded(): void {
    const id = Number(this.route.snapshot.paramMap.get('id'));
    this.store.refresh(id);
    this.toast.success('Предметы добавлены в посылку');
  }

  protected async onRemoveItem(inventoryId: number): Promise<void> {
    const transfer = this.store.item();
    if (!transfer || this.busy()) {
      return;
    }
    const confirmed = await this.confirm.confirm({
      header: 'Изъятие предмета',
      message: `Убрать предмет №${inventoryId} из посылки? Он вернётся в остатки точки-отправителя.`,
      acceptLabel: 'Убрать',
      destructive: false,
    });
    if (!confirmed) {
      return;
    }
    this.busy.set(true);
    this.store
      .removeItem(transfer.id, inventoryId)
      .pipe(finalize(() => this.busy.set(false)))
      .subscribe({
        next: (updated) => {
          this.store.refresh(updated.id);
          this.toast.success('Предмет возвращён на точку');
        },
        error: (error: unknown) => this.onActionError(error),
      });
  }

  protected async onShip(): Promise<void> {
    const transfer = this.store.item();
    if (!transfer || this.busy()) {
      return;
    }
    const confirmed = await this.confirm.confirm({
      header: 'Отправка перевозки',
      message: 'Перевозка помечается «В пути». Состав изменить будет нельзя.',
      acceptLabel: 'Отправить',
    });
    if (!confirmed) {
      return;
    }
    this.busy.set(true);
    this.store
      .ship(transfer.id)
      .pipe(finalize(() => this.busy.set(false)))
      .subscribe({
        next: (updated) => {
          this.store.refresh(updated.id);
          this.toast.success('Перевозка отправлена');
        },
        error: (error: unknown) => this.onActionError(error),
      });
  }

  protected async onDeliver(): Promise<void> {
    const transfer = this.store.item();
    if (!transfer || this.busy()) {
      return;
    }
    const confirmed = await this.confirm.confirm({
      header: 'Приём перевозки',
      message:
        'Подтвердите приём всей посылки. Недостача и повреждения при приёмке в системе не фиксируются.',
      acceptLabel: 'Принять',
    });
    if (!confirmed) {
      return;
    }
    this.busy.set(true);
    this.store
      .deliver(transfer.id)
      .pipe(finalize(() => this.busy.set(false)))
      .subscribe({
        next: (updated) => {
          this.store.refresh(updated.id);
          this.toast.success('Перевозка принята');
        },
        error: (error: unknown) => this.onActionError(error),
      });
  }

  protected async onCancel(): Promise<void> {
    const transfer = this.store.item();
    if (!transfer || this.busy()) {
      return;
    }
    const confirmed = await this.confirm.confirm({
      header: 'Отмена перевозки',
      message: 'Отменить перевозку? Предметы вернутся на точку-отправителя.',
      acceptLabel: 'Отменить перевозку',
      destructive: true,
    });
    if (!confirmed) {
      return;
    }
    this.busy.set(true);
    this.store
      .cancel(transfer.id)
      .pipe(finalize(() => this.busy.set(false)))
      .subscribe({
        next: (updated) => {
          this.store.refresh(updated.id);
          this.toast.success('Перевозка отменена');
        },
        error: (error: unknown) => this.onActionError(error),
      });
  }

  protected retry(): void {
    const id = Number(this.route.snapshot.paramMap.get('id'));
    this.store.refresh(id);
  }

  protected backToList(): void {
    void this.router.navigate(['/app/transfers']);
  }

  private onActionError(error: unknown): void {
    const problem = toApiProblem(error);
    const presentation = this.errorMapper.present(problem);
    this.toast.error(presentation.message, presentation.detail, presentation.code);
    const id = Number(this.route.snapshot.paramMap.get('id'));
    this.store.refresh(id);
  }
}

function statusAllows(current: string, statuses: readonly string[]): boolean {
  return statuses.includes(current);
}
