import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';

import { CreateNotificationDialog } from './notification-create-dialog';
import {
  AHEAD_API,
  findButtonByText,
  provideAheadProviders,
} from '../../../../../testing/ahead-page-harness';
import { employeeFixture } from '../../../../../testing/fixtures';
import type { Employee } from '@models/employee.model';

/** fixes #15: рассылка уведомлений «всем» и «по точке», а не только по сотрудникам. */
describe('CreateNotificationDialog (fixes #15)', () => {
  let fixture: ComponentFixture<CreateNotificationDialog>;
  let http: HttpTestingController;

  const employees: Employee[] = [
    employeeFixture({ id: 2, spotId: 1, spotAddress: 'ул. Горная, 1' }),
    employeeFixture({ id: 3, name: 'Анна Техник', email: 'tech@demo.ru', spotId: 2, spotAddress: 'ул. Снежная, 2' }),
    employeeFixture({ id: 4, name: 'Маша Менеджер', email: 'manager@demo.ru', spotId: 1 }),
  ];

  function bodyRoot(): HTMLElement {
    return document.body;
  }

  async function create(): Promise<void> {
    TestBed.configureTestingModule({
      imports: [CreateNotificationDialog],
      providers: provideAheadProviders([]),
    });
    fixture = TestBed.createComponent(CreateNotificationDialog);
    http = TestBed.inject(HttpTestingController);
    fixture.componentRef.setInput('employees', employees);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  afterEach(() => {
    try {
      http?.verify();
    } finally {
      TestBed.resetTestingModule();
    }
    fixture?.destroy();
    document.body.innerHTML = '';
  });

  function fillMessage(): void {
    const message = bodyRoot().querySelector<HTMLTextAreaElement>('#notification-message')!;
    message.value = 'Подготовьте инвентарь к перевозке';
    message.dispatchEvent(new Event('input', { bubbles: true }));
    fixture.detectChanges();
  }

  function chooseMode(value: 'MANUAL' | 'ALL' | 'SPOT'): void {
    const radio = bodyRoot().querySelector<HTMLInputElement>(
      `input[name="recipient-mode"][value="${value}"]`,
    )!;
    radio.checked = true;
    radio.dispatchEvent(new Event('change', { bubbles: true }));
    fixture.detectChanges();
  }

  it('sends to ALL employees in the «всем» mode', async () => {
    await create();
    chooseMode('ALL');
    fillMessage();

    findButtonByText(bodyRoot(), 'Отправить')?.click();
    fixture.detectChanges();

    const request = http.expectOne(
      (req) => req.method === 'POST' && req.url === `${AHEAD_API}/notifications`,
    );
    expect(request.request.body).toEqual({
      employeeIds: [2, 3, 4],
      message: 'Подготовьте инвентарь к перевозке',
    });
    request.flush({ id: 90, message: 'Подготовьте инвентарь к перевозке' });
    await fixture.whenStable();
    fixture.detectChanges();
  });

  it('sends to employees of the chosen spot in the «по точке» mode', async () => {
    await create();
    chooseMode('SPOT');
    fillMessage();

    const spot = bodyRoot().querySelector<HTMLSelectElement>('#notification-spot')!;
    spot.selectedIndex = 1; // первая точка из списка
    spot.dispatchEvent(new Event('change', { bubbles: true }));
    fixture.detectChanges();

    findButtonByText(bodyRoot(), 'Отправить')?.click();
    fixture.detectChanges();

    const request = http.expectOne(
      (req) => req.method === 'POST' && req.url === `${AHEAD_API}/notifications`,
    );
    expect(request.request.body).toEqual({
      employeeIds: [2, 4],
      message: 'Подготовьте инвентарь к перевозке',
    });
    request.flush({ id: 91, message: 'Подготовьте инвентарь к перевозке' });
    await fixture.whenStable();
    fixture.detectChanges();
  });

  it('manual mode still requires at least one employee', async () => {
    await create();
    chooseMode('MANUAL');
    fillMessage();

    findButtonByText(bodyRoot(), 'Отправить')?.click();
    fixture.detectChanges();

    expect(bodyRoot().textContent).toContain('Выберите хотя бы одного получателя');
    http.expectNone(() => true);
  });
});
