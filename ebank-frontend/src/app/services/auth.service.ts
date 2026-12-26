import { Injectable, signal, computed } from '@angular/core';

export interface UserProfile {
  sub: string;
  username: string;
  name: string;
  roles: string[];
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly keycloakUrl = 'http://localhost:8080/realms/ebank/protocol/openid-connect';
  private readonly clientId = 'ebank-angular';
  private readonly redirectUri = 'http://localhost:4200/callback';

  private tokenSignal = signal<string | null>(sessionStorage.getItem('ebank_access_token'));

  readonly isAuthenticated = computed(() => {
    const token = this.tokenSignal();
    if (!token) return false;
    const payload = this.decodeJwt(token);
    return payload && payload.exp * 1000 > Date.now();
  });

  readonly userProfile = computed<UserProfile | null>(() => {
    const token = this.tokenSignal();
    if (!token) return null;
    const payload = this.decodeJwt(token);
    if (!payload) return null;
    return {
      sub: payload.sub,
      username: payload.preferred_username || payload.sub,
      name: payload.name || payload.preferred_username || 'Utilisateur',
      roles: payload.realm_access?.roles || []
    };
  });

  getToken(): string | null {
    return this.tokenSignal();
  }

  hasRole(role: string): boolean {
    return this.userProfile()?.roles.includes(role) ?? false;
  }

  async login(): Promise<void> {
    const verifier = this.generateRandomString(64);
    sessionStorage.setItem('pkce_verifier', verifier);
    const challenge = await this.sha256Base64Url(verifier);

    const params = new URLSearchParams({
      client_id: this.clientId,
      redirect_uri: this.redirectUri,
      response_type: 'code',
      scope: 'openid profile email',
      code_challenge: challenge,
      code_challenge_method: 'S256'
    });

    window.location.href = `${this.keycloakUrl}/auth?${params.toString()}`;
  }

  async handleCallback(code: string): Promise<boolean> {
    const verifier = sessionStorage.getItem('pkce_verifier');
    if (!verifier) return false;

    const body = new URLSearchParams({
      grant_type: 'authorization_code',
      client_id: this.clientId,
      code,
      redirect_uri: this.redirectUri,
      code_verifier: verifier
    });

    const resp = await fetch(`${this.keycloakUrl}/token`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: body.toString()
    });

    if (!resp.ok) return false;
    const data = await resp.json();
    sessionStorage.setItem('ebank_access_token', data.access_token);
    if (data.id_token) {
      sessionStorage.setItem('ebank_id_token', data.id_token);
    }
    sessionStorage.removeItem('pkce_verifier');
    this.tokenSignal.set(data.access_token);
    return true;
  }

  logout(): void {
    const idToken = sessionStorage.getItem('ebank_id_token');
    sessionStorage.removeItem('ebank_access_token');
    sessionStorage.removeItem('ebank_id_token');
    this.tokenSignal.set(null);
    const params = new URLSearchParams({
      post_logout_redirect_uri: 'http://localhost:4200',
      client_id: this.clientId
    });
    if (idToken) params.set('id_token_hint', idToken);
    window.location.href = `${this.keycloakUrl}/logout?${params.toString()}`;
  }

  private decodeJwt(token: string): any {
    try {
      const base64Url = token.split('.')[1];
      const base64 = base64Url.replace(/-/g, '+').replace(/_/g, '/');
      return JSON.parse(atob(base64));
    } catch {
      return null;
    }
  }

  private generateRandomString(length: number): string {
    const chars = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~';
    const array = new Uint8Array(length);
    crypto.getRandomValues(array);
    return Array.from(array, x => chars[x % chars.length]).join('');
  }

  private async sha256Base64Url(plain: string): Promise<string> {
    const encoder = new TextEncoder();
    const data = encoder.encode(plain);
    const hash = await crypto.subtle.digest('SHA-256', data);
    return btoa(String.fromCharCode(...new Uint8Array(hash)))
      .replace(/\+/g, '-')
      .replace(/\//g, '_')
      .replace(/=+$/, '');
  }
}
