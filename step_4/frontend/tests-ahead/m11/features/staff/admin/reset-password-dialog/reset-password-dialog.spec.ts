import { provideZonelessChangeDetection } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { ErrorMapper } from '@core/errors/error-mapper';
import { ToastService } from '@core/services/toast.service';
import { EmployeesStore } from '../employees.store';
import { ResetPasswordDialog } from './reset-password-dialog';
import { findButtonByText, setField } from '../../../../../_shared10/ahead1011-harness';
import { employeeFixture } from '../../../../../_shared10/ahead1011-fixtures';

describe('ResetPasswordDialog', () => {
  let fixture: ComponentFixture<ResetPasswordDialog>;
  let store: { resetPassword: ReturnType<typeof vi.fn> };
  let saved: ReturnType<typeof vi.fn>;
  let closed: ReturnType<typeof vi.fn>;

  function create(): void {
    store = { resetPassword: vi.fn() };
    TestBed.configureTestingModule({
      imports: [ResetPasswordDialog],
      providers: [
        provideZonelessChangeDetection(),
        { provide: EmployeesStore, useValue: store },
        ErrorMapper,
        { provide: ToastService, useValue: { success: vi.fn(), error: vi.fn(), info: vi.fn(), warn: vi.fn() } },
      ],
    });
    fixture = TestBed.createComponent(ResetPasswordDialog);
    fixture.componentRef.setInput('employee', employeeFixture({ id: 2 }));
    fixture.detectChanges();
    saved = vi.fn();
    closed = vi.fn();
    fixture.componentInstance.saved.subscribe(saved);
    fixture.componentInstance.closed.subscribe(closed);
  }

  function root(): HTMLElement {
    return (document.body.querySelector<HTMLElement>('.p-dialog') ?? fixture.nativeElement) as HTMLElement;
  }

  it('rejects a short password', () => {
    create();
    setField(root(), 'newPassword', 'short');
    setField(root(), 'confirm', 'short');
    (findButtonByText(root(), 'Сохранить') ?? findButtonByText(root(), 'Сбросить'))?.click();
    fixture.detectChanges();
    expect(store.resetPassword).not.toHaveBeenCalled();
  });

  it('saves a valid password', () => {
    create();
    store.resetPassword.mockReturnValue(of(void 0));
    setField(root(), 'newPassword', 'NewPassword1!');
    setField(root(), 'confirm', 'NewPassword1!');
    (findButtonByText(root(), 'Сохранить') ?? findButtonByText(root(), 'Сбросить'))?.click();
    fixture.detectChanges();
    expect(saved).toHaveBeenCalled();
    expect(closed).toHaveBeenCalled();
  });
});
