import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';

import { SessionService } from '@core/auth/session.service';
import { MyRentDetailPage } from './my-rent-detail-page';
import {
  AHEAD_API,
  AheadDummyPage,
  createPage,
  findButtonByText,
  rootText,
} from '../../../../_shared4/ahead45-harness';
import {
  clientUserFixture,
  problem403Fixture,
  problem404Fixture,
  rentFixture,
  tokenResponseFixture,
} from '../../../../_shared4/ahead45-fixtures';

const routes = [
  { path: 'my/rents/:id', component: AheadDummyPage },
  { path: 'forbidden', component: AheadDummyPage },
  { path: '**', component: AheadDummyPage },
];

const routeStub = {
  snapshot: { paramMap: convertToParamMap({ id: '51' }) },
  paramMap: of(convertToParamMap({ id: '51' })),
};

// Covers FR-UI-CRNT-02, PLAYBOOK §8 M4, Module M4.
describe('MyRentDetailPage', () => {
  let fixture: ComponentFixture<MyRentDetailPage>;
  let http: HttpTestingController;
  let router: Router;
  let navigate: ReturnType<typeof vi.spyOn>;
  let navigateByUrl: ReturnType<typeof vi.spyOn>;

  function create(): void {
    fixture = createPage(MyRentDetailPage, [
      provideRouter(routes),
      { provide: ActivatedRoute, useValue: routeStub },
    ]);
    TestBed.inject(SessionService).applyTokenResponse(
      tokenResponseFixture({ user: clientUserFixture() }),
    );
    fixture.detectChanges();
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    navigateByUrl = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
  }

  function loadRent(): void {
    http.expectOne(`${AHEAD_API}/rents/51`).flush(
      rentFixture({
        id: 51,
        state: 'ACTIVE',
        employeeName: null,
        typeName: 'Горные лыжи',
        spotAddress: 'ул. Горная, 1',
      }),
    );
  }

  afterEach(() => {
    http.verify();
  });

  it('renders rent fields, dueAt, and "—" for employeeName=null', async () => {
    create();
    loadRent();
    await fixture.whenStable();
    fixture.detectChanges();

    const text = rootText(fixture);
    expect(text).toContain('Горные лыжи');
    expect(text).toContain('ул. Горная, 1');
    expect(text).toContain('10.12.2026');
    expect(text).toContain('—');
    expect(text).toContain('Активна');
  });

  it('has no return/cancel actions for the client', async () => {
    create();
    loadRent();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Вернуть')).toBeNull();
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Принять возврат')).toBeNull();
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Отменить')).toBeNull();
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
