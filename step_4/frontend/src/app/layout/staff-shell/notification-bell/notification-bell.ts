import { Component, input, output } from '@angular/core';
import { BadgeModule } from 'primeng/badge';

@Component({
  selector: 'gp-notification-bell',
  standalone: true,
  imports: [BadgeModule],
  templateUrl: './notification-bell.html',
  styleUrl: './notification-bell.scss',
})
export class NotificationBell {
  readonly unreadCount = input(0);
  readonly bellClick = output<void>();
}
