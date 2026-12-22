import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { LanguageService } from '../../core/i18n/language.service';
import { StatutsTransport } from './statuts-transport.service';

describe('StatutsTransport', () => {
  let statuts: StatutsTransport;
  let langue: LanguageService;

  beforeEach(() => {
    TestBed.configureTestingModule({});
    statuts = TestBed.inject(StatutsTransport);
    langue = TestBed.inject(LanguageService);
  });

  afterEach(() => TestBed.resetTestingModule());

  it('suit la langue sans recréer le service', () => {
    for (const locale of ['fr', 'en'] as const) {
      langue.setLocale(locale);
      expect(statuts.typeLabel('PRIVE')).toBe(langue.t('voyageur.create.private'));
      expect(statuts.typeLabel('PUBLIC')).toBe(langue.t('voyageur.create.public'));
      expect(statuts.reservationStatusLabel('EXPIREE')).toBe(langue.t('ui.expired'));
      expect(statuts.paymentStatusLabel('REMBOURSE')).toBe(langue.t('common.paymentRefunded'));
      expect(statuts.paymentStatusLabel(undefined)).toBe(langue.t('common.none'));
    }
  });

  it('conserve les différences de présentation des annulations', () => {
    expect(statuts.paymentBadgeClass('ANNULE', 'admin')).toBe('ds-badge-neutral');
    expect(statuts.paymentBadgeClass('ANNULE', 'voyageur')).toBe('ds-badge-danger');
    expect(statuts.paymentBadgeClass(undefined, 'voyageur')).toBe('ds-badge-neutral');
  });

  it('distingue les demandes confirmées, en attente et expirées', () => {
    expect(statuts.reservationBadgeClass('CONFIRMEE')).toBe('ds-badge-success');
    expect(statuts.reservationBadgeClass('EN_ATTENTE')).toBe('ds-badge-warning');
    expect(statuts.reservationBadgeClass('EXPIREE')).toBe('ds-badge-danger');
  });
});
