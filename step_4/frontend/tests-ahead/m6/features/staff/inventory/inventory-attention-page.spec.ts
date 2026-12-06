import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of } from 'rxjs';

import { SessionService } from '@core/auth/session.service';
import { InventoryAttentionPage } from './inventory-attention-page';
import { AHEAD_API, AheadDummyPage, createPage, rootText } from '../../../../_shared6/ahead67-harness';
import {
  attentionFixture,
  managerTokenFixture,
} from '../../../../_shared6/ahead67-fixtures';

const routes = [{ path: 'app/inventory/attention', component: AheadDummyPage }];
const routeStub = {
  snapshot: { queryParamMap: convertToParamMap({ spotId: '1' }) },
  queryParamMap: of(convertToParamMap({ spotId: '1' })),
};

describe('InventoryAttentionPage', () => {
  let fixture: ComponentFixture<InventoryAttentionPage>;
  let http: HttpTestingController;

  function create(): void {
    fixture = createPage(InventoryAttentionPage, [
      provideRouter(routes),
      { provide: ActivatedRoute, useValue: routeStub },
    ]);
    TestBed.inject(SessionService).applyTokenResponse(managerTokenFixture());
    fixture.detectChanges();
    http = TestBed.inject(HttpTestingController);
  }

  afterEach(() => http.verify());

  it('loads attention items with spotId and renders reason', async () => {
    create();
    const req = http.expectOne((request) => request.url === `${AHEAD_API}/inventory/attention`);
    expect(req.request.params.get('spotId')).toBe('1');
    req.flush([attentionFixture({ reason: 'Высокий износ' })]);
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('Высокий износ');
  });

  it('renders the empty attention state', async () => {
    create();
    http
      .expectOne((request) => request.url === `${AHEAD_API}/inventory/attention`)
      .flush([]);
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('Позиций, требующих внимания, нет');
  });
});
