import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';

import { SessionService } from '@core/auth/session.service';
import { StaffRentDetailPage } from './staff-rent-detail-page';
import { StaffRentsStore } from './staff-rents.store';
import {
  AHEAD_API,
  AheadDummyPage,
  createPage,
  findButtonByText,
  rootText,
} from '../../../../_shared4/ahead45-harness';
import {
  employeeTokenFixture,
  problem403Fixture,
  problem404Fixture,
  rentFixture,
  returnResponseFixture,
} from '../../../../_shared4/ahead45-fixtures';

const routes = [
  { path: 'app/rents/:id', component: AheadDummyPage },
  { path: 'app/rents', component: AheadDummyPage },
  { path: 'app/repairs/:id', component: AheadDummyPage },
  { path: 'forbidden', component: AheadDummyPage },
  { path: '**', component: AheadDummyPage },
];

const routeStub = {
  snapshot: { paramMap: convertToParamMap({ id: '51' }) },
  paramMap: of(convertToParamMap({ id: '51' })),
};

// Covers FR-UI-ERNT-02/03/04, PLAYBOOK §8 M5, Module M5.
describe('StaffRentDetailPage', () => {
  let fixture: ComponentFixture<StaffRentDetailPage>;
  let http: HttpTestingController;
  let router: Router;
  let navigate: ReturnType<typeof vi.spyOn>;
  let navigateByUrl: ReturnType<typeof vi.spyOn>;

  function create(): void {
    fixture = createPage(StaffRentDetailPage, [
      provideRouter(routes),
      { provide: ActivatedRoute, useValue: routeStub },
    ]);
    TestBed.inject(SessionService).applyTokenResponse(employeeTokenFixture());
    fixture.detectChanges();
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    navigateByUrl = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
  }

  function createWithReturn(response: ReturnType<typeof returnResponseFixture>): {
    store: { returnRent: ReturnType<typeof vi.fn> };
  } {
    const store = { returnRent: vi.fn().mockReturnValue(of(response)) };
    fixture = createPage(StaffRentDetailPage, [
      provideRouter(routes),
      { provide: ActivatedRoute, useValue: routeStub },
      { provide: StaffRentsStore, useValue: store },
    ]);
    TestBed.inject(SessionService).applyTokenResponse(employeeTokenFixture());
    fixture.detectChanges();
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    navigateByUrl = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    return { store };
  }

  function load(state: 'ACTIVE' | 'COMPLETED' | 'OVERDUE' = 'ACTIVE'): void {
    http.expectOne(`${AHEAD_API}/rents/51`).flush(
      rentFixture({
        id: 51,
        state,
        dueAt: '2026-12-10T14:00:00',
        employeeName: 'Пётр Кассиров',
      }),
    );
  }

  function openReturnDialog(): HTMLElement {
    findButtonByText(fixture.nativeElement as HTMLElement, 'Принять возврат')?.click();
    fixture.detectChanges();
    const dialog = document.body.querySelector<HTMLElement>('.p-dialog');
    expect(dialog).not.toBeNull();
    return dialog as HTMLElement;
  }

  function submitReturn(dialog: HTMLElement): void {
    const button =
      findButtonByText(dialog, 'Принять возврат') ??
      findButtonByText(dialog, 'Подтвердить');
    button?.click();
    fixture.detectChanges();
  }

  function flushRefetch(): void {
    http
      .match((request) => request.url === `${AHEAD_API}/rents/51`)
      .forEach((request) => request.flush(rentFixture({ id: 51, state: 'COMPLETED' })));
  }

  afterEach(() => {
    http.verify();
  });

  it('renders fields, dueAt, employeeName, and the return action for ACTIVE', async () => {
    create();
    load('ACTIVE');
    await fixture.whenStable();
    fixture.detectChanges();

    const text = rootText(fixture);
    expect(text).toContain('Горные лыжи');
    expect(text).toContain('10.12.2026');
    expect(text).toContain('Пётр Кассиров');
    expect(text).toContain('Активна');
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Принять возврат')).not.toBeNull();
  });

  it('offers return for OVERDUE', async () => {
    create();
    load('OVERDUE');
    await fixture.whenStable();
    fixture.detectChanges();

    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Принять возврат')).not.toBeNull();
  });

  it('is read-only for COMPLETED', async () => {
    create();
    load('COMPLETED');
    await fixture.whenStable();
    fixture.detectChanges();

    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Принять возврат')).toBeNull();
  });

  it('shows the BOOKED warning after return', async () => {
    createWithReturn(returnResponseFixture({ inventoryState: 'BOOKED' }));
    load('ACTIVE');
    await fixture.whenStable();
    fixture.detectChanges();

    const dialog = openReturnDialog();
    submitReturn(dialog);
    flushRefetch();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(document.body.textContent).toContain(
      'На предмет есть будущая бронь — он остаётся забронированным',
    );
  });

  it('shows the NEEDS_REPAIR hint and repair link after return', async () => {
    createWithReturn(
      returnResponseFixture({
        inventoryState: 'NEEDS_REPAIR',
        repairRequestId: 61,
      }),
    );
    load('ACTIVE');
    await fixture.whenStable();
    fixture.detectChanges();

    const dialog = openReturnDialog();
    submitReturn(dialog);
    flushRefetch();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(document.body.textContent).toContain('Предмет передан в ремонт');
    expect(document.body.querySelector('a[href="/app/repairs/61"]')).not.toBeNull();
  });

  it('does not render U019 actions after a return', async () => {
    createWithReturn(returnResponseFixture({ inventoryState: 'AVAILABLE' }));
    load('ACTIVE');
    await fixture.whenStable();
    fixture.detectChanges();

    const dialog = openReturnDialog();
    submitReturn(dialog);
    flushRefetch();
    await fixture.whenStable();
    fixture.detectChanges();

    for (const label of [
      'Уведомить клиента',
      'Отменить бронь из-за поломки',
      'Показать брони предмета',
    ]) {
      expect(findButtonByText(document.body as unknown as ParentNode, label)).toBeNull();
    }
  });

  it('shows "Аренда не найдена" on 404', async () => {
    create();
    http.expectOne(`${AHEAD_API}/rents/51`).flush(problem404Fixture(), {
      status: 404,
      statusText: 'Not Found',
      headers: { 'Content-Type': 'application/problem+json' },
    });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(rootText(fixture)).toMatch(/аренда не найдена/i);
  });

  it('redirects to /forbidden on 403', async () => {
    create();
    http.expectOne(`${AHEAD_API}/rents/51`).flush(problem403Fixture(), {
      status: 403,
      statusText: 'Forbidden',
      headers: { 'Content-Type': 'application/problem+json' },
    });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(
      JSON.stringify([navigate.mock.calls, navigateByUrl.mock.calls]),
    ).toContain('/forbidden');
  });
});
