import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';

import { PurchaseDialog } from './purchase-dialog';
import {
  AHEAD_API,
  findButtonByText,
  provideAheadProviders,
} from '../../../../../testing/ahead-page-harness';
import { inventoryTypeFixture, spotFixture } from '../../../../../testing/fixtures';
import type { InventoryType, Spot } from '@models/catalog.model';

// Guard: закупка инвентаря — Module M7, fixes #2.
// Контент p-dialog телепортируется в document.body — ищем там.
describe('PurchaseDialog (guard)', () => {
  let fixture: ComponentFixture<PurchaseDialog>;
  let http: HttpTestingController;

  const types: InventoryType[] = [
    inventoryTypeFixture({ id: 1, name: 'Горные лыжи' }),
    inventoryTypeFixture({ id: 2, name: 'Сноуборд' }),
  ];
  const spots: Spot[] = [spotFixture({ id: 1 }), spotFixture({ id: 2, address: 'ул. Снежная, 2' })];

  const ID_BY_FIELD: Record<string, string> = {
    size: 'size',
    bookingPercent: 'wear',
    purchasePrice: 'cost',
    source: 'source',
    rentalPrice: 'rental',
  };

  function bodyRoot(): HTMLElement {
    return document.body;
  }

  async function create(): Promise<void> {
    TestBed.configureTestingModule({
      imports: [PurchaseDialog],
      providers: provideAheadProviders([]),
    });
    fixture = TestBed.createComponent(PurchaseDialog);
    fixture.componentRef.setInput('types', types);
    fixture.componentRef.setInput('spots', spots);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    http = TestBed.inject(HttpTestingController);
  }

  function fillRow(index: number, patch: Record<string, string>): void {
    const row = bodyRoot().querySelectorAll<HTMLElement>('.gp-purchase__row')[index]!;
    for (const [field, value] of Object.entries(patch)) {
      const control = row.querySelector<HTMLInputElement>(
        `#purchase-${ID_BY_FIELD[field]}-${index}`,
      )!;
      control.value = value;
      control.dispatchEvent(new Event('input', { bubbles: true }));
      control.dispatchEvent(new Event('change', { bubbles: true }));
    }
    fixture.detectChanges();
  }

  afterEach(() => {
    http.verify();
    fixture?.destroy();
    document.body.innerHTML = '';
  });

  it('renders one row per form row and supports adding a second row', async () => {
    await create();
    expect(bodyRoot().querySelectorAll('.gp-purchase__row').length).toBe(1);
    // fixes #5: кнопка удаления строки видна только когда строк больше одной.
    expect(findButtonByText(bodyRoot(), 'Удалить строку')).toBeNull();

    findButtonByText(bodyRoot(), 'Добавить строку')?.click();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(bodyRoot().querySelectorAll('.gp-purchase__row').length).toBe(2);
    expect(findButtonByText(bodyRoot(), 'Удалить строку')).not.toBeNull();

    findButtonByText(bodyRoot(), 'Удалить строку')?.click();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(bodyRoot().querySelectorAll('.gp-purchase__row').length).toBe(1);
    expect(findButtonByText(bodyRoot(), 'Удалить строку')).toBeNull();
  });

  it('submits two items to POST /inventory/purchases and closes', async () => {
    await create();

    findButtonByText(bodyRoot(), 'Добавить строку')?.click();
    await fixture.whenStable();
    fixture.detectChanges();

    fillRow(0, {
      size: '155',
      bookingPercent: '10',
      purchasePrice: '25000',
      source: 'SportShop',
    });
    fillRow(1, {
      size: '160',
      bookingPercent: '5',
      purchasePrice: '30000',
      source: 'SportShop',
    });

    const purchased = vi.fn();
    const closed = vi.fn();
    fixture.componentInstance.purchased.subscribe(purchased);
    fixture.componentInstance.closed.subscribe(closed);

    findButtonByText(bodyRoot(), 'Закупить')?.click();
    await fixture.whenStable();
    fixture.detectChanges();

    const request = http.expectOne(
      (request) => request.method === 'POST' && request.url === `${AHEAD_API}/inventory/purchases`,
    );
    const body = request.request.body as { items: Array<Record<string, unknown>> };
    expect(body.items).toHaveLength(2);
    expect(body.items[0]).toMatchObject({ typeId: 1, size: 155, purchasePrice: 25000, source: 'SportShop' });
    expect(body.items[1]).toMatchObject({ size: 160, purchasePrice: 30000, source: 'SportShop' });

    request.flush({
      items: [
        { inventoryId: 21, purchaseId: 7 },
        { inventoryId: 22, purchaseId: 7 },
      ],
    });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(purchased).toHaveBeenCalled();
    expect(closed).toHaveBeenCalled();
  });

  it('blocks rentalPrice without a spot client-side', async () => {
    await create();

    fillRow(0, {
      size: '155',
      bookingPercent: '10',
      purchasePrice: '25000',
      source: 'SportShop',
      rentalPrice: '1500',
    });

    findButtonByText(bodyRoot(), 'Закупить')?.click();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(http.match((request) => request.method === 'POST')).toHaveLength(0);
    expect(bodyRoot().textContent).toContain('Укажите точку для тарифа');
  });

  it('surfaces 400 row errors next to the failed row without closing', async () => {
    await create();

    fillRow(0, {
      size: '155',
      bookingPercent: '10',
      purchasePrice: '25000',
      source: 'SportShop',
    });

    findButtonByText(bodyRoot(), 'Закупить')?.click();
    await fixture.whenStable();
    fixture.detectChanges();

    const request = http.expectOne(
      (request) => request.method === 'POST' && request.url === `${AHEAD_API}/inventory/purchases`,
    );
    request.flush(
      {
        title: 'Bad Request',
        status: 400,
        detail: 'Тело запроса невалидно',
        instance: '/api/inventory/purchases',
        code: 'VALIDATION_ERROR',
        errors: [{ field: 'items[0].size', message: 'Размер должен быть больше 0' }],
      },
      { status: 400, statusText: 'Bad Request', headers: { 'Content-Type': 'application/problem+json' } },
    );
    await fixture.whenStable();
    fixture.detectChanges();

    const rowError = bodyRoot().querySelector('.gp-purchase__row-error');
    expect(rowError?.textContent).toContain('Размер должен быть больше 0');
  });
});
