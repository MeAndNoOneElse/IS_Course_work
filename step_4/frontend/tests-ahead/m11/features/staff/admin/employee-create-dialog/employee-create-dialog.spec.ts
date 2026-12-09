import { provideZonelessChangeDetection } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { ErrorMapper } from '@core/errors/error-mapper';
import { ToastService } from '@core/services/toast.service';
import { EmployeesStore } from '../employees.store';
import { EmployeeCreateDialog } from './employee-create-dialog';
import { findButtonByText, setField } from '../../../../../_shared10/ahead1011-harness';
import { employeeFixture, spotFixture } from '../../../../../_shared10/ahead1011-fixtures';

describe('EmployeeCreateDialog', () => {
  let fixture: ComponentFixture<EmployeeCreateDialog>;
  let store: { create: ReturnType<typeof vi.fn> };
  let created: ReturnType<typeof vi.fn>;
  let closed: ReturnType<typeof vi.fn>;

  function create(): void {
    store = { create: vi.fn() };
    TestBed.configureTestingModule({
      imports: [EmployeeCreateDialog],
      providers: [
        provideZonelessChangeDetection(),
        { provide: EmployeesStore, useValue: store },
        ErrorMapper,
        { provide: ToastService, useValue: { success: vi.fn(), error: vi.fn(), info: vi.fn(), warn: vi.fn() } },
      ],
    });
    fixture = TestBed.createComponent(EmployeeCreateDialog);
    fixture.componentRef.setInput('spots', [spotFixture()]);
    fixture.detectChanges();
    created = vi.fn();
    closed = vi.fn();
    fixture.componentInstance.created.subscribe(created);
    fixture.componentInstance.closed.subscribe(closed);
  }

  function root(): HTMLElement {
    return (document.body.querySelector<HTMLElement>('.p-dialog') ?? fixture.nativeElement) as HTMLElement;
  }

  it('requires fields and emits created/closed on success', () => {
    create();
    const employee = employeeFixture();
    store.create.mockReturnValue(of(employee));
    setField(root(), 'name', 'Пётр');
    setField(root(), 'email', 'p@b.ru');
    setField(root(), 'password', 'Password1!');
    (findButtonByText(root(), 'Создать') ?? findButtonByText(root(), 'Сохранить'))?.click();
    fixture.detectChanges();
    expect(store.create).toHaveBeenCalled();
    expect(created).toHaveBeenCalledWith(employee);
    expect(closed).toHaveBeenCalled();
  });

  it('has no invitation action', () => {
    create();
    expect(findButtonByText(root(), 'Пригласить')).toBeNull();
  });
});
