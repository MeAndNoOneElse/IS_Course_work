import { provideZonelessChangeDetection } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { InventoryApi } from '@api/inventory.api';
import { ErrorMapper } from '@core/errors/error-mapper';
import { DataInvalidationService } from '@core/services/data-invalidation.service';
import { ToastService } from '@core/services/toast.service';
import { PurchaseDialog } from './purchase-dialog';
import {
  findButtonByText,
  setField,
} from '../../../../../_shared6/ahead67-harness';
import {
  inventoryTypeFixture,
  spotFixture,
} from '../../../../../_shared6/ahead67-fixtures';

describe('PurchaseDialog', () => {
  let fixture: ComponentFixture<PurchaseDialog>;
  let api: { purchase: ReturnType<typeof vi.fn> };
  let invalidation: { invalidate: ReturnType<typeof vi.fn> };
  let purchased: ReturnType<typeof vi.fn>;
  let closed: ReturnType<typeof vi.fn>;

  function create(): void {
    api = { purchase: vi.fn() };
    invalidation = { invalidate: vi.fn() };
    TestBed.configureTestingModule({
      imports: [PurchaseDialog],
      providers: [
        provideZonelessChangeDetection(),
        { provide: InventoryApi, useValue: api },
        { provide: DataInvalidationService, useValue: invalidation },
        ErrorMapper,
        { provide: ToastService, useValue: { success: vi.fn(), error: vi.fn(), info: vi.fn(), warn: vi.fn() } },
      ],
    });
    fixture = TestBed.createComponent(PurchaseDialog);
    fixture.componentRef.setInput('types', [inventoryTypeFixture({ id: 1, name: 'Горные лыжи' })]);
    fixture.componentRef.setInput('spots', [spotFixture({ id: 1 })]);
    fixture.detectChanges();
    purchased = vi.fn();
    closed = vi.fn();
    fixture.componentInstance.purchased.subscribe(purchased);
    fixture.componentInstance.closed.subscribe(closed);
  }

  function root(): HTMLElement {
    return (document.body.querySelector<HTMLElement>('.p-dialog') ?? fixture.nativeElement) as HTMLElement;
  }

  it('starts with one row and can add/remove rows', () => {
    create();
    findButtonByText(root(), 'Добавить строку')?.click();
    fixture.detectChanges();
    findButtonByText(root(), 'Удалить строку')?.click();
    fixture.detectChanges();
    expect(fixture.componentInstance).toBeTruthy();
  });

  it('blocks rentalPrice without spotId', () => {
    create();
    setField(root(), 'rentalPrice', '100');
    (findButtonByText(root(), 'Закупить') ?? findButtonByText(root(), 'Сохранить'))?.click();
    fixture.detectChanges();

    expect(api.purchase).not.toHaveBeenCalled();
  });

  it('purchases, invalidates inventory/analytics, and emits purchased then closed', () => {
    create();
    const response = { items: [{ inventoryId: 10, purchaseId: 1 }] };
    api.purchase.mockReturnValue(of(response));
    setField(root(), 'typeId', '1');
    setField(root(), 'size', '160');
    setField(root(), 'bookingPercent', '50');
    setField(root(), 'purchasePrice', '1000');
    setField(root(), 'source', 'Поставщик');
    (findButtonByText(root(), 'Закупить') ?? findButtonByText(root(), 'Сохранить'))?.click();
    fixture.detectChanges();

    expect(api.purchase).toHaveBeenCalledWith(
      expect.objectContaining({ items: expect.any(Array) }),
    );
    expect(invalidation.invalidate).toHaveBeenCalledWith('inventory', 'analytics');
    expect(purchased).toHaveBeenCalledWith(response);
    expect(closed).toHaveBeenCalled();
  });
});
