import { Component, OnDestroy, input, output } from '@angular/core';

@Component({
  selector: 'gp-search-input',
  standalone: true,
  templateUrl: './search-input.html',
  styleUrl: './search-input.scss',
})
export class SearchInput implements OnDestroy {
  readonly value = input('');
  readonly placeholder = input('Поиск');
  readonly debounceMs = input(300);
  readonly searchChange = output<string>();

  private timer: ReturnType<typeof setTimeout> | null = null;

  protected onInput(event: Event): void {
    const target = event.target;
    if (!(target instanceof HTMLInputElement)) {
      return;
    }
    const value = target.value;
    this.clearTimer();
    this.timer = setTimeout(() => {
      this.timer = null;
      this.searchChange.emit(value);
    }, this.debounceMs());
  }

  ngOnDestroy(): void {
    this.clearTimer();
  }

  private clearTimer(): void {
    if (this.timer !== null) {
      clearTimeout(this.timer);
      this.timer = null;
    }
  }
}
