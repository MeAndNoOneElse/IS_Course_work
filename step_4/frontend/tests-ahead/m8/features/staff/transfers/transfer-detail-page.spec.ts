import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';

import { SessionService } from '@core/auth/session.service';
import { TransferDetailPage } from './transfer-detail-page';
import { AHEAD_API, AheadDummyPage, createPage, findButtonByText, rootText } from '../../../../_shared8/ahead89-harness';
import {
  employeeTokenFixture,
  managerTokenFixture,
  problem403Fixture,
  problem404Fixture,
  transferFixture,
} from '../../../../_shared8/ahead89-fixtures';

const routes = [
  { path: 'app/transfers/:id', component: AheadDummyPage },
  { path: 'forbidden', component: AheadDummyPage },
];
const routeStub = {
  snapshot: { paramMap: convertToParamMap({ id: '71' }) },
  paramMap: of(convertToParamMap({ id: '71' })),
};

describe('TransferDetailPage', () => {
  let fixture: ComponentFixture<TransferDetailPage>;
  let http: HttpTestingController;
  let router: Router;
  let navigate: ReturnType<typeof vi.spyOn>;

  function create(manager = false): void {
    fixture = createPage(TransferDetailPage, [
      provideRouter(routes),
      { provide: ActivatedRoute, useValue: routeStub },
    ]);
    TestBed.inject(SessionService).applyTokenResponse(
      manager ? managerTokenFixture() : employeeTokenFixture(),
    );
    fixture.detectChanges();
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
  }

  function load(overrides: Parameters<typeof transferFixture>[0] = {}): void {
    http
      .expectOne(`${AHEAD_API}/transfers/71`)
      .flush(transferFixture({ id: 71, senderSpotId: 1, recipientSpotId: 2, ...overrides }));
  }

  afterEach(() => http.verify());

  it('shows CREATED sender actions and item rows', async () => {
    create(false);
    load({ status: 'CREATED' });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('Создана');
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Добавить предметы')).not.toBeNull();
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Отправить')).not.toBeNull();
  });

  it('shows IN_TRANSIT recipient deliver action', async () => {
    create(false);
    load({ status: 'IN_TRANSIT', senderSpotId: 2, recipientSpotId: 1 });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Принять')).not.toBeNull();
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Отправить')).toBeNull();
  });

  it('shows manager cancel for CREATED', async () => {
    create(true);
    load({ status: 'CREATED' });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Отменить')).not.toBeNull();
  });

  it('is read-only for DELIVERED and does not contain U004 fields', async () => {
    create(true);
    load({ status: 'DELIVERED' });
    await fixture.whenStable();
    fixture.detectChanges();
    const text = rootText(fixture);
    expect(text).toContain('Доставлено');
    expect(text.toLowerCase()).not.toContain('недостача');
    expect(text.toLowerCase()).not.toContain('повреждённые предметы');
  });

  it('shows empty package text', async () => {
    create(false);
    load({ status: 'CREATED', items: [] });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('Посылка пуста');
  });

  it('shows 404/403 pages', async () => {
    create(false);
    http.expectOne(`${AHEAD_API}/transfers/71`).flush(problem404Fixture(), {
      status: 404,
      statusText: 'Not Found',
      headers: { 'Content-Type': 'application/problem+json' },
    });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toMatch(/не найдена/i);

    create(false);
    http.expectOne(`${AHEAD_API}/transfers/71`).flush(problem403Fixture(), {
      status: 403,
      statusText: 'Forbidden',
      headers: { 'Content-Type': 'application/problem+json' },
    });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(JSON.stringify(navigate.mock.calls)).toContain('/forbidden');
  });
});
