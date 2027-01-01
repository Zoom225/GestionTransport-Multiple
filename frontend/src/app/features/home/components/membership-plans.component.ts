import { Component, inject } from '@angular/core';
import { LanguageService } from '../../../core/i18n/language.service';
import type { TranslationKey } from '../../../core/i18n/translation.types';

@Component({
  selector: 'app-membership-plans',
  standalone: true,
  templateUrl: './membership-plans.component.html',
  styleUrl: './membership-plans.component.scss',
})
export class MembershipPlansComponent {
  readonly language = inject(LanguageService);
  // Tarifs informatifs d’inscription auprès du responsable, distincts des billets.
  readonly plans: ReadonlyArray<{
    code: string; price: number; days: number;
    description: TranslationKey; access: TranslationKey; badge: TranslationKey;
  }> = [
    { code: 'LIBRE', price: 1000, days: 5, description: 'membership.libreDescription', access: 'membership.libreAccess', badge: 'membership.libreBadge' },
    { code: 'AGENCE', price: 5000, days: 14, description: 'membership.agencyDescription', access: 'membership.agencyAccess', badge: 'membership.agencyBadge' },
    { code: 'GLOBAL', price: 10000, days: 21, description: 'membership.globalDescription', access: 'membership.globalAccess', badge: 'membership.globalBadge' },
  ];

  formatPrice(price: number): string {
    return new Intl.NumberFormat(this.language.locale() === 'fr' ? 'fr-CI' : 'en', {
      maximumFractionDigits: 0,
    }).format(price);
  }
}
