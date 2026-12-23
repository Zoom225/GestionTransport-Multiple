import { StatutsTransport } from '../../../shared/utils/statuts-transport.service';
import { CommonModule } from '@angular/common';
import { IvoireDatePipe } from '../../../core/i18n/ivoire-date.pipe';
import { Component, computed, inject, signal } from '@angular/core';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';
import { PaiementsApiService } from '../../../core/api/paiements-api.service';
import { VoyageurSessionService } from '../../../core/auth/voyageur-session.service';
import { LanguageService } from '../../../core/i18n/language.service';
import { PaiementResponse } from '../../../shared/models/reservation.model';
import { extractApiErrorMessage } from '../../../shared/utils/api-error.util';

@Component({
  selector: 'app-voyageur-payments-page',
  standalone: true,
  imports: [CommonModule, IvoireDatePipe, RouterLink, MatProgressSpinnerModule],
  styleUrl: './voyageur-payments-page.component.scss',
  templateUrl: './voyageur-payments-page.component.html',
})
export class VoyageurPaymentsPage {
  private readonly paiementsApi = inject(PaiementsApiService);
  private readonly voyageurSession = inject(VoyageurSessionService);
  readonly language = inject(LanguageService);
  readonly statuts = inject(StatutsTransport);

  readonly loading = signal(false);
  readonly errorMessage = signal('');
  readonly payments = signal<PaiementResponse[]>([]);
  readonly voyageurId = computed(() => this.voyageurSession.voyageurId());
  readonly totalPaid = computed(() =>
    this.payments()
      .filter((payment) => payment.statut === 'PAYE')
      .reduce((sum, payment) => sum + payment.montant, 0),
  );
  readonly pendingCount = computed(
    () => this.payments().filter((payment) => payment.statut === 'EN_ATTENTE').length,
  );
  readonly refundedCount = computed(
    () => this.payments().filter((payment) => payment.statut === 'REMBOURSE').length,
  );

  constructor() {
    this.loadPayments();
  }

  // Charge l’historique des paiements du voyageur.
  loadPayments(): void {
    const voyageurId = this.voyageurId();
    if (!voyageurId) {
      this.errorMessage.set(this.language.t('voyageur.payments.noVoyageur'));
      return;
    }

    this.loading.set(true);
    this.paiementsApi.getByVoyageur(voyageurId).subscribe({
      next: (payments) => {
        this.payments.set(payments);
        this.loading.set(false);
      },
      error: (error) => {
        this.loading.set(false);
        this.errorMessage.set(
          extractApiErrorMessage(error, this.language.t('voyageur.payments.error'), (key) =>
            this.language.t(key),
          ),
        );
      },
    });
  }

  payBadgeClass(statut: string): string {
    switch (statut) {
      case 'PAYE':
        return 'pay-badge pay-badge-paye';
      case 'EN_ATTENTE':
        return 'pay-badge pay-badge-attente';
      case 'REMBOURSE':
        return 'pay-badge pay-badge-rembourse';
      default:
        return 'pay-badge pay-badge-default';
    }
  }
}
