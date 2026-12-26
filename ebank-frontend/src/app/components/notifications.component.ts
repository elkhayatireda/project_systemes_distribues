import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { CreditService, NotificationItem } from '../services/credit.service';

@Component({
  selector: 'app-notifications',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="card">
      <div class="header-row">
        <h2>Mes notifications</h2>
        <button class="btn btn-secondary" (click)="load()">Actualiser</button>
      </div>

      @if (loading()) {
        <p>Chargement de vos notifications...</p>
      } @else if (error()) {
        <div class="alert alert-error">{{ error() }}</div>
      } @else if (notifications().length === 0) {
        <p class="empty-state">Aucune notification de décision pour le moment.</p>
      } @else {
        <div class="notif-list">
          @for (n of notifications(); track n.id) {
            <div class="notif-item" [ngClass]="'notif-' + n.decision.toLowerCase()">
              <div class="notif-header">
                <strong>Demande {{ n.creditReference }}</strong>
                <span class="badge" [ngClass]="'badge-' + n.decision.toLowerCase()">
                  {{ n.decision === 'ACCEPTED' ? 'Acceptée' : 'Refusée' }}
                </span>
              </div>
              <p>Motif : {{ n.reason }}</p>
              <small>{{ n.createdAt | date:'dd/MM/yyyy HH:mm' }}</small>
            </div>
          }
        </div>
      }
    </div>
  `
})
export class NotificationsComponent implements OnInit {
  private readonly creditService = inject(CreditService);

  notifications = signal<NotificationItem[]>([]);
  loading = signal(true);
  error = signal<string | null>(null);

  ngOnInit() {
    this.load();
  }

  load() {
    this.loading.set(true);
    this.error.set(null);
    this.creditService.getMyNotifications().subscribe({
      next: (data) => {
        this.notifications.set(data);
        this.loading.set(false);
      },
      error: () => {
        this.error.set('Impossible de charger vos notifications.');
        this.loading.set(false);
      }
    });
  }
}
