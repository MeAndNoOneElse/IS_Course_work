import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { AnalyticsApi } from '@api/analytics.api';
import { TransferAdviceStore } from './transfer-advice.store';
import { transferAdviceFixture } from '../../../../_shared10/ahead1011-fixtures';

describe('TransferAdviceStore', () => {
  let store: TransferAdviceStore;
  let api: { transferAdvice: any };

  beforeEach(() => {
    api = { transferAdvice: vi.fn() };
    TestBed.configureTestingModule({
      providers: [TransferAdviceStore, { provide: AnalyticsApi, useValue: api }],
    });
    store = TestBed.inject(TransferAdviceStore);
  });

  it('load(horizon) stores items and horizon', () => {
    api.transferAdvice.mockReturnValue(of([transferAdviceFixture()]));
    store.load(7);
    expect(api.transferAdvice).toHaveBeenCalledWith(7);
    expect(store.items()).toHaveLength(1);
    expect(store.horizonDays()).toBe(7);
  });

  it('blocks horizonDays outside 1..30', () => {
    store.load(0);
    store.load(31);
    expect(api.transferAdvice).not.toHaveBeenCalled();
  });

  it('createTransferPrefill() contains only the two spots', () => {
    const prefill = store.createTransferPrefill(transferAdviceFixture());
    expect(prefill).toEqual({ senderSpotId: 2, recipientSpotId: 1 });
  });
});
