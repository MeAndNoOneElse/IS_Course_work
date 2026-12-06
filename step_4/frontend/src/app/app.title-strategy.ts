import { inject, Injectable } from '@angular/core';
import { Title } from '@angular/platform-browser';
import { RouterStateSnapshot, TitleStrategy } from '@angular/router';

const SUFFIX = 'Горный прокат';

interface TitleNode {
  readonly title?: unknown;
  readonly firstChild?: unknown;
  readonly children?: readonly unknown[];
}

/**
 * Appends the application suffix to the deepest route title.
 *
 * Walks `title`/`children`/`firstChild` directly so the strategy also works with
 * partial route snapshots (see `app.title-strategy.spec.ts`) and with the
 * `ActivatedRouteSnapshot.title` getter used by Angular 21.
 */
@Injectable()
export class GpTitleStrategy extends TitleStrategy {
  private readonly title = inject(Title);

  override updateTitle(snapshot: RouterStateSnapshot): void {
    const pageTitle = this.resolveTitle(snapshot);
    this.title.setTitle(pageTitle ? `${pageTitle} — ${SUFFIX}` : SUFFIX);
  }

  private resolveTitle(snapshot: RouterStateSnapshot): string | undefined {
    let node = snapshot.root as TitleNode | undefined;
    let pageTitle: string | undefined;

    while (node) {
      if (typeof node.title === 'string' && node.title.trim()) {
        pageTitle = node.title;
      }
      const children = Array.isArray(node.children) ? node.children : [];
      const next: unknown = children[0] ?? node.firstChild;
      node = next && typeof next === 'object' ? (next as TitleNode) : undefined;
    }

    return pageTitle;
  }
}
