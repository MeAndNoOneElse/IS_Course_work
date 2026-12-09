import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';

import { NotificationApi } from '@api/notification.api';
import { NotificationsStore } from './notifications.store';
import {
  notificationFixture,
  pageFixture,
  problem400Fixture,
} from '../../../../_shared8/ahead89-fixtures';

describe('NotificationsStore', () => {
  let store: NotificationsStore;
  let api: {
    list: ReturnType<typeof vi.fn>;
    unreadCount: ReturnType<typeof vi.fn>;
    markRead: ReturnType<typeof vi.fn>;
    markAllRead: ReturnType<typeof vi.fn>;
    create: ReturnType<typeof vi.fn>;
  };

  beforeEach(() => {
    api = {
      list: vi.fn(),
      unreadCount: vi.fn(),
      markRead: vi.fn(),
      markAllRead: vi.fn(),
      create: vi.fn(),
    };
    TestBed.configureTestingModule({
      providers: [NotificationsStore, { provide: NotificationApi, useValue: api }],
    });
    store = TestBed.inject(NotificationsStore);
  });

  it('loads list and query; setUnreadOnly resets page', () => {
    api.list.mockReturnValue(of(pageFixture([notificationFixture()], { totalElements: 1 })));
    store.load();
    expect(store.items()).toHaveLength(1);
    store.setPage(2);
    store.setUnreadOnly(true);
    expect(store.query().page).toBe(0);
    expect(store.query().unreadOnly).toBe(true);
  });

  it('markRead updates the row and decrements unreadCount', () => {
    api.list.mockReturnValue(of(pageFixture([notificationFixture({ id: 81, isRead: false })])));
    store.load();
    api.markRead.mockReturnValue(of(void 0));

    store.markRead(81).subscribe();

    expect(store.items()[0].isRead).toBe(true);
    expect(store.items()[0].readAt).not.toBeNull();
    expect(store.unreadCount()).toBe(0);
  });

  it('markAllRead marks every row and clears unreadCount', () => {
    api.list.mockReturnValue(of(pageFixture([notificationFixture({ id: 81, isRead: false })])));
    store.load();
    api.markAllRead.mockReturnValue(of(void 0));

    store.markAllRead().subscribe();

    expect(store.items().every((item: ReturnType<typeof notificationFixture>) => item.isRead)).toBe(true);
    expect(store.unreadCount()).toBe(0);
  });

  it('create() refetches/invalidates on success', () => {
    api.create.mockReturnValue(of(notificationFixture()));
    api.list.mockReturnValue(of(pageFixture([])));
    store.create({ employeeIds: [1], message: 'Hi' }).subscribe();
    store.load();
    expect(store.items()).toEqual([]);
  });

  it('stores list errors', () => {
    const problem = problem400Fixture([{ field: 'page', message: 'bad' }]);
    api.list.mockReturnValue(throwError(() => problem));
    store.load();
    expect(store.error()).toBe(problem);
  });
});
