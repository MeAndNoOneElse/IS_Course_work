import { provideZonelessChangeDetection } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';

import { NotificationApi } from '@api/notification.api';
import { ErrorMapper } from '@core/errors/error-mapper';
import { ToastService } from '@core/services/toast.service';
import { CreateNotificationDialog } from './notification-create-dialog';
import { findButtonByText, rootText, setField } from '../../../../../_shared8/ahead89-harness';
import {
  employeeFixture,
  notificationFixture,
  problem400Fixture,
  problem404Fixture,
} from '../../../../../_shared8/ahead89-fixtures';

describe('CreateNotificationDialog', () => {
  let fixture: ComponentFixture<CreateNotificationDialog>;
  let api: { create: ReturnType<typeof vi.fn> };
  let created: ReturnType<typeof vi.fn>;
  let closed: ReturnType<typeof vi.fn>;

  function create(): void {
    api = { create: vi.fn() };
    TestBed.configureTestingModule({
      imports: [CreateNotificationDialog],
      providers: [
        provideZonelessChangeDetection(),
        { provide: NotificationApi, useValue: api },
        ErrorMapper,
        { provide: ToastService, useValue: { success: vi.fn(), error: vi.fn(), info: vi.fn(), warn: vi.fn() } },
      ],
    });
    fixture = TestBed.createComponent(CreateNotificationDialog);
    fixture.componentRef.setInput('employees', [employeeFixture()]);
    fixture.detectChanges();
    created = vi.fn();
    closed = vi.fn();
    fixture.componentInstance.created.subscribe(created);
    fixture.componentInstance.closed.subscribe(closed);
  }

  function root(): HTMLElement {
    return (document.body.querySelector<HTMLElement>('.p-dialog') ?? fixture.nativeElement) as HTMLElement;
  }

  function submit(): void {
    (findButtonByText(root(), 'Отправить') ?? findButtonByText(root(), 'Создать'))?.click();
    fixture.detectChanges();
  }

  it('requires at least one recipient and a message', () => {
    create();
    submit();
    expect(api.create).not.toHaveBeenCalled();
  });

  it('creates a notification and emits created then closed', () => {
    create();
    const notification = notificationFixture();
    api.create.mockReturnValue(of(notification));
    setField(root(), 'employeeIds', '1');
    setField(root(), 'message', 'Новое уведомление');
    submit();
    expect(api.create).toHaveBeenCalledWith(
      expect.objectContaining({ message: 'Новое уведомление' }),
    );
    expect(created).toHaveBeenCalledWith(notification);
    expect(closed).toHaveBeenCalled();
  });

  it.each([
    ['400', problem400Fixture([{ field: 'message', message: 'Слишком длинное' }])],
    ['404', problem404Fixture()],
  ])('keeps the dialog open on %s', (_label, problem) => {
    create();
    api.create.mockReturnValue(throwError(() => problem));
    setField(root(), 'employeeIds', '1');
    setField(root(), 'message', 'Hi');
    submit();
    expect(closed).not.toHaveBeenCalled();
  });
});
