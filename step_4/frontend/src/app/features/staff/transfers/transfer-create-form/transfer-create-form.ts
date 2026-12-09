import { Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RU } from '@core/i18n/ru';
import type { Spot } from '@models/catalog.model';
import type { InventoryItem } from '@models/inventory.model';
import type { TransferCreateRequest } from '@models/transfer.model';

export interface TransferCreateQuery {
  senderSpotId: number | null;
  recipientSpotId: number | null;
  inventoryIds: number[];
}

/** Форма создания перевозки (U002, FR-UI-TRF-03). API выполняет страница. */
@Component({
  selector: 'gp-transfer-create-form',
  standalone: true,
  imports: [ReactiveFormsModule],
  templateUrl: './transfer-create-form.html',
  styleUrl: './transfer-create-form.scss',
})
export class TransferCreateForm {
  readonly spots = input.required<Spot[]>();
  readonly inventoryItems = input.required<InventoryItem[]>();
  readonly query = input<TransferCreateQuery>({
    senderSpotId: null,
    recipientSpotId: null,
    inventoryIds: [],
  });

  readonly create = output<TransferCreateRequest>();
  readonly closed = output<void>();
  readonly submitting = input(false);

  protected readonly ru = RU;

  private readonly fb = inject(FormBuilder);

  protected readonly form = this.fb.nonNullable.group({
    senderSpotId: this.fb.nonNullable.control<number | null>(null, Validators.required),
    recipientSpotId: this.fb.nonNullable.control<number | null>(null, Validators.required),
    price: this.fb.nonNullable.control<number>(0, [Validators.required, Validators.min(0)]),
    inventoryIds: this.fb.nonNullable.control<number[]>([]),
  });

  protected readonly errorMessage = signal<string | null>(null);
  private readonly prefilled = signal(false);

  private readonly prefillEffect = effect(() => {
    if (this.prefilled() || this.spots().length === 0) {
      return;
    }
    const query = this.query();
    this.form.patchValue(
      {
        senderSpotId: query.senderSpotId,
        recipientSpotId: query.recipientSpotId,
        inventoryIds: query.inventoryIds,
      },
      { emitEvent: false },
    );
    this.prefilled.set(true);
  });

  protected readonly selectedItems = computed(() => {
    const ids = new Set(this.form.getRawValue().inventoryIds);
    return this.inventoryItems().filter((item) => ids.has(item.id));
  });

  protected onToggleItem(id: number, checked: boolean): void {
    const ids = new Set(this.form.getRawValue().inventoryIds);
    if (checked) {
      ids.add(id);
    } else {
      ids.delete(id);
    }
    this.form.controls.inventoryIds.setValue([...ids]);
  }

  protected isChecked(id: number): boolean {
    return this.form.getRawValue().inventoryIds.includes(id);
  }

  protected close(): void {
    this.closed.emit();
  }

  protected submit(): void {
    this.form.markAllAsTouched();
    this.errorMessage.set(null);

    const value = this.form.getRawValue();
    if (value.senderSpotId === null || value.recipientSpotId === null) {
      this.errorMessage.set('Выберите обе точки проката');
      return;
    }
    if (value.senderSpotId === value.recipientSpotId) {
      this.errorMessage.set('Точки-отправитель и получатель должны различаться');
      return;
    }
    if (this.submitting()) {
      return;
    }
    this.create.emit({
      senderSpotId: value.senderSpotId,
      recipientSpotId: value.recipientSpotId,
      price: Number(value.price),
      inventoryIds: value.inventoryIds.length > 0 ? value.inventoryIds : undefined,
    });
  }
}
