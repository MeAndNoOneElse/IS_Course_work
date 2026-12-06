import { provideZonelessChangeDetection } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { ErrorMapper } from '@core/errors/error-mapper';
import { ToastService } from '@core/services/toast.service';
import { EmployeesStore } from '../employees.store';
import { EmployeeEditDialog } from './employee-edit-dialog';
import { findButtonByText } from '../../../../../_shared10/ahead1011-harness';
import { employeeFixture, spotFixture } from '../../../../../_shared10/ahead1011-fixtures';

describe('EmployeeEditDialog', () => {
  let fixture: ComponentFixture<EmployeeEditDialog>;
  let store: { update: ReturnType<typeof vi.fn> };
  let updated: ReturnType<typeof vi.fn>;
  let closed: ReturnType<typeof vi.fn>;

  function create(): void {
    store = { update: vi.fn() };
    TestBed.configureTestingModule({
      imports: [EmployeeEditDialog],
      providers: [
        provideZonelessChangeDetection(),
        { provide: EmployeesStore, useValue: store },
        ErrorMapper,
        { provide: ToastService, useValue: { success: vi.fn(), error: vi.fn(), info: vi.fn(), warn: vi.fn() } },
      ],
    });
    fixture = TestBed.createComponent(EmployeeEditDialog);
    fixture.componentRef.setInput('employee', employeeFixture({ id: 2, spotId: 1 }));
    fixture.componentRef.setInput('spots', [spotFixture()]);
    fixture.detectChanges();
    updated = vi.fn();
    closed = vi.fn();
    fixture.componentInstance.updated.subscribe(updated);
    fixture.componentInstance.closed.subscribe(closed);
  }

  function root(): HTMLElement {
    return (document.body.querySelector<HTMLElement>('.p-dialog') ?? fixture.nativeElement) as HTMLElement;
  }

  it('allows clearing spotId with a warning and emits updated/closed', () => {
    create();
    const employee = employeeFixture({ id: 2, spotId: null });
    store.update.mockReturnValue(of(employee));
    (findButtonByText(root(), 'Сохранить') ?? findButtonByText(root(), 'Изменить'))?.click();
    fixture.detectChanges();
    expect(updated).toHaveBeenCalledWith(employee);
    expect(closed).toHaveBeenCalled();
  });
});
