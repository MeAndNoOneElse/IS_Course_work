import { Component, computed, input } from '@angular/core';
import { SkeletonModule } from 'primeng/skeleton';

@Component({
  selector: 'gp-loading-skeleton',
  standalone: true,
  imports: [SkeletonModule],
  templateUrl: './loading-skeleton.html',
  styleUrl: './loading-skeleton.scss',
})
export class LoadingSkeleton {
  readonly rows = input(5);
  readonly variant = input<'table' | 'cards' | 'text'>('table');

  protected readonly items = computed(() =>
    Array.from({ length: Math.max(1, Math.min(this.rows(), 20)) }, (_, index) => index),
  );
}
