import { provideZonelessChangeDetection } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';

import { ErrorMapper } from '@core/errors/error-mapper';
import { ToastService } from '@core/services/toast.service';
import { StaffBookingsStore } from '../staff-bookings.store';
import { IssueRentDialog } from './issue-rent-dialog';
import {
  byControl,
  findButtonByText,
  rootText,
  setField,
} from '../../../../../_shared4/ahead45-harness';
import {
  bookingFixture,
  problem403Fixture,
  problem409Fixture,
  rentFixture,
} from '../../../../../_shared4/ahead45-fixtures';

function storeMock() {
  return { issueRent: vi.fn() };
}

// Covers PLAYBOOK §8 M5 IssueRentDialog contract, Module M5. No Router.
describe('IssueRentDialog', () => {
  let fixture: ComponentFixture<IssueRentDialog>;
  let store: ReturnType<typeof storeMock>;
  let issued: ReturnType<typeof vi.fn>;
  let closed: ReturnType<typeof vi.fn>;

  function create(
    booking = bookingFixture({
      spotId: 1,
      clientId: 1,
      inventoryId: 10,
      start: '2026-12-12T10:00:00',
      end: '2026-12-12T14:00:00',
    }),
    userSpotId: number | null = 1,
  ): void {
    store = storeMock();
    TestBed.configureTestingModule({
      imports: [IssueRentDialog],
      providers: [
        provideZonelessChangeDetection(),
        { provide: StaffBookingsStore, useValue: store },
        ErrorMapper,
        { provide: ToastService, useValue: { success: vi.fn(), error: vi.fn(), info: vi.fn(), warn: vi.fn() } },
      ],
    });
    fixture = TestBed.createComponent(IssueRentDialog);
    fixture.componentRef.setInput('booking', booking);
    fixture.componentRef.setInput('userSpotId', userSpotId);
    fixture.detectChanges();
    issued = vi.fn();
    closed = vi.fn();
    fixture.componentInstance.issued.subscribe(issued);
    fixture.componentInstance.closed.subscribe(closed);
  }

  function root(): HTMLElement {
    return (document.body.querySelector<HTMLElement>('.p-dialog') ??
      fixture.nativeElement) as HTMLElement;
  }

  function submit(): void {
    findButtonByText(root(), 'Выдать')?.click();
    fixture.detectChanges();
  }

  it('prefills durationHours from the booking interval and shows readonly summary', () => {
    create();
    const text = (root().textContent ?? '');
    expect(text).toContain('4');
    expect(text).toContain('Иван Клиентов');
    expect(text).toContain('10');
    expect(text).toContain('ул. Горная, 1');
    expect(byControl(root(), 'clientId')).toBeNull();
    expect(byControl(root(), 'inventoryId')).toBeNull();
    expect(byControl(root(), 'spotId')).toBeNull();
  });

  it('prefills 1 for a sub-hour booking', () => {
    create(
      bookingFixture({ spotId: 1, start: '2026-12-12T10:00:00', end: '2026-12-12T10:30:00' }),
    );
    expect((root().textContent ?? '')).toContain('1');
  });

  it('blocks durationHours=0 and does not call the store', () => {
    create();
    setField(root(), 'durationHours', '0');
    submit();

    expect(store.issueRent).not.toHaveBeenCalled();
  });

  it('calls StaffBookingsStore.issueRent and emits issued then closed', async () => {
    create();
    const rent = rentFixture({ id: 51 });
    store.issueRent.mockReturnValue(of(rent));
    setField(root(), 'durationHours', '2');
    submit();

    expect(store.issueRent).toHaveBeenCalledWith(expect.objectContaining({ id: 42 }), 2);
    expect(issued).toHaveBeenCalledWith(rent);
    expect(closed).toHaveBeenCalled();
  });

  it.each([
    ['BOOKING_CONFLICT', problem409Fixture('BOOKING_CONFLICT')],
    ['INVENTORY_NOT_AVAILABLE', problem409Fixture('INVENTORY_NOT_AVAILABLE')],
    ['INVENTORY_NOT_ON_SPOT', problem409Fixture('INVENTORY_NOT_ON_SPOT')],
    ['FORBIDDEN', problem403Fixture()],
  ])('keeps the dialog open on %s', (_label, problem) => {
    create();
    store.issueRent.mockReturnValue(throwError(() => problem));
    submit();

    expect((root().textContent ?? '')).toContain(problem.detail);
    expect(closed).not.toHaveBeenCalled();
    expect(issued).not.toHaveBeenCalled();
  });

  it('does not call the store for an employee foreign spot', () => {
    create(bookingFixture({ spotId: 2 }), 1);
    submit();
    expect(store.issueRent).not.toHaveBeenCalled();
  });
});
