import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';

import { CompleteRepairDialog } from './complete-repair-dialog';
import {
  AHEAD_API,
  findButtonByText,
  provideAheadProviders,
} from '../../../../../testing/ahead-page-harness';
import { repairFixture } from '../../../../../testing/fixtures';

/** fixes #1: стоимость ремонта задается перед завершением (PATCH цены + POST complete). */
describe('CompleteRepairDialog (fixes #1)', () => {
  let fixture: ComponentFixture<CompleteRepairDialog>;
  let http: HttpTestingController;

  function bodyRoot(): HTMLElement {
    return document.body;
  }

  async function create(price: number): Promise<void> {
    TestBed.configureTestingModule({
      imports: [CompleteRepairDialog],
      providers: provideAheadProviders([]),
    });
    fixture = TestBed.createComponent(CompleteRepairDialog);
    http = TestBed.inject(HttpTestingController);
    fixture.componentRef.setInput('repair', repairFixture({ id: 7, price }));
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  function setPrice(value: string): void {
    const input = bodyRoot().querySelector<HTMLInputElement>('#complete-repair-price')!;
    input.value = value;
    input.dispatchEvent(new Event('input', { bubbles: true }));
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

  it('prefills the price field with the current repair price', async () => {
    await create(500);

    expect((bodyRoot().querySelector<HTMLInputElement>('#complete-repair-price')!).value)
      .toBe('500');
  });

  it('PATCHes the price before completing when the price changed', async () => {
    await create(0);
    setPrice('1000');

    const completed: unknown[] = [];
    fixture.componentInstance.completed.subscribe((value) => completed.push(value));

    findButtonByText(bodyRoot(), 'Завершить')?.click();
    fixture.detectChanges();

    const patch = http.expectOne(
      (request) => request.method === 'PATCH' && request.url === `${AHEAD_API}/repair-requests/7`,
    );
    expect(patch.request.body).toMatchObject({ price: 1000 });
    patch.flush(repairFixture({ id: 7, price: 1000 }));

    const complete = http.expectOne(
      (request) =>
        request.method === 'POST' && request.url === `${AHEAD_API}/repair-requests/7/complete`,
    );
    complete.flush(repairFixture({ id: 7, price: 1000, status: 'COMPLETED' }));
    await fixture.whenStable();
    fixture.detectChanges();

    expect(completed).toHaveLength(1);
  });

  it('completes without PATCH when the price is unchanged', async () => {
    await create(500);

    const completed: unknown[] = [];
    fixture.componentInstance.completed.subscribe((value) => completed.push(value));

    findButtonByText(bodyRoot(), 'Завершить')?.click();
    fixture.detectChanges();

    const complete = http.expectOne(
      (request) =>
        request.method === 'POST' && request.url === `${AHEAD_API}/repair-requests/7/complete`,
    );
    expect(
      http.match(
        (request) => request.method === 'PATCH' && request.url === `${AHEAD_API}/repair-requests/7`,
      ),
    ).toHaveLength(0);
    complete.flush(repairFixture({ id: 7, price: 500, status: 'COMPLETED' }));
    await fixture.whenStable();
    fixture.detectChanges();

    expect(completed).toHaveLength(1);
  });

  it('keeps the dialog open and shows the server detail on 400', async () => {
    await create(0);
    setPrice('1000');

    findButtonByText(bodyRoot(), 'Завершить')?.click();
    fixture.detectChanges();

    const patch = http.expectOne(
      (request) => request.method === 'PATCH' && request.url === `${AHEAD_API}/repair-requests/7`,
    );
    patch.flush(
      { detail: 'Заявка не найдена' },
      { status: 400, statusText: 'Bad Request', headers: { 'Content-Type': 'application/problem+json' } },
    );
    await fixture.whenStable();
    fixture.detectChanges();

    expect(bodyRoot().textContent).toContain('Заявка не найдена');
    expect(findButtonByText(bodyRoot(), 'Завершить')).not.toBeNull();
  });
});
