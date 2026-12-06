import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';

import { SpotDetailPage } from './spot-detail-page';
import {
  AHEAD_API,
  AheadDummyPage,
  choosePrimeOption,
  createPage,
  findButtonByText,
  rootText,
} from '../../../../_shared/ahead-page-harness';
import {
  inventoryTypeFixture,
  problem404Fixture,
  spotFixture,
  stockSummaryFixture,
} from '../../../../_shared/ahead-fixtures';

const routes = [
  { path: 'spots/:id', component: AheadDummyPage },
  { path: 'search', component: AheadDummyPage },
  { path: '**', component: AheadDummyPage },
];

const routeStub = {
  snapshot: { paramMap: convertToParamMap({ id: '1' }) },
  paramMap: of(convertToParamMap({ id: '1' })),
};

// Covers FR-UI-CAT-03/05, FR-UI-SRCH-03, PLAYBOOK §8 M3, Module M3.
describe('SpotDetailPage', () => {
  let fixture: ComponentFixture<SpotDetailPage>;
  let http: HttpTestingController;
  let router: Router;
  let navigate: ReturnType<typeof vi.spyOn>;
  let navigateByUrl: ReturnType<typeof vi.spyOn>;

  function create(): void {
    fixture = createPage(SpotDetailPage, [
      provideRouter(routes),
      { provide: ActivatedRoute, useValue: routeStub },
    ]);
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    navigateByUrl = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
  }

  function flushDetail(): void {
    http
      .match((req) => req.url === `${AHEAD_API}/spots/1`)
      .forEach((req) => req.flush(spotFixture({ id: 1, address: 'ул. Горная, 1' })));
    http.match((req) => req.url === `${AHEAD_API}/stock-summary`).forEach((req) => {
      expect(req.request.params.get('spotId')).toBe('1');
      req.flush([
        stockSummaryFixture({
          spotId: 1,
          typeName: 'Горные лыжи',
          size: 160,
          availableCount: 3,
        }),
      ]);
    });
    http
      .match((req) => req.url === `${AHEAD_API}/inventory-types`)
      .forEach((req) => req.flush([inventoryTypeFixture({ id: 1, name: 'Горные лыжи' })]));
  }

  afterEach(() => {
    http.verify();
  });

  it('renders the spot, stock summary, and the future-booking note', async () => {
    create();
    flushDetail();
    await fixture.whenStable();
    fixture.detectChanges();

    const text = rootText(fixture);
    expect(text).toContain('ул. Горная, 1');
    expect(text).toContain('Горные лыжи');
    expect(text).toContain('160');
    expect(text).toContain('3');
    expect(text).toContain('Доступно сейчас, без учёта броней на будущие даты');
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Найти на этой точке')).not.toBeNull();
  });

  it('CTA "Найти на этой точке" carries spotId into /search', async () => {
    create();
    flushDetail();
    await fixture.whenStable();
    fixture.detectChanges();

    findButtonByText(fixture.nativeElement as HTMLElement, 'Найти на этой точке')?.click();
    fixture.detectChanges();

    expect(
      JSON.stringify([navigate.mock.calls, navigateByUrl.mock.calls]),
    ).toContain('spotId');
  });

  it('loads size hints after selecting a type', async () => {
    create();
    flushDetail();
    await fixture.whenStable();
    fixture.detectChanges();

    choosePrimeOption(fixture, 'typeId', 'Горные лыжи');

    const sizeReqs = http.match((req) => req.url === `${AHEAD_API}/spots/1/sizes`);
    expect(sizeReqs.length).toBeGreaterThan(0);
    expect(sizeReqs[0].request.params.get('typeId')).toBe('1');
    sizeReqs.forEach((req) => req.flush([160, 170]));

    await fixture.whenStable();
    fixture.detectChanges();

    expect(rootText(fixture)).toContain('160');
    expect(rootText(fixture)).toContain('170');
  });

  it('shows "Точка не найдена" and a back link for 404', async () => {
    create();

    http.expectOne(`${AHEAD_API}/spots/1`).flush(problem404Fixture(), {
      status: 404,
      statusText: 'Not Found',
      headers: { 'Content-Type': 'application/problem+json' },
    });
    http.match((req) => req.url === `${AHEAD_API}/stock-summary`).forEach((req) => req.flush([]));
    http
      .match((req) => req.url === `${AHEAD_API}/inventory-types`)
      .forEach((req) => req.flush([]));

    await fixture.whenStable();
    fixture.detectChanges();

    expect(rootText(fixture)).toContain('Точка не найдена');
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'К списку точек')).not.toBeNull();
  });
});
