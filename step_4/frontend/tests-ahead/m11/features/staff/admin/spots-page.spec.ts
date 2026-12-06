import { TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';

import { SessionService } from '@core/auth/session.service';
import { SpotsPage } from './spots-page';
import { AHEAD_API, AheadDummyPage, createPage, rootText } from '../../../../../_shared10/ahead1011-harness';
import { managerTokenFixture, spotFixture } from '../../../../../_shared10/ahead1011-fixtures';

describe('SpotsPage', () => {
  it('renders spots', async () => {
    const fixture = createPage(SpotsPage, [provideRouter([{ path: '**', component: AheadDummyPage }])]);
    TestBed.inject(SessionService).applyTokenResponse(managerTokenFixture());
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.match((req) => req.url === `${AHEAD_API}/spots`).forEach((req) => req.flush([spotFixture()]));
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('ул. Горная, 1');
    http.verify();
  });
});
