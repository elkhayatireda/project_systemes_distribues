import { Routes } from '@angular/router';
import { CallbackComponent } from './components/callback.component';
import { CreditApplyComponent } from './components/credit-apply.component';
import { MyCreditsComponent } from './components/my-credits.component';
import { NotificationsComponent } from './components/notifications.component';
import { TelegramLinkComponent } from './components/telegram-link.component';
import { AdvisorDashboardComponent } from './components/advisor-dashboard.component';
import { roleGuard } from './guards/auth.guard';

export const routes: Routes = [
  { path: 'callback', component: CallbackComponent },
  { path: 'credits/apply', component: CreditApplyComponent, canActivate: [roleGuard('CLIENT')] },
  { path: 'credits/my', component: MyCreditsComponent, canActivate: [roleGuard('CLIENT')] },
  { path: 'notifications', component: NotificationsComponent, canActivate: [roleGuard('CLIENT')] },
  { path: 'telegram', component: TelegramLinkComponent, canActivate: [roleGuard('CLIENT')] },
  { path: 'advisor', component: AdvisorDashboardComponent, canActivate: [roleGuard('CONSEILLER')] },
  { path: '**', redirectTo: 'credits/my' }
];
