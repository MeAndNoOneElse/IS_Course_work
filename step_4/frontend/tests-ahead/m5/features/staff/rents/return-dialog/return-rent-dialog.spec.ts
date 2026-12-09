import { provideZonelessChangeDetection } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';

import { ErrorMapper } from '@core/errors/error-mapper';
import { ToastService } from '@core/services/toast.service';
import { StaffRentsStore } from '../staff-rents.store';
import { ReturnRentDialog } from './return-dialog';
import { byControl, findButtonByText, rootText, setField } from '../../../../../_shared4/ahead45-harness';
import {
  problem400Fixture,
  problem403Fixture,
  problem409Fixture,
  rentFixture,
  returnResponseFixture,
} from '../../../../../_shared4/ahead45-fixtures';

function storeMock() {
  return { returnRent: vi.fn() };
}

// Covers PLAYBOOK §8 M5 ReturnRentDialog contract, Module M5. No Router.
describe('ReturnRentDialog', () => {
  let fixture: ComponentFixture<ReturnRentDialog>;
  let store: ReturnType<typeof storeMock>;
  let returned: ReturnType<typeof vi.fn>;
  let closed: ReturnType<typeof vi.fn>;

  function create(): void {
    store = storeMock();
    TestBed.configureTestingModule({
      imports: [ReturnRentDialog],
      providers: [
        provideZonelessChangeDetection(),
        { provide: StaffRentsStore, useValue: store },
        ErrorMapper,
        { provide: ToastService, useValue: { success: vi.fn(), error: vi.fn(), info: vi.fn(), warn: vi.fn() } },
      ],
    });
    fixture = TestBed.createComponent(ReturnRentDialog);
    fixture.componentRef.setInput('rent', rentFixture({ id: 51, state: 'ACTIVE' }));
    fixture.detectChanges();
    returned = vi.fn();
    closed = vi.fn();
    fixture.componentInstance.returned.subscribe(returned);
    fixture.componentInstance.closed.subscribe(closed);
  }

  function root(): HTMLElement {
    return (document.body.querySelector<HTMLElement>('.p-dialog') ??
      fixture.nativeElement) as HTMLElement;
  }

  function setDamaged(value: boolean): void {
    const input = root().querySelector<HTMLInputElement>('input[type="checkbox"]');
    if (input) {
      input.checked = value;
      input.dispatchEvent(new Event('change', { bubbles: true }));
    } else {
      byControl(root(), 'damaged')?.click();
    }
    fixture.detectChanges();
  }

  function submit(): void {
    const button =
      findButtonByText(root(), 'Принять возврат') ??
      findButtonByText(root(), 'Подтвердить');
    button?.click();
    fixture.detectChanges();
  }

  it('blocks damaged=true without a description', () => {
    create();
    setDamaged(true);
    submit();

    expect(store.returnRent).not.toHaveBeenCalled();
    expect((root().textContent ?? '')).toContain('Опишите повреждение');
  });

  it('returns undamaged inventory and emits returned then closed', () => {
    create();
    const response = returnResponseFixture();
    store.returnRent.mockReturnValue(of(response));
    submit();

    const [id, body] = store.returnRent.mock.calls[0] as [number, { damaged: boolean; description?: string | null }];
    expect(id).toBe(51);
    expect(body.damaged).toBe(false);
    expect(body.description ?? null).toBeNull();
    expect(returned).toHaveBeenCalledWith(response);
    expect(closed).toHaveBeenCalled();
  });

  it('sends damaged=true with the description', () => {
    create();
    const response = returnResponseFixture({ inventoryState: 'NEEDS_REPAIR', repairRequestId: 61 });
    store.returnRent.mockReturnValue(of(response));
    setDamaged(true);
    setField(root(), 'description', 'Скол на канте');
    submit();

    expect(store.returnRent).toHaveBeenCalledWith(51, {
      damaged: true,
      description: 'Скол на канте',
    });
    expect(returned).toHaveBeenCalledWith(response);
  });

  it.each([
    ['RENT_ALREADY_CLOSED', problem409Fixture('RENT_ALREADY_CLOSED')],
    ['VALIDATION_ERROR', problem400Fixture([{ field: 'description', message: 'Слишком длинное описание' }])],
    ['FORBIDDEN', problem403Fixture()],
  ])('keeps the dialog open on %s', (_label, problem) => {
    create();
    store.returnRent.mockReturnValue(throwError(() => problem));
    submit();

    expect((root().textContent ?? '')).toContain(problem.detail || problem.errors[0]?.message || '');
    expect(closed).not.toHaveBeenCalled();
    expect(returned).not.toHaveBeenCalled();
  });
  it('does not render U019 actions', () => {
    create();
    for (const label of [
      '\u0423\u0432\u0435\u0434\u043e\u043c\u0438\u0442\u044c \u043a\u043b\u0438\u0435\u043d\u0442\u0430',
      '\u041e\u0442\u043c\u0435\u043d\u0438\u0442\u044c \u0431\u0440\u043e\u043d\u044c \u0438\u0437-\u0437\u0430 \u043f\u043e\u043b\u043e\u043c\u043a\u0438',
      '\u041f\u043e\u043a\u0430\u0437\u0430\u0442\u044c \u0431\u0440\u043e\u043d\u0438 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430',
    ]) {
      expect(findButtonByText(root(), label)).toBeNull();
    }
  });
  it('emits returned with BOOKED and repairRequestId', () => {
    create();
    const response = returnResponseFixture({ inventoryState: 'BOOKED', repairRequestId: 61 });
    store.returnRent.mockReturnValue(of(response));
    submit();
    expect(returned).toHaveBeenCalledWith(expect.objectContaining({ inventoryState: 'BOOKED', repairRequestId: 61 }));
  });
});
