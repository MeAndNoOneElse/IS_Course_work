import { BreakpointObserver } from '@angular/cdk/layout';
import { Component, computed, inject, input, output } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { DialogModule } from 'primeng/dialog';
import { map } from 'rxjs/operators';

@Component({
  selector: 'gp-dialog-shell',
  standalone: true,
  imports: [DialogModule],
  templateUrl: './dialog-shell.html',
  styleUrl: './dialog-shell.scss',
})
export class DialogShell {
  readonly header = input.required<string>();
  readonly visible = input.required<boolean>();
  readonly visibleChange = output<boolean>();
  readonly width = input('480px');
  readonly showFooter = input(true);

  private readonly breakpoints = inject(BreakpointObserver);
  protected readonly isMobile = toSignal(
    this.breakpoints.observe('(max-width: 599px)').pipe(map((state) => state.matches)),
    { initialValue: false },
  );
  protected readonly dialogStyle = computed(() => ({
    width: this.isMobile() ? '100%' : this.width(),
    maxWidth: this.isMobile() ? '100%' : 'calc(100vw - 32px)',
  }));
  protected readonly dialogPosition = computed(() => (this.isMobile() ? 'bottom' : 'center'));
}

