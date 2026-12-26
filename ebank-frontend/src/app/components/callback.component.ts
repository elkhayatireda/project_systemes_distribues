import { Component, OnInit, inject } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { AuthService } from '../services/auth.service';

@Component({
  selector: 'app-callback',
  standalone: true,
  template: `<div class="card"><p>Authentification en cours...</p></div>`
})
export class CallbackComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly authService = inject(AuthService);

  async ngOnInit() {
    const code = this.route.snapshot.queryParamMap.get('code');
    if (code) {
      const ok = await this.authService.handleCallback(code);
      if (ok) {
        if (this.authService.hasRole('CONSEILLER')) {
          this.router.navigate(['/advisor']);
        } else {
          this.router.navigate(['/credits/my']);
        }
        return;
      }
    }
    this.router.navigate(['/']);
  }
}
