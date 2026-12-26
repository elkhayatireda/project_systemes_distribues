import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { CommonModule } from '@angular/common';
import { AuthService } from './services/auth.service';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, RouterOutlet, RouterLink, RouterLinkActive],
  template: `
    <header class="navbar">
      <div class="brand">E-Bank Maroc</div>
      <nav class="nav-links">
        @if (auth.isAuthenticated()) {
          @if (auth.hasRole('CLIENT')) {
            <a routerLink="/credits/apply" routerLinkActive="active">Demander un crédit</a>
            <a routerLink="/credits/my" routerLinkActive="active">Mes demandes</a>
            <a routerLink="/notifications" routerLinkActive="active">Notifications</a>
            <a routerLink="/telegram" routerLinkActive="active">Telegram</a>
          }
          @if (auth.hasRole('CONSEILLER')) {
            <a routerLink="/advisor" routerLinkActive="active">Tableau de bord Conseiller</a>
          }
          <span class="user-info">{{ auth.userProfile()?.name }}</span>
          <button class="btn btn-secondary btn-sm" (click)="auth.logout()">Déconnexion</button>
        } @else {
          <button class="btn btn-primary" (click)="auth.login()">Se connecter</button>
        }
      </nav>
    </header>
    <main class="container">
      <router-outlet />
    </main>
  `
})
export class AppComponent {
  readonly auth = inject(AuthService);
}
