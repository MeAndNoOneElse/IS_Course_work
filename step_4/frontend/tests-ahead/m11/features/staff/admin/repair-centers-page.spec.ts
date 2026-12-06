import { TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';

import { SessionService } from '@core/auth/session.service';
import { RepairCentersPage } from './repair-centers-page';
import { AHEAD_API, AheadDummyPage, createPage, rootText } from '../../../../../_shared10/ahead1011-harness';
import { managerTokenFixture, repairCenterFixture } from '../../../../../_shared10/ahead1011-fixtures';

describe('RepairCentersPage', () => {
  it('renders repair centers', async () => {
    const fixture = createPage(RepairCentersPage, [provideRouter([{ path: '**', component: AheadDummyPage }])]);
    TestBed.inject(SessionService).applyTokenResponse(managerTokenFixture());
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.match((req) => req.url === `${AHEAD_API}/repair-centers`).forEach((req) =>
      req.flush([repairCenterFixture()]),
    );
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('Ремонтный двор, 2');
    http.verify();
  });
});
