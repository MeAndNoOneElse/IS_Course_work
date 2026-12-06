import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';

import { AnalyticsApi } from '@api/analytics.api';
import { AnalyticsStore } from './analytics.store';
import {
  dashboardFixture,
  financialReportFixture,
  inventoryReportFixture,
  problemFixture,
} from '../../../../_shared10/ahead1011-fixtures';

describe('AnalyticsStore', () => {
  let store: AnalyticsStore;
  let api: { dashboard: any; financial: any; inventory: any };

  beforeEach(() => {
    api = { dashboard: vi.fn(), financial: vi.fn(), inventory: vi.fn() };
    TestBed.configureTestingModule({
      providers: [AnalyticsStore, { provide: AnalyticsApi, useValue: api }],
    });
    store = TestBed.inject(AnalyticsStore);
  });

  it('loads dashboard/financial/inventory independently', () => {
    api.dashboard.mockReturnValue(of(dashboardFixture()));
    api.financial.mockReturnValue(of(financialReportFixture()));
    api.inventory.mockReturnValue(of(inventoryReportFixture()));

    store.loadDashboard({ from: '2026-12-01', to: '2026-12-10' });
    store.loadFinancial({ from: '2026-12-01', to: '2026-12-10' });
    store.loadInventory({ from: '2026-12-01', to: '2026-12-10', typeId: 1 });

    expect(store.dashboard()?.profit).toBe(60000);
    expect(store.financial()?.profit).toBe(60000);
    expect(store.inventory()?.rows).toHaveLength(1);
    expect(store.loadingDashboard()).toBe(false);
  });

  it('keeps sections independent on error', () => {
    api.dashboard.mockReturnValue(throwError(() => problemFixture({ status: 500 })));
    api.financial.mockReturnValue(of(financialReportFixture()));

    store.loadDashboard({ from: '2026-12-01', to: '2026-12-10' });
    store.loadFinancial({ from: '2026-12-01', to: '2026-12-10' });

    expect(store.errorDashboard()).not.toBeNull();
    expect(store.financial()).not.toBeNull();
    expect(store.errorFinancial()).toBeNull();
  });

  it('validateRange() rejects from > to', () => {
    expect(store.validateRange('2026-12-10', '2026-12-01')).toBe(false);
    expect(store.validateRange('2026-12-01', '2026-12-10')).toBe(true);
  });

  it('does not send a request for from > to', () => {
    store.loadDashboard({ from: '2026-12-10', to: '2026-12-01' });
    expect(api.dashboard).not.toHaveBeenCalled();
  });

  it('exposes dashboard and financial chart selectors', () => {
    api.dashboard.mockReturnValue(of(dashboardFixture()));
    api.financial.mockReturnValue(of(financialReportFixture()));
    store.loadDashboard({ from: '2026-12-01', to: '2026-12-10' });
    store.loadFinancial({ from: '2026-12-01', to: '2026-12-10' });
    expect(store.dashboardChart().datasets.length).toBeGreaterThan(0);
    expect(store.financialChart().datasets.length).toBeGreaterThan(0);
  });
});
