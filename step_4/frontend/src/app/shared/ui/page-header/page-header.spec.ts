import { Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { PageHeader } from './page-header';

@Component({
  standalone: true,
  imports: [PageHeader],
  template: `
    <gp-page-header [title]="title" [subtitle]="subtitle" [breadcrumbs]="breadcrumbs">
      <button type="button" data-test="action">Действие</button>
    </gp-page-header>
  `,
})
class PageHeaderHost {
  title = 'Инвентарь';
  subtitle = 'Список предметов';
  breadcrumbs = [
    { label: 'Обзор', routerLink: '/app' },
    { label: 'Инвентарь' },
  ];
}

// Covers FR-UI-SHELL-04, PLAYBOOK §5.4 (PageHeader), Module M1.
describe('PageHeader', () => {
  let fixture: ComponentFixture<PageHeaderHost>;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [PageHeaderHost],
      providers: [provideRouter([])],
    });
    fixture = TestBed.createComponent(PageHeaderHost);
    fixture.detectChanges();
  });

  it('renders the title and subtitle', () => {
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';

    expect(text).toContain('Инвентарь');
    expect(text).toContain('Список предметов');
  });

  it('renders breadcrumb labels and links', () => {
    const anchors = Array.from(
      (fixture.nativeElement as HTMLElement).querySelectorAll('a'),
    ) as HTMLAnchorElement[];

    const overview = anchors.find((anchor) => (anchor.textContent ?? '').includes('Обзор'));
    expect(overview).toBeDefined();
    expect(overview?.getAttribute('href')).toContain('/app');

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Инвентарь');
  });

  it('projects the action slot', () => {
    const action = (fixture.nativeElement as HTMLElement).querySelector('[data-test="action"]');

    expect(action).not.toBeNull();
    expect(action?.textContent).toContain('Действие');
  });
});
