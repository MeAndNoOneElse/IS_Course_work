import { TestBed } from '@angular/core/testing';
import { of, Subject } from 'rxjs';

import { RentApi } from '@api/rent.api';
import type { Page } from '@models/api.model';
import type { Rent } from '@models/rent.model';
import { RentsStore } from './rents.store';
import { pageFixture, rentFixture } from '../../../../_shared4/ahead45-fixtures';

function rentApiMock() {
  return { listMine: vi.fn(), list: vi.fn(), get: vi.fn(), issue: vi.fn(), returnRent: vi.fn() };
}

// Covers PLAYBOOK §8 M4 RentsStore contract, Module M4.
describe('RentsStore', () => {
  let store: RentsStore;
  let api: ReturnType<typeof rentApiMock>;

  beforeEach(() => {
    api = rentApiMock();
    TestBed.configureTestingModule({
      providers: [RentsStore, { provide: RentApi, useValue: api }],
    });
    store = TestBed.inject(RentsStore);
  });

  it('loads items/total/loading/error/query', () => {
    const subject = new Subject<Page<Rent>>();
    api.listMine.mockReturnValue(subject.asObservable());

    store.load();
    expect(store.loading()).toBe(true);
    expect(api.listMine).toHaveBeenCalledWith({ page: 0, size: 20 });

    subject.next(pageFixture([rentFixture()], { totalElements: 1 }));
    subject.complete();

    expect(store.loading()).toBe(false);
    expect(store.items()).toHaveLength(1);
    expect(store.total()).toBe(1);
    expect(store.error()).toBeNull();
  });

  it('load(patch) forwards the state filter', () => {
    api.listMine.mockReturnValue(of(pageFixture([])));

    store.load({ state: 'OVERDUE' });

    expect(store.query().state).toBe('OVERDUE');
    expect(api.listMine).toHaveBeenCalledWith(expect.objectContaining({ state: 'OVERDUE' }));
  });

  it('setPage/setSize/reload use the updated query', () => {
    api.listMine.mockReturnValue(of(pageFixture([])));

    store.setPage(1);
    store.setSize(10);
    store.reload();

    expect(store.query().page).toBe(1);
    expect(store.query().size).toBe(10);
    expect(api.listMine).toHaveBeenCalledWith({ page: 1, size: 10 });
  });

  it('invalidate() keeps items until the next response', () => {
    api.listMine.mockReturnValueOnce(of(pageFixture([rentFixture()])));
    store.load();
    const before = store.items();

    store.invalidate();
    const subject = new Subject<Page<Rent>>();
    api.listMine.mockReturnValueOnce(subject.asObservable());
    store.load();

    expect(store.items()).toBe(before);

    subject.next(pageFixture([rentFixture({ id: 99 })]));
    subject.complete();
    expect(store.items()[0].id).toBe(99);
  });
});
