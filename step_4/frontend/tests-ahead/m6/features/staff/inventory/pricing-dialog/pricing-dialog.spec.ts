import { provideZonelessChangeDetection } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';

import { InventoryApi } from '@api/inventory.api';
import { ErrorMapper } from '@core/errors/error-mapper';
import { ToastService } from '@core/services/toast.service';
import { PricingDialog } from './pricing-dialog';
import { byControl, findButtonByText, setField } from '../../../../../_shared6/ahead67-harness';
import {
  inventoryFixture,
  problem400Fixture,
  problem404Fixture,
  spotFixture,
} from '../../../../../_shared6/ahead67-fixtures';

describe('PricingDialog', () => {
  let fixture: ComponentFixture<PricingDialog>;
  let api: { setPricing: ReturnType<typeof vi.fn> };
  let saved: ReturnType<typeof vi.fn>;
  let closed: ReturnType<typeof vi.fn>;

  function create(): void {
    api = { setPricing: vi.fn() };
    TestBed.configureTestingModule({
      imports: [PricingDialog],
      providers: [
        provideZonelessChangeDetection(),
        { provide: InventoryApi, useValue: api },
        ErrorMapper,
        { provide: ToastService, useValue: { success: vi.fn(), error: vi.fn(), info: vi.fn(), warn: vi.fn() } },
      ],
    });
    fixture = TestBed.createComponent(PricingDialog);
    fixture.componentRef.setInput('inventory', inventoryFixture({ id: 10 }));
    fixture.componentRef.setInput('spots', [spotFixture()]);
    fixture.detectChanges();
    saved = vi.fn();
    closed = vi.fn();
    fixture.componentInstance.saved.subscribe(saved);
    fixture.componentInstance.closed.subscribe(closed);
  }

  function root(): HTMLElement {
    return (document.body.querySelector<HTMLElement>('.p-dialog') ?? fixture.nativeElement) as HTMLElement;
  }

  function submit(): void {
    (findButtonByText(root(), 'Сохранить') ?? findButtonByText(root(), 'Тариф'))?.click();
    fixture.detectChanges();
  }

  it('blocks a negative price', () => {
    create();
    setField(root(), 'price', '-1');
    submit();
    expect(api.setPricing).not.toHaveBeenCalled();
    expect(byControl(root(), 'price')).not.toBeNull();
  });

  it('saves and emits saved then closed', () => {
    create();
    api.setPricing.mockReturnValue(of(void 0));
    setField(root(), 'spotId', '1');
    setField(root(), 'price', '1500');
    submit();

    expect(api.setPricing).toHaveBeenCalledWith(
      10,
      expect.objectContaining({ price: 1500 }),
    );
    expect(saved).toHaveBeenCalled();
    expect(closed).toHaveBeenCalled();
  });

  it.each([
    ['404', problem404Fixture()],
    ['400', problem400Fixture([{ field: 'price', message: 'Некорректная цена' }])],
  ])('keeps the dialog open on %s', (_label, problem) => {
    create();
    api.setPricing.mockReturnValue(throwError(() => problem));
    setField(root(), 'price', '1500');
    submit();
    expect(closed).not.toHaveBeenCalled();
  });
});
