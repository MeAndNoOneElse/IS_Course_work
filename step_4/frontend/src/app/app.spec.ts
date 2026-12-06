import { Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { SessionService, type SessionStatus } from './core/auth/session.service';
import { AuthService } from './core/auth/auth.service';
import { AppShell } from './app';
import { provideTestProviders } from '../testing/test-providers';

@Component({ standalone: true, template: '' })
class DummyPage {}

class SessionMock {
  readonly status = signal<SessionStatus>('unknown');
  readonly user = signal(null);
  readonly initialized = signal(false);
  readonly isAuthenticated = signal(false);
  readonly role = signal(null);
  readonly isStaff = signal(false);
  readonly isManager = signal(false);
  applyTokenResponse = vi.fn();
  setUser = vi.fn();
  clear = vi.fn();
  restore = vi.fn();
}

// Covers PLAYBOOK §5.5 (AppShell), Module M1.
describe('AppShell', () => {
  let fixture: ComponentFixture<AppShell>;
  let session: SessionMock;

  beforeEach(() => {
    session = new SessionMock();
    TestBed.configureTestingModule({
      imports: [AppShell],
      providers: provideTestProviders([
        provideRouter([{ path: '**', component: DummyPage }]),
        { provide: SessionService, useValue: session },
        {
          provide: AuthService,
          useValue: {
            homeFor: vi.fn(() => '/'),
            login: vi.fn(),
            registerClient: vi.fn(),
            logout: vi.fn(),
            refresh: vi.fn(),
            me: vi.fn(),
            restoreSession: vi.fn(),
            clearSession: vi.fn(),
          },
        },
      ]),
    });
    fixture = TestBed.createComponent(AppShell);
    fixture.detectChanges();
  });

  it('creates the root shell', () => {
    expect(fixture.componentInstance).toBeTruthy();
  });

  it('renders router-outlet, toast host, and confirm-dialog host', () => {
    const root = fixture.nativeElement as HTMLElement;

    expect(root.querySelector('router-outlet')).not.toBeNull();
    expect(root.querySelector('p-toast')).not.toBeNull();
    expect(root.querySelector('p-confirmdialog')).not.toBeNull();
  });

  it('shows the boot overlay only while the session is restoring', () => {
    session.status.set('restoring');
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Загрузка…');

    session.status.set('authenticated');
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).textContent).not.toContain('Загрузка…');
  });
});
