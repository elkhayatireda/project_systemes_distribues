import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AdvisorDashboardStats, CreditRequest, CreditService } from '../services/credit.service';

@Component({
  selector: 'app-advisor-dashboard',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="dashboard">
      <h2>Tableau de bord Conseiller</h2>

      <div class="filter-bar card">
        <div class="form-group">
          <label>Date de début</label>
          <input type="date" [(ngModel)]="fromDate" />
        </div>
        <div class="form-group">
          <label>Date de fin</label>
          <input type="date" [(ngModel)]="toDate" />
        </div>
        <button class="btn btn-primary" (click)="loadAll()">Filtrer</button>
        <button class="btn btn-secondary" (click)="clearFilters()">Réinitialiser</button>
      </div>

      @if (stats(); as s) {
        <div class="kpi-grid">
          <div class="kpi-card kpi-pending">
            <h3>En attente</h3>
            <p class="kpi-value">{{ s.pendingCount }}</p>
          </div>
          <div class="kpi-card kpi-accepted">
            <h3>Acceptées</h3>
            <p class="kpi-value">{{ s.acceptedCount }}</p>
          </div>
          <div class="kpi-card kpi-rejected">
            <h3>Refusées</h3>
            <p class="kpi-value">{{ s.rejectedCount }}</p>
          </div>
          <div class="kpi-card kpi-time">
            <h3>Temps moyen de traitement</h3>
            <p class="kpi-value">{{ s.averageProcessingTimeHours }} h</p>
          </div>
        </div>
      }

      <div class="card">
        <h3>Gestion des demandes de crédit</h3>
        @if (loading()) {
          <p>Chargement...</p>
        } @else if (credits().length === 0) {
          <p class="empty-state">Aucune demande trouvée pour cette période.</p>
        } @else {
          <div class="table-responsive">
            <table>
              <thead>
                <tr>
                  <th>Référence</th>
                  <th>Client</th>
                  <th>Montant</th>
                  <th>Durée</th>
                  <th>Canal</th>
                  <th>Date</th>
                  <th>Statut</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                @for (c of credits(); track c.reference) {
                  <tr>
                    <td><strong>{{ c.reference }}</strong></td>
                    <td>{{ c.customerName || c.customerId }}</td>
                    <td>{{ c.amount | number:'1.2-2' }} MAD</td>
                    <td>{{ c.durationMonths }} mois</td>
                    <td><span class="badge badge-channel">{{ c.channel }}</span></td>
                    <td>{{ c.submittedAt | date:'dd/MM/yyyy HH:mm' }}</td>
                    <td>
                      <span class="badge" [ngClass]="'badge-' + c.status.toLowerCase()">
                        {{ c.status }}
                      </span>
                    </td>
                    <td>
                      @if (c.status === 'PENDING') {
                        <button class="btn btn-primary btn-sm" (click)="openDecision(c)">Traiter</button>
                      } @else {
                        <small>{{ c.decisionReason }}</small>
                      }
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      </div>

      @if (selectedRequest(); as sel) {
        <div class="modal-backdrop">
          <div class="modal card">
            <h3>Traiter la demande {{ sel.reference }}</h3>
            <p><strong>Client :</strong> {{ sel.customerName || sel.customerId }}</p>
            <p><strong>Montant :</strong> {{ sel.amount | number:'1.2-2' }} MAD sur {{ sel.durationMonths }} mois</p>
            <p><strong>Canal :</strong> {{ sel.channel }}</p>
            <div class="form-group">
              <label for="reason">Motif de décision (obligatoire)</label>
              <textarea id="reason" [(ngModel)]="decisionReason" rows="3" placeholder="Saisissez le motif..."></textarea>
            </div>
            @if (error()) {
              <div class="alert alert-error">{{ error() }}</div>
            }
            <div class="actions">
              <button class="btn btn-secondary" (click)="selectedRequest.set(null)">Annuler</button>
              <button class="btn btn-danger" (click)="decide('REJECT')" [disabled]="!decisionReason.trim()">Refuser</button>
              <button class="btn btn-primary" (click)="decide('ACCEPT')" [disabled]="!decisionReason.trim()">Accepter</button>
            </div>
          </div>
        </div>
      }
    </div>
  `
})
export class AdvisorDashboardComponent implements OnInit {
  private readonly creditService = inject(CreditService);

  credits = signal<CreditRequest[]>([]);
  stats = signal<AdvisorDashboardStats | null>(null);
  loading = signal(true);
  selectedRequest = signal<CreditRequest | null>(null);
  decisionReason = '';
  error = signal<string | null>(null);

  fromDate = '';
  toDate = '';

  ngOnInit() {
    this.loadAll();
  }

  loadAll() {
    this.loading.set(true);
    const fromIso = this.fromDate ? `${this.fromDate}T00:00:00.000Z` : undefined;
    const toIso = this.toDate ? `${this.toDate}T23:59:59.999Z` : undefined;

    this.creditService.getAdvisorStats(fromIso, toIso).subscribe(s => this.stats.set(s));
    this.creditService.getAdvisorCredits(fromIso, toIso).subscribe({
      next: (data) => {
        this.credits.set(data);
        this.loading.set(false);
      },
      error: () => this.loading.set(false)
    });
  }

  clearFilters() {
    this.fromDate = '';
    this.toDate = '';
    this.loadAll();
  }

  openDecision(req: CreditRequest) {
    this.selectedRequest.set(req);
    this.decisionReason = '';
    this.error.set(null);
  }

  decide(action: 'ACCEPT' | 'REJECT') {
    const req = this.selectedRequest();
    if (!req || !this.decisionReason.trim()) return;

    const obs = action === 'ACCEPT'
      ? this.creditService.acceptCredit(req.reference, this.decisionReason)
      : this.creditService.rejectCredit(req.reference, this.decisionReason);

    obs.subscribe({
      next: () => {
        this.selectedRequest.set(null);
        this.loadAll();
      },
      error: (err) => this.error.set(err.error?.message || 'Erreur lors du traitement.')
    });
  }
}
