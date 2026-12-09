import { Component, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { finalize } from 'rxjs';

import { RU } from '@core/i18n/ru';
import type { InventoryItem } from '@models/inventory.model';
import type { Transfer } from '@models/transfer.model';
import { DialogShell } from '@shared/ui/dialog-shell/dialog-shell';

import { TransferDetailStore } from '../transfer-detail.store';

/** Диалог упаковки предметов (U003, FR-UI-TRF-04). U004-альтернатива (недостача) не поддержана API. */
@Component({
  selector: 'gp-add-items-dialog',
  standalone: true,
  imports: [DialogShell, FormsModule],
  templateUrl: './add-transfer-items-dialog.html',
  styleUrl: './add-transfer-items-dialog.scss',
})
export class AddItemsDialog {
  readonly transfer = input.required<Transfer>();
  readonly candidates = input.required<InventoryItem[]>();
  readonly added = output<Transfer>();
  readonly closed = output<void>();

  protected readonly ru = RU;

  private readonly store = inject(TransferDetailStore);

  protected readonly selected = signal<Set<number>>(new Set());
  protected readonly searchTerm = signal('');
  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);

  protected close(): void {
    this.closed.emit();
  }

  protected filteredCandidates(): InventoryItem[] {
    const term = this.searchTerm().trim().toLocaleLowerCase('ru-RU');
    if (term.length === 0) {
      return this.candidates();
    }
    return this.candidates().filter(
      (item) =>
        item.typeName.toLocaleLowerCase('ru-RU').includes(term) ||
        String(item.size).includes(term) ||
        String(item.id).includes(term),
    );
  }

  protected isChecked(id: number): boolean {
    return this.selected().has(id);
  }

  protected toggle(id: number, checked: boolean): void {
    this.selected.update((current) => {
      const next = new Set(current);
      if (checked) {
        next.add(id);
      } else {
        next.delete(id);
      }
      return next;
    });
  }

  protected submit(): void {
    if (this.submitting()) {
      return;
    }
    const inventoryIds = [...this.selected()];
    if (inventoryIds.length === 0) {
      this.errorMessage.set('Выберите хотя бы один предмет');
      return;
    }

    this.errorMessage.set(null);
    this.submitting.set(true);
    this.store
      .addItems(this.transfer().id, { inventoryIds })
      // Дубликат отправки невозможен: кнопка блокируется на время запроса.
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: (transfer) => {
          this.added.emit(transfer);
          this.closed.emit();
        },
        error: (error: unknown) => {
          const problem = (error ?? {}) as { status?: number; detail?: string };
          this.errorMessage.set(
            problem.status === 409
              ? (problem.detail ??
                  'Предмет уже в другой посылке или недоступен для упаковки')
              : (problem.detail ?? 'Не удалось добавить предметы'),
          );
        },
      });
  }
}
