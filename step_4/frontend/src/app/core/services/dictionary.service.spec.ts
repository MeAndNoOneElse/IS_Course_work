import { TestBed } from '@angular/core/testing';
import { firstValueFrom, of, Subject, throwError } from 'rxjs';

import { CatalogApi } from '@api/catalog.api';
import { DictionaryService } from './dictionary.service';
import { inventoryTypeFixture, problemFixture, spotFixture } from '../../../testing/fixtures';

function catalogApiMock() {
  return {
    listSpots: vi.fn(),
    listInventoryTypes: vi.fn(),
    listRepairCenters: vi.fn(),
    getSpot: vi.fn(),
    createSpot: vi.fn(),
    updateSpot: vi.fn(),
    deleteSpot: vi.fn(),
    createInventoryType: vi.fn(),
    updateInventoryType: vi.fn(),
    deleteInventoryType: vi.fn(),
    createRepairCenter: vi.fn(),
    updateRepairCenter: vi.fn(),
    deleteRepairCenter: vi.fn(),
    getStockSummary: vi.fn(),
    getAvailability: vi.fn(),
    getSizes: vi.fn(),
  };
}

// Covers PLAYBOOK §4.8 (DictionaryService TTL/cache), Module M1.
describe('DictionaryService', () => {
  let service: DictionaryService;
  let api: ReturnType<typeof catalogApiMock>;

  beforeEach(() => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date('2026-12-10T10:00:00'));
    api = catalogApiMock();
    TestBed.configureTestingModule({
      providers: [DictionaryService, { provide: CatalogApi, useValue: api }],
    });
    service = TestBed.inject(DictionaryService);
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('caches spots per key and does not refetch within the TTL', async () => {
    api.listSpots.mockReturnValue(of([spotFixture()]));

    await firstValueFrom(service.spots());
    await firstValueFrom(service.spots());

    expect(api.listSpots).toHaveBeenCalledTimes(1);
  });

  it('shares one in-flight request between concurrent callers', async () => {
    const subject = new Subject<ReturnType<typeof spotFixture>[]>();
    api.listSpots.mockReturnValue(subject.asObservable());

    const first = firstValueFrom(service.spots());
    const second = firstValueFrom(service.spots());

    expect(api.listSpots).toHaveBeenCalledTimes(1);

    subject.next([spotFixture()]);
    subject.complete();

    await expect(first).resolves.toHaveLength(1);
    await expect(second).resolves.toHaveLength(1);
  });

  it('refetches after the 5-minute TTL expires', async () => {
    api.listSpots.mockReturnValue(of([spotFixture()]));

    await firstValueFrom(service.spots());
    vi.advanceTimersByTime(5 * 60 * 1000 + 1);
    await firstValueFrom(service.spots());

    expect(api.listSpots).toHaveBeenCalledTimes(2);
  });

  it('force reload bypasses the cache', async () => {
    api.listSpots.mockReturnValue(of([spotFixture()]));

    await firstValueFrom(service.spots());
    await firstValueFrom(service.spots(true));

    expect(api.listSpots).toHaveBeenCalledTimes(2);
  });

  it('invalidate(key) drops only that key', async () => {
    api.listSpots.mockReturnValue(of([spotFixture()]));
    api.listInventoryTypes.mockReturnValue(of([inventoryTypeFixture()]));

    await firstValueFrom(service.spots());
    await firstValueFrom(service.inventoryTypes());
    service.invalidate('spots');

    await firstValueFrom(service.spots());
    await firstValueFrom(service.inventoryTypes());

    expect(api.listSpots).toHaveBeenCalledTimes(2);
    expect(api.listInventoryTypes).toHaveBeenCalledTimes(1);
  });

  it('invalidate() drops all keys', async () => {
    api.listSpots.mockReturnValue(of([spotFixture()]));
    api.listInventoryTypes.mockReturnValue(of([inventoryTypeFixture()]));
    api.listRepairCenters.mockReturnValue(of([{ id: 1, address: 'Ремонт, 2' }]));

    await firstValueFrom(service.spots());
    await firstValueFrom(service.inventoryTypes());
    await firstValueFrom(service.repairCenters());
    service.invalidate();

    await firstValueFrom(service.spots());
    await firstValueFrom(service.inventoryTypes());
    await firstValueFrom(service.repairCenters());

    expect(api.listSpots).toHaveBeenCalledTimes(2);
    expect(api.listInventoryTypes).toHaveBeenCalledTimes(2);
    expect(api.listRepairCenters).toHaveBeenCalledTimes(2);
  });

  it('does not cache a failed dictionary request', async () => {
    const problem = problemFixture({ status: 500, code: 'INTERNAL_ERROR' });
    api.listSpots
      .mockReturnValueOnce(throwError(() => problem))
      .mockReturnValueOnce(of([spotFixture()]));

    await expect(firstValueFrom(service.spots())).rejects.toBe(problem);
    await expect(firstValueFrom(service.spots())).resolves.toHaveLength(1);

    expect(api.listSpots).toHaveBeenCalledTimes(2);
  });
});
