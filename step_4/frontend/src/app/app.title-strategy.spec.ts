import { TestBed } from '@angular/core/testing';
import { Title } from '@angular/platform-browser';
import { provideRouter, RouterStateSnapshot } from '@angular/router';

import { PageTitleService } from '@core/services/page-title.service';
import { GpTitleStrategy } from './app.title-strategy';

function snapshotWithTitle(title: string | undefined): RouterStateSnapshot {
  return { root: { title, firstChild: null } } as unknown as RouterStateSnapshot;
}

// Covers FR-UI-SHELL-04, PLAYBOOK §5.3/§4.8 (GpTitleStrategy/PageTitleService), Module M2.
describe('GpTitleStrategy / PageTitleService', () => {
  let title: Title;
  let strategy: GpTitleStrategy;
  let pageTitle: PageTitleService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [GpTitleStrategy, PageTitleService, provideRouter([])],
    });
    title = TestBed.inject(Title);
    strategy = TestBed.inject(GpTitleStrategy);
    pageTitle = TestBed.inject(PageTitleService);
  });

  it('appends "— Горный прокат" to the route title', () => {
    strategy.updateTitle(snapshotWithTitle('Вход'));
    expect(title.getTitle()).toBe('Вход — Горный прокат');
  });

  it('handles a route without a title safely', () => {
    strategy.updateTitle(snapshotWithTitle(undefined));
    expect(title.getTitle()).toBe('Горный прокат');
  });

  it('PageTitleService.set() sets "<section> — Горный прокат"', () => {
    pageTitle.set('Бронь №42');
    expect(title.getTitle()).toBe('Бронь №42 — Горный прокат');
  });

  it('PageTitleService.reset() returns to the application title', () => {
    pageTitle.set('Бронь №42');
    pageTitle.reset();
    expect(title.getTitle()).toBe('Горный прокат');
  });
});
