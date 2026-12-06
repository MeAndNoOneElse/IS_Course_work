import { provideZonelessChangeDetection } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';

import { TransferApi } from '@api/transfer.api';
import { ErrorMapper } from '@core/errors/error-mapper';
import { ToastService } from '@core/services/toast.service';
import { AddItemsDialog } from './add-items-dialog';
import { findButtonByText, rootText } from '../../../../../_shared8/ahead89-harness';
import {
  inventoryFixture,
  problem409Fixture,
  transferFixture,
} from '../../../../../_shared8/ahead89-fixtures';

describe('AddItemsDialog', () => {
  let fixture: ComponentFixture<AddItemsDialog>;
  let api: { addItems: ReturnType<typeof vi.fn> };
  let added: ReturnType<typeof vi.fn>;
  let closed: ReturnType<typeof vi.fn>;

  function create(): void {
    api = { addItems: vi.fn() };
    TestBed.configureTestingModule({
      imports: [AddItemsDialog],
      providers: [
        provideZonelessChangeDetection(),
        { provide: TransferApi, useValue: api },
        ErrorMapper,
        { provide: ToastService, useValue: { success: vi.fn(), error: vi.fn(), info: vi.fn(), warn: vi.fn() } },
      ],
    });
    fixture = TestBed.createComponent(AddItemsDialog);
    fixture.componentRef.setInput('transfer', transferFixture({ id: 71, status: 'CREATED' }));
    fixture.componentRef.setInput('candidates', [inventoryFixture({ id: 10, spotId: 1 })]);
    fixture.detectChanges();
    added = vi.fn();
    closed = vi.fn();
    fixture.componentInstance.added.subscribe(added);
    fixture.componentInstance.closed.subscribe(closed);
  }

  function root(): HTMLElement {
    return (document.body.querySelector<HTMLElement>('.p-dialog') ?? fixture.nativeElement) as HTMLElement;
  }

  it('shows candidates and adds selected items', () => {
    create();
    const updated = transferFixture({ id: 71, items: [{ inventoryId: 10 }] });
    api.addItems.mockReturnValue(of(updated));
    const checkbox = root().querySelector<HTMLInputElement>('input[type="checkbox"]');
    if (checkbox) {
      checkbox.checked = true;
      checkbox.dispatchEvent(new Event('change', { bubbles: true }));
    }
    (findButtonByText(root(), 'Добавить') ?? findButtonByText(root(), 'Сохранить'))?.click();
    fixture.detectChanges();

    expect(api.addItems).toHaveBeenCalledWith(71, expect.objectContaining({ inventoryIds: expect.any(Array) }));
    expect(added).toHaveBeenCalledWith(updated);
    expect(closed).toHaveBeenCalled();
  });

  it('keeps the dialog open on 409 TRANSFER_INVALID_STATE', () => {
    create();
    api.addItems.mockReturnValue(throwError(() => problem409Fixture('TRANSFER_INVALID_STATE')));
    (findButtonByText(root(), 'Добавить') ?? findButtonByText(root(), 'Сохранить'))?.click();
    fixture.detectChanges();
    expect(closed).not.toHaveBeenCalled();
    expect(rootText(fixture)).toContain('перевозка');
  });
});
