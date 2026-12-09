import { provideZonelessChangeDetection } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';

import { InventoryApi } from '@api/inventory.api';
import { ErrorMapper } from '@core/errors/error-mapper';
import { DataInvalidationService } from '@core/services/data-invalidation.service';
import { ConfirmService } from '@core/services/confirm.service';
import { ToastService } from '@core/services/toast.service';
import { WriteOffDialog } from './write-off-dialog';
import {
  byControl,
  findButtonByText,
  setField,
} from '../../../../../_shared6/ahead67-harness';
import {
  inventoryFixture,
  problem409Fixture,
} from '../../../../../_shared6/ahead67-fixtures';

describe('WriteOffDialog', () => {
  let fixture: ComponentFixture<WriteOffDialog>;
  let api: { writeOff: ReturnType<typeof vi.fn> };
  let invalidation: { invalidate: ReturnType<typeof vi.fn> };
  let writtenOff: ReturnType<typeof vi.fn>;
  let closed: ReturnType<typeof vi.fn>;

  function create(): void {
    api = { writeOff: vi.fn() };
    invalidation = { invalidate: vi.fn() };
    TestBed.configureTestingModule({
      imports: [WriteOffDialog],
      providers: [
        provideZonelessChangeDetection(),
        { provide: InventoryApi, useValue: api },
        { provide: DataInvalidationService, useValue: invalidation },
        { provide: ConfirmService, useValue: { confirm: vi.fn().mockResolvedValue(true) } },
        ErrorMapper,
        { provide: ToastService, useValue: { success: vi.fn(), error: vi.fn(), info: vi.fn(), warn: vi.fn() } },
      ],
    });
    fixture = TestBed.createComponent(WriteOffDialog);
    fixture.componentRef.setInput('inventory', inventoryFixture({ id: 10 }));
    fixture.detectChanges();
    writtenOff = vi.fn();
    closed = vi.fn();
    fixture.componentInstance.writtenOff.subscribe(writtenOff);
    fixture.componentInstance.closed.subscribe(closed);
  }

  function root(): HTMLElement {
    return (document.body.querySelector<HTMLElement>('.p-dialog') ?? fixture.nativeElement) as HTMLElement;
  }

  function submit(): void {
    (findButtonByText(root(), 'Списать') ?? findButtonByText(root(), 'Подтвердить'))?.click();
    fixture.detectChanges();
  }

  it('requires a write-off reason', () => {
    create();
    submit();
    expect(api.writeOff).not.toHaveBeenCalled();
  });

  it('writes off, invalidates inventory/analytics, and emits writtenOff then closed', () => {
    create();
    api.writeOff.mockReturnValue(of(void 0));
    setField(root(), 'reason', 'LOST');
    setField(root(), 'exploitationDays', '30');
    submit();

    expect(api.writeOff).toHaveBeenCalledWith(
      10,
      expect.objectContaining({ reason: 'LOST' }),
    );
    expect(invalidation.invalidate).toHaveBeenCalledWith('inventory', 'analytics');
    expect(writtenOff).toHaveBeenCalled();
    expect(closed).toHaveBeenCalled();
  });

  it('keeps the dialog open on 409 INVENTORY_NOT_AVAILABLE', () => {
    create();
    api.writeOff.mockReturnValue(throwError(() => problem409Fixture('INVENTORY_NOT_AVAILABLE')));
    setField(root(), 'reason', 'LOST');
    submit();

    expect(closed).not.toHaveBeenCalled();
    expect(writtenOff).not.toHaveBeenCalled();
  });
});
