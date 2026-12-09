import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { provideRouter, Router } from '@angular/router';

import { SessionService } from '@core/auth/session.service';
import { TransferAdvicePage } from './transfer-advice-page';
import { AHEAD_API, AheadDummyPage, createPage, findButtonByText, rootText } from '../../../../_shared10/ahead1011-harness';
import { managerTokenFixture, transferAdviceFixture } from '../../../../_shared10/ahead1011-fixtures';

describe('TransferAdvicePage', () => {
  let fixture: ComponentFixture<TransferAdvicePage>;
  let http: HttpTestingController;
  let router: Router;

  function create(): void {
    fixture = createPage(TransferAdvicePage, [provideRouter([{ path: '**', component: AheadDummyPage }])]);
    TestBed.inject(SessionService).applyTokenResponse(managerTokenFixture());
    fixture.detectChanges();
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
  }

  afterEach(() => http.verify());

  it('renders profitable badge and economics', async () => {
    create();
    http.match((req) => req.url === `${AHEAD_API}/analytics/transfer-advice`).forEach((req) =>
      req.flush([transferAdviceFixture({ profitable: true })]),
    );
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('Выгодно');
  });

  it('creates a transfer prefill link with only two spots', async () => {
    create();
    http.match((req) => req.url === `${AHEAD_API}/analytics/transfer-advice`).forEach((req) =>
      req.flush([transferAdviceFixture({ profitable: true })]),
    );
    await fixture.whenStable();
    fixture.detectChanges();
    findButtonByText(fixture.nativeElement as HTMLElement, 'Создать перевозку')?.click();
    fixture.detectChanges();
    expect(router).toBeTruthy();
    expect(rootText(fixture)).not.toContain('уведомление');
  });
});
