import { provideZonelessChangeDetection } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { NotificationBell } from './notification-bell';
import { findButtonByText } from '../../../../../_shared8/ahead89-harness';

describe('NotificationBell', () => {
  let fixture: ComponentFixture<NotificationBell>;

  function create(count: number): void {
    TestBed.configureTestingModule({
      imports: [NotificationBell],
      providers: [provideZonelessChangeDetection()],
    });
    fixture = TestBed.createComponent(NotificationBell);
    fixture.componentRef.setInput('count', count);
    fixture.detectChanges();
  }

  it('hides the badge at 0 and exposes aria-label', () => {
    create(0);
    expect(
      (fixture.nativeElement as HTMLElement).querySelector('[aria-label="Уведомления"]'),
    ).not.toBeNull();
    expect((fixture.nativeElement as HTMLElement).querySelector('.p-badge')).toBeNull();
  });

  it('shows the badge for count > 0', () => {
    create(3);
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('3');
  });

  it('does not inject polling or expose navigation actions', () => {
    create(2);
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Прочитать')).toBeNull();
  });
});
