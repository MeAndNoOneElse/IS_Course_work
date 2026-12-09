import { TestBed } from '@angular/core/testing';
import { Title } from '@angular/platform-browser';

import { PageTitleService } from './page-title.service';

// Covers PageTitleService, Module M1.
describe('PageTitleService', () => {
  let service: PageTitleService;
  let title: Title;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [PageTitleService] });
    service = TestBed.inject(PageTitleService);
    title = TestBed.inject(Title);
  });

  it('set() appends the product suffix', () => {
    service.set('Бронь №42');
    expect(title.getTitle()).toBe('Бронь №42 — Горный прокат');
  });

  it('reset() returns to the product title', () => {
    service.set('Вход');
    service.reset();
    expect(title.getTitle()).toBe('Горный прокат');
  });
});
