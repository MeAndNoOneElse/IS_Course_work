import { TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';

import { SessionService } from '@core/auth/session.service';
import { TypesPage } from './types-page';
import { AHEAD_API, AheadDummyPage, createPage, rootText } from '../../../../../_shared10/ahead1011-harness';
import { inventoryTypeFixture, managerTokenFixture } from '../../../../../_shared10/ahead1011-fixtures';

describe('TypesPage', () => {
  it('renders null durabilityDays as "—"', async () => {
    const fixture = createPage(TypesPage, [provideRouter([{ path: '**', component: AheadDummyPage }])]);
    TestBed.inject(SessionService).applyTokenResponse(managerTokenFixture());
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.match((req) => req.url === `${AHEAD_API}/inventory-types`).forEach((req) =>
      req.flush([inventoryTypeFixture({ durabilityDays: null })]),
    );
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('—');
    http.verify();
  });
});
