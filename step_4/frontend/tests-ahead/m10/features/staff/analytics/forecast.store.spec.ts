import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { AnalyticsApi } from '@api/analytics.api';
import { ForecastStore } from './forecast.store';
import { forecastItemFixture } from '../../../../_shared10/ahead1011-fixtures';

describe('ForecastStore', () => {
  let store: ForecastStore;
  let api: { forecast: any; refreshForecast: any };

  beforeEach(() => {
    api = { forecast: vi.fn(), refreshForecast: vi.fn() };
    TestBed.configureTestingModule({
      providers: [ForecastStore, { provide: AnalyticsApi, useValue: api }],
    });
    store = TestBed.inject(ForecastStore);
  });

  it('load() stores items/loading/error/query and builds chart', () => {
    api.forecast.mockReturnValue(of([forecastItemFixture()]));
    store.load({ from: '2026-12-10', to: '2026-12-13' });

    expect(store.items()).toHaveLength(1);
    expect(store.query().from).toBe('2026-12-10');
    expect(store.loading()).toBe(false);
    expect(store.chart().datasets.length).toBeGreaterThan(0);
  });

  it('refresh() POSTs and reloads the current query', () => {
    api.forecast.mockReturnValue(of([]));
    api.refreshForecast.mockReturnValue(of(void 0));
    store.load({ from: '2026-12-10', to: '2026-12-13' });

    store.refresh();

    expect(api.refreshForecast).toHaveBeenCalled();
    expect(api.forecast).toHaveBeenCalledTimes(2);
  });
});
