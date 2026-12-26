import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface CreditRequest {
  id: number;
  reference: string;
  customerId: string;
  customerName: string;
  amount: number;
  durationMonths: number;
  status: 'PENDING' | 'ACCEPTED' | 'REJECTED';
  channel: 'ANGULAR' | 'TELEGRAM';
  submittedAt: string;
  decidedAt?: string;
  decisionReason?: string;
  advisorId?: string;
}

export interface AdvisorDashboardStats {
  pendingCount: number;
  acceptedCount: number;
  rejectedCount: number;
  averageProcessingTimeHours: number;
}

export interface NotificationItem {
  id: number;
  eventId: string;
  customerId: string;
  creditReference: string;
  decision: string;
  reason: string;
  eventTimestamp: string;
  createdAt: string;
}

export interface TelegramLinkStatus {
  linked: boolean;
  telegramUserId?: number;
  linkedAt?: string;
}

export interface TelegramLinkToken {
  token: string;
  expiresAt: string;
}

@Injectable({ providedIn: 'root' })
export class CreditService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = 'http://localhost:9999/api';

  submitCredit(amount: number, durationMonths: number): Observable<CreditRequest> {
    return this.http.post<CreditRequest>(`${this.apiUrl}/credits`, { amount, durationMonths });
  }

  getMyCredits(): Observable<CreditRequest[]> {
    return this.http.get<CreditRequest[]>(`${this.apiUrl}/credits/my`);
  }

  getMyNotifications(): Observable<NotificationItem[]> {
    return this.http.get<NotificationItem[]>(`${this.apiUrl}/notifications/my`);
  }

  generateTelegramToken(): Observable<TelegramLinkToken> {
    return this.http.post<TelegramLinkToken>(`${this.apiUrl}/telegram-link/token`, {});
  }

  getTelegramStatus(): Observable<TelegramLinkStatus> {
    return this.http.get<TelegramLinkStatus>(`${this.apiUrl}/telegram-link/status`);
  }

  revokeTelegramLink(): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/telegram-link`);
  }

  getAdvisorCredits(from?: string, to?: string, status?: string): Observable<CreditRequest[]> {
    let params = new HttpParams();
    if (from) params = params.set('from', from);
    if (to) params = params.set('to', to);
    if (status) params = params.set('status', status);
    return this.http.get<CreditRequest[]>(`${this.apiUrl}/advisor/credits`, { params });
  }

  getAdvisorStats(from?: string, to?: string): Observable<AdvisorDashboardStats> {
    let params = new HttpParams();
    if (from) params = params.set('from', from);
    if (to) params = params.set('to', to);
    return this.http.get<AdvisorDashboardStats>(`${this.apiUrl}/advisor/dashboard/stats`, { params });
  }

  acceptCredit(reference: string, reason: string): Observable<CreditRequest> {
    return this.http.post<CreditRequest>(`${this.apiUrl}/advisor/credits/${reference}/accept`, { reason });
  }

  rejectCredit(reference: string, reason: string): Observable<CreditRequest> {
    return this.http.post<CreditRequest>(`${this.apiUrl}/advisor/credits/${reference}/reject`, { reason });
  }
}
