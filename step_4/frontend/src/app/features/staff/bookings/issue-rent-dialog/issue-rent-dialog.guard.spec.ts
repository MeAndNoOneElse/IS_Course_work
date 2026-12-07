import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';

import { IssueRentDialog } from './issue-rent-dialog';
import { findButtonByText, bodyRoot, provideAheadProviders } from '../../../../../testing/ahead-page-harness';
import { bookingFixture } from '../../../../../testing/fixtures';

/** fixes #4: при недоступной выдаче предупреждение показывается ровно один раз. */
describe('IssueRentDialog foreign spot (fixes #4)', () => {
  let fixture: ComponentFixture<IssueRentDialog>;
  let http: HttpTestingController;

  function body(): HTMLElement {
    return document.body;
  }

  async function create(isManager: boolean): Promise<void> {
    TestBed.configureTestingModule({
      imports: [IssueRentDialog],
      providers: provideAheadProviders([]),
    });
    fixture = TestBed.createComponent(IssueRentDialog);
    http = TestBed.inject(HttpTestingController);
    fixture.componentRef.setInput('booking', bookingFixture({ id: 9, spotId: 2 }));
    fixture.componentRef.setInput('userSpotId', 1);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  afterEach(() => {
    try {
      http?.verify();
    } finally {
      TestBed.resetTestingModule();
    }
    fixture?.destroy();
    document.body.innerHTML = '';
  });

  it('shows the foreign-spot warning once after the issue click', async () => {
    await create(false);

    findButtonByText(body(), 'Выдать')?.click();
    fixture.detectChanges();

    const text = body().textContent ?? '';
    const count = text.split('выдача недоступна').length - 1;
    expect(count).toBe(1);
  });
});
