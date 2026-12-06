import { Injectable, inject } from '@angular/core';
import { Title } from '@angular/platform-browser';

const SUFFIX = 'Горный прокат';

@Injectable({ providedIn: 'root' })
export class PageTitleService {
  private readonly title = inject(Title);

  set(section: string): void {
    this.title.setTitle(`${section} — ${SUFFIX}`);
  }

  reset(): void {
    this.title.setTitle(SUFFIX);
  }
}
