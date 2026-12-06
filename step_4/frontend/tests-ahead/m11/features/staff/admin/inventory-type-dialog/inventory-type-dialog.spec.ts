import { provideZonelessChangeDetection } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { ErrorMapper } from '@core/errors/error-mapper';
import { ToastService } from '@core/services/toast.service';
import { InventoryTypesStore } from '../inventory-types.store';
import { InventoryTypeDialog } from './inventory-type-dialog';
import { findButtonByText, setField } from '../../../../../_shared10/ahead1011-harness';
import { inventoryTypeFixture } from '../../../../../_shared10/ahead1011-fixtures';

describe('InventoryTypeDialog', () => {
  let fixture: ComponentFixture<InventoryTypeDialog>;
  let store: { create: ReturnType<typeof vi.fn>; update: ReturnType<typeof vi.fn> };
  let saved: ReturnType<typeof vi.fn>;
  let closed: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    store = { create: vi.fn(), update: vi.fn() };
    TestBed.configureTestingModule({
      imports: [InventoryTypeDialog],
      providers: [
        provideZonelessChangeDetection(),
        { provide: InventoryTypesStore, useValue: store },
        ErrorMapper,
        { provide: ToastService, useValue: { success: vi.fn(), error: vi.fn(), info: vi.fn(), warn: vi.fn() } },
      ],
    });
    fixture = TestBed.createComponent(InventoryTypeDialog);
    fixture.componentRef.setInput('inventoryType', null);
    fixture.detectChanges();
    saved = vi.fn();
    closed = vi.fn();
    fixture.componentInstance.saved.subscribe(saved);
    fixture.componentInstance.closed.subscribe(closed);
  });

  function root(): HTMLElement {
    return (document.body.querySelector<HTMLElement>('.p-dialog') ?? fixture.nativeElement) as HTMLElement;
  }

  it('saves name and optional durabilityDays', () => {
    store.create.mockReturnValue(of(inventoryTypeFixture({ durabilityDays: null })));
    setField(root(), 'name', 'Горные лыжи');
    (findButtonByText(root(), 'Создать') ?? findButtonByText(root(), 'Сохранить'))?.click();
    expect(store.create).toHaveBeenCalledWith(expect.objectContaining({ name: 'Горные лыжи' }));
    expect(saved).toHaveBeenCalled();
    expect(closed).toHaveBeenCalled();
  });
});
