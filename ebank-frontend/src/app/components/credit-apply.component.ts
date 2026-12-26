import { Component, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { CreditRequest, CreditService } from '../services/credit.service';

@Component({
  selector: 'app-credit-apply',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="card">
      <h2>Nouvelle demande de crédit</h2>

      @if (submittedRequest(); as req) {
        <div class="alert alert-success">
          <h3>Demande enregistrée avec succès !</h3>
          <p>Référence : <strong>{{ req.reference }}</strong></p>
          <p>Montant : {{ req.amount | number:'1.2-2' }} MAD | Durée : {{ req.durationMonths }} mois</p>
          <p>Statut : <span class="badge badge-pending">En attente</span></p>
          <button class="btn btn-primary" (click)="reset()">Faire une autre demande</button>
        </div>
      } @else if (confirming()) {
        <div class="summary-box">
          <h3>Récapitulatif de votre demande</h3>
          <p><strong>Montant demandé :</strong> {{ amount | number:'1.2-2' }} MAD</p>
          <p><strong>Durée souhaitée :</strong> {{ durationMonths }} mois</p>
          <p>Confirmez-vous l'envoi de cette demande de crédit ?</p>
          @if (error()) {
            <div class="alert alert-error">{{ error() }}</div>
          }
          <div class="actions">
            <button class="btn btn-secondary" (click)="confirming.set(false)" [disabled]="loading()">Modifier</button>
            <button class="btn btn-primary" (click)="submit()" [disabled]="loading()">
              {{ loading() ? 'Envoi en cours...' : 'Confirmer et envoyer' }}
            </button>
          </div>
        </div>
      } @else {
        <form (ngSubmit)="goToSummary()" #creditForm="ngForm">
          <div class="form-group">
            <label for="amount">Montant souhaité (MAD)</label>
            <input id="amount" name="amount" type="number" [(ngModel)]="amount" required min="1000" max="10000000" />
            <small>Entre 1 000 MAD et 10 000 000 MAD</small>
          </div>
          <div class="form-group">
            <label for="duration">Durée (en mois)</label>
            <input id="duration" name="duration" type="number" [(ngModel)]="durationMonths" required min="3" max="360" />
            <small>Entre 3 et 360 mois</small>
          </div>
          @if (error()) {
            <div class="alert alert-error">{{ error() }}</div>
          }
          <button type="submit" class="btn btn-primary" [disabled]="!creditForm.valid">Continuer vers le récapitulatif</button>
        </form>
      }
    </div>
  `
})
export class CreditApplyComponent {
  private readonly creditService = inject(CreditService);

  amount = 20000;
  durationMonths = 24;
  confirming = signal(false);
  loading = signal(false);
  error = signal<string | null>(null);
  submittedRequest = signal<CreditRequest | null>(null);

  goToSummary() {
    this.error.set(null);
    if (this.amount < 1000 || this.amount > 10000000) {
      this.error.set('Le montant doit être compris entre 1 000 et 10 000 000 MAD.');
      return;
    }
    if (this.durationMonths < 3 || this.durationMonths > 360) {
      this.error.set('La durée doit être comprise entre 3 et 360 mois.');
      return;
    }
    this.confirming.set(true);
  }

  submit() {
    this.loading.set(true);
    this.error.set(null);
    this.creditService.submitCredit(this.amount, this.durationMonths).subscribe({
      next: (res) => {
        this.submittedRequest.set(res);
        this.loading.set(false);
        this.confirming.set(false);
      },
      error: (err) => {
        this.error.set(err.error?.message || 'Erreur lors de la soumission de la demande.');
        this.loading.set(false);
      }
    });
  }

  reset() {
    this.submittedRequest.set(null);
    this.confirming.set(false);
    this.error.set(null);
  }
}
