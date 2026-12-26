import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { CreditRequest, CreditService } from '../services/credit.service';

@Component({
  selector: 'app-my-credits',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="card">
      <div class="header-row">
        <h2>Mes demandes de crédit</h2>
        <button class="btn btn-secondary" (click)="load()">Actualiser</button>
      </div>

      @if (loading()) {
        <p>Chargement de vos demandes...</p>
      } @else if (error()) {
        <div class="alert alert-error">{{ error() }}</div>
      } @else if (credits().length === 0) {
        <p class="empty-state">Vous n'avez aucune demande de crédit pour le moment.</p>
      } @else {
        <div class="table-responsive">
          <table>
            <thead>
              <tr>
                <th>Référence</th>
                <th>Montant</th>
                <th>Durée</th>
                <th>Canal</th>
                <th>Date de soumission</th>
                <th>Statut</th>
                <th>Décision & Motif</th>
              </tr>
            </thead>
            <tbody>
              @for (c of credits(); track c.reference) {
                <tr>
                  <td><strong>{{ c.reference }}</strong></td>
                  <td>{{ c.amount | number:'1.2-2' }} MAD</td>
                  <td>{{ c.durationMonths }} mois</td>
                  <td><span class="badge badge-channel">{{ c.channel }}</span></td>
                  <td>{{ c.submittedAt | date:'dd/MM/yyyy HH:mm' }}</td>
                  <td>
                    <span class="badge" [ngClass]="'badge-' + c.status.toLowerCase()">
                      {{ translateStatus(c.status) }}
                    </span>
                  </td>
                  <td>
                    @if (c.decidedAt) {
                      <div>{{ c.decidedAt | date:'dd/MM/yyyy HH:mm' }}</div>
                      <small>{{ c.decisionReason }}</small>
                    } @else {
                      <span>-</span>
                    }
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
    </div>
  `
})
export class MyCreditsComponent implements OnInit {
  private readonly creditService = inject(CreditService);

  credits = signal<CreditRequest[]>([]);
  loading = signal(true);
  error = signal<string | null>(null);

  ngOnInit() {
    this.load();
  }

  load() {
    this.loading.set(true);
    this.error.set(null);
    this.creditService.getMyCredits().subscribe({
      next: (data) => {
        this.credits.set(data);
        this.loading.set(false);
      },
      error: () => {
        this.error.set('Impossible de charger vos demandes de crédit.');
        this.loading.set(false);
      }
    });
  }

  translateStatus(status: string): string {
    switch (status) {
      case 'PENDING': return 'En attente';
      case 'ACCEPTED': return 'Acceptée';
      case 'REJECTED': return 'Refusée';
      default: return status;
    }
  }
}
