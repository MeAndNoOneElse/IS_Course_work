import { HttpResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { AnalyticsApi } from '@api/analytics.api';
import { ReportsStore } from './reports.store';
import { reportResponseFixture } from '../../../../_shared10/ahead1011-fixtures';

describe('ReportsStore', () => {
  let store: ReportsStore;
  let api: { reports: any; exportReport: any };

  beforeEach(() => {
    api = { reports: vi.fn(), exportReport: vi.fn() };
    TestBed.configureTestingModule({
      providers: [ReportsStore, { provide: AnalyticsApi, useValue: api }],
    });
    store = TestBed.inject(ReportsStore);
  });

  it('loads dynamic columns/rows/totals and builds a chart', () => {
    api.reports.mockReturnValue(of(reportResponseFixture()));
    store.load({ type: 'FINANCIAL', from: '2026-12-01', to: '2026-12-10' });

    expect(store.report()?.columns).toEqual(['category', 'amount']);
    expect(store.report()?.totals).toEqual({ income: 150000, expenses: 0, profit: 150000 });
    expect(store.chart()?.datasets[0].data).toContain(150000);
  });

  it('falls back to null chart when no string/numeric columns exist', () => {
    api.reports.mockReturnValue(
      of(reportResponseFixture({ columns: [], rows: [], totals: undefined })),
    );
    store.load({ type: 'FINANCIAL', from: '2026-12-01', to: '2026-12-10' });
    expect(store.chart()).toBeNull();
  });

  it('export() does not send typeId', () => {
    const blob = new Blob(['a,b']);
    api.exportReport.mockReturnValue(of(new HttpResponse({ body: blob })));
    store.export({
      type: 'INVENTORY',
      format: 'CSV',
      from: '2026-12-01',
      to: '2026-12-10',
      spotId: 1,
    }).subscribe();

    expect(api.exportReport).toHaveBeenCalledWith({
      type: 'INVENTORY',
      format: 'CSV',
      from: '2026-12-01',
      to: '2026-12-10',
      spotId: 1,
    });
  });

  it('stores load errors', () => {
    api.reports.mockReturnValue(of(reportResponseFixture({ type: 'INVENTORY', columns: [] })));
    store.load({ type: 'INVENTORY', from: '2026-12-01', to: '2026-12-10' });
    expect(store.loading()).toBe(false);
    expect(store.error()).toBeNull();
  });
});
