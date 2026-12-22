import { Injectable, inject } from '@angular/core';
import { LanguageService } from '../../core/i18n/language.service';
import type { TranslationKey } from '../../core/i18n/translations';
import type { StatutPaiement, StatutReservation, TypeTrajet } from '../models/enums.model';

const paiements = {
  PAYE: 'common.paymentPaid',
  EN_ATTENTE: 'common.paymentPending',
  REMBOURSE: 'common.paymentRefunded',
  ANNULE: 'common.paymentCanceled',
} satisfies Record<StatutPaiement, TranslationKey>;

const reservations = {
  CONFIRMEE: 'common.reservationConfirmed',
  EN_ATTENTE: 'common.reservationPending',
  EXPIREE: 'ui.expired',
  ANNULEE: 'common.reservationCanceled',
} satisfies Record<StatutReservation, TranslationKey>;

@Injectable({ providedIn: 'root' })
export class StatutsTransport {
  private readonly language = inject(LanguageService);

  // Traduire au moment de l’affichage pour suivre les changements de langue.
  typeLabel(type: TypeTrajet): string {
    return this.language.t(type === 'PRIVE' ? 'voyageur.create.private' : 'voyageur.create.public');
  }

  reservationStatusLabel(statut: StatutReservation): string {
    return this.language.t(reservations[statut] ?? 'common.reservationCanceled');
  }

  reservationBadgeClass(statut: StatutReservation): string {
    if (statut === 'CONFIRMEE') return 'ds-badge-success';
    if (statut === 'EN_ATTENTE') return 'ds-badge-warning';
    return 'ds-badge-danger';
  }

  paymentStatusLabel(statut?: StatutPaiement): string {
    return this.language.t(statut ? paiements[statut] ?? 'common.none' : 'common.none');
  }

  // Les deux espaces distinguent différemment les paiements annulés.
  paymentBadgeClass(statut: StatutPaiement | undefined, espace: 'admin' | 'voyageur'): string {
    if (statut === 'PAYE') return 'ds-badge-success';
    if (statut === 'EN_ATTENTE') return 'ds-badge-warning';
    if (statut === 'REMBOURSE') return 'ds-badge-info';
    if (statut === 'ANNULE' && espace === 'voyageur') return 'ds-badge-danger';
    return 'ds-badge-neutral';
  }
}
