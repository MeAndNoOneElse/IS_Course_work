import {
  Component,
  OnInit,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import {
  FormArray,
  FormBuilder,
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';import { finalize } from 'rxjs';

import { InventoryApi } from '@api/inventory.api';
import { ErrorMapper } from '@core/errors/error-mapper';
import { RU } from '@core/i18n/ru';
import { DataInvalidationService } from '@core/services/data-invalidation.service';
import { ToastService } from '@core/services/toast.service';
import { toApiProblem } from '@features/public/api-problem.util';
import type { InventoryType, Spot } from '@models/catalog.model';
import type { PurchaseResponse } from '@models/inventory.model';
import { DialogShell } from '@shared/ui/dialog-shell/dialog-shell';

type PurchaseRow = FormGroup<{
  typeId: FormControl<number>;
  size: FormControl<number>;
  bookingPercent: FormControl<number>;
  purchasePrice: FormControl<number>;
  source: FormControl<string>;
  spotId: FormControl<number | null>;
  rentalPrice: FormControl<number | null>;
  /** fixes #13: количество единиц закупки. */
  quantity: FormControl<number>;
}>;

interface RowError {
  row: number;
  message: string;
}

const RENTAL_PRICE_NEEDS_SPOT = 'Укажите точку для тарифа';

/** Закупка инвентаря (U014, FR-UI-INV-09, `POST /inventory/purchases`) — только MANAGER. */
@Component({
  selector: 'gp-purchase-dialog',
  standalone: true,
  imports: [DialogShell, ReactiveFormsModule],
  templateUrl: './purchase-dialog.html',
  styleUrl: './purchase-dialog.scss',
})
export class PurchaseDialog implements OnInit {
  readonly types = input.required<InventoryType[]>();
  readonly spots = input.required<Spot[]>();
  readonly purchased = output<PurchaseResponse>();
  readonly closed = output<void>();

  protected readonly ru = RU;
  protected readonly rentalPriceNeedsSpot = RENTAL_PRICE_NEEDS_SPOT;

  private readonly api = inject(InventoryApi);
  private readonly toast = inject(ToastService);
  private readonly mapper = inject(ErrorMapper);
  private readonly invalidation = inject(DataInvalidationService);
  private readonly fb = inject(FormBuilder);

  protected readonly form = new FormGroup({
    items: new FormArray<PurchaseRow>([]),
  });

  protected readonly submitting = signal(false);
  protected readonly generalError = signal<string | null>(null);
  protected readonly rowErrors = signal<RowError[]>([]);

  protected get items(): FormArray<PurchaseRow> {
    return this.form.controls.items;
  }

  ngOnInit(): void {
    const first = this.items as FormArray<PurchaseRow>;
    first.push(this.createRow());
    const presetTypeId = this.primaryTypeId();
    if (presetTypeId > 0) {
      first.at(0).controls.typeId.setValue(presetTypeId, { emitEvent: false });
    }
  }

  protected addRow(): void {
    const row = this.createRow();
    const presetTypeId = this.primaryTypeId();
    if (presetTypeId > 0) {
      row.controls.typeId.setValue(presetTypeId, { emitEvent: false });
    }
    this.items.push(row);
  }

  protected removeRow(index: number): void {
    if (this.items.length <= 1) {
      return;
    }
    this.items.removeAt(index);
  }

  protected close(): void {
    this.closed.emit();
  }

  protected async submit(): Promise<void> {
    this.form.markAllAsTouched();
    this.generalError.set(null);
    this.rowErrors.set([]);

    if (this.form.invalid || this.items.length === 0 || this.submitting()) {
      return;
    }

    const rows = this.items.controls.map((row) => row.getRawValue());

    // Клиентская проверка: rentalPrice без точки блокирует отправку.
    const clientErrors: RowError[] = [];
    for (let index = 0; index < rows.length; index += 1) {
      if (rows[index].rentalPrice !== null && rows[index].spotId === null) {
        clientErrors.push({ row: index, message: RENTAL_PRICE_NEEDS_SPOT });
      }
    }
    if (clientErrors.length > 0) {
      this.rowErrors.set(clientErrors);
      return;
    }

    const body = {
      items: rows.map((row) => ({
        typeId: row.typeId,
        size: row.size,
        bookingPercent: row.bookingPercent,
        purchasePrice: row.purchasePrice,
        source: row.source.trim(),
        spotId: row.spotId ?? undefined,
        rentalPrice: row.rentalPrice ?? undefined,
        /** fixes #13: количество единиц закупки. */
        quantity: row.quantity,
      })),
    };

    this.submitting.set(true);
    this.api
      .purchase(body)
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: (response) => {
          this.toast.success(`Закуплено ${response.items.length} предметов`);
          this.invalidation.invalidate('inventory', 'analytics');
          this.purchased.emit(response);
          this.closed.emit();
        },
        error: (error: unknown) => this.onError(error),
      });
  }

  protected rowError(index: number): RowError | undefined {
    return this.rowErrors().find((error) => error.row === index);
  }

  private onError(error: unknown): void {
    const problem = toApiProblem(error);
    const presentation = this.mapper.present(problem);

    if (problem.errors.length > 0) {
      this.rowErrors.set(
        problem.errors.map((fieldError) => ({
          row: parseRowFromField(fieldError.field),
          message: `${fieldError.field}: ${fieldError.message}`,
        })),
      );
      this.toast.warn(presentation.message, presentation.detail);
      return;
    }

    this.generalError.set(
      problem.status === 409 ? 'Конфликт данных при закупке' : presentation.message,
    );
    this.toast.error(presentation.message, presentation.detail, presentation.code);
  }

  private createRow(): PurchaseRow {
    return this.fb.nonNullable.group({
      typeId: this.fb.nonNullable.control<number>(0, [Validators.required]),
      size: this.fb.nonNullable.control<number>(155, [Validators.required, Validators.min(1)]),
      bookingPercent: this.fb.nonNullable.control<number>(10, [
        Validators.required,
        Validators.min(0),
        Validators.max(100),
      ]),
      purchasePrice: this.fb.nonNullable.control<number>(0, [
        Validators.required,
        Validators.min(0),
      ]),
      source: this.fb.nonNullable.control<string>('', [
        Validators.required,
        Validators.maxLength(255),
      ]),
      spotId: this.fb.control<number | null>(null),
      rentalPrice: this.fb.control<number | null>(null, [Validators.min(0)]),
      /** fixes #13: количество единиц закупки (по умолчанию 1). */
      quantity: this.fb.nonNullable.control<number>(1, [Validators.required, Validators.min(1)]),
    });
  }

  private primaryTypeId(): number {
    return this.types()[0]?.id ?? 0;
  }
}

function parseRowFromField(field: string): number {
  const match = /items\[(\d+)\]/.exec(field);
  if (!match) {
    return 0;
  }
  return Number(match[1]);
}
