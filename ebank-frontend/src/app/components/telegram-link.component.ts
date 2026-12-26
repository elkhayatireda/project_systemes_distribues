import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { CreditService, TelegramLinkStatus, TelegramLinkToken } from '../services/credit.service';

@Component({
  selector: 'app-telegram-link',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="card">
      <h2>Liaison avec Telegram</h2>
      <p>Associez votre compte Telegram pour soumettre et suivre vos demandes de crédit directement depuis le chatbot E-Bank.</p>

      @if (loading()) {
        <p>Vérification du statut...</p>
      } @else if (status()?.linked) {
        <div class="alert alert-success">
          <p><strong>Compte Telegram associé !</strong></p>
          <p>ID Telegram : {{ status()?.telegramUserId }}</p>
          <p>Associé le : {{ status()?.linkedAt | date:'dd/MM/yyyy HH:mm' }}</p>
          <button class="btn btn-danger" (click)="revoke()">Révoquer l'association</button>
        </div>
      } @else {
        <div>
          <p>Votre compte n'est pas encore associé à Telegram.</p>
          <div class="form-group">
            <label for="botUsername">Nom d'utilisateur du bot Telegram</label>
            <input id="botUsername" [(ngModel)]="botUsername" placeholder="ebank_credit_bot" />
          </div>
          <button class="btn btn-primary" (click)="generateToken()">Générer un lien d'association</button>

          @if (tokenData(); as t) {
            <div class="summary-box" style="margin-top: 1rem;">
              <p><strong>Lien généré (valable jusqu'à {{ t.expiresAt | date:'HH:mm:ss' }}) :</strong></p>
              <p>
                <a [href]="'https://t.me/' + botUsername + '?start=' + t.token" target="_blank" class="btn btn-primary">
                  Ouvrir dans Telegram
                </a>
              </p>
              <small>Ou envoyez la commande suivante au bot : <code>/start {{ t.token }}</code></small>
            </div>
          }
        </div>
      }

      @if (error()) {
        <div class="alert alert-error" style="margin-top: 1rem;">{{ error() }}</div>
      }
    </div>
  `
})
export class TelegramLinkComponent implements OnInit {
  private readonly creditService = inject(CreditService);

  botUsername = 'ebank_credit_bot';
  status = signal<TelegramLinkStatus | null>(null);
  tokenData = signal<TelegramLinkToken | null>(null);
  loading = signal(true);
  error = signal<string | null>(null);

  ngOnInit() {
    this.loadStatus();
  }

  loadStatus() {
    this.loading.set(true);
    this.creditService.getTelegramStatus().subscribe({
      next: (res) => {
        this.status.set(res);
        this.loading.set(false);
      },
      error: () => {
        this.error.set('Erreur lors de la vérification du statut Telegram.');
        this.loading.set(false);
      }
    });
  }

  generateToken() {
    this.error.set(null);
    this.creditService.generateTelegramToken().subscribe({
      next: (res) => this.tokenData.set(res),
      error: () => this.error.set('Impossible de générer le jeton de liaison.')
    });
  }

  revoke() {
    this.error.set(null);
    this.creditService.revokeTelegramLink().subscribe({
      next: () => {
        this.tokenData.set(null);
        this.loadStatus();
      },
      error: () => this.error.set('Impossible de révoquer l\'association.')
    });
  }
}
