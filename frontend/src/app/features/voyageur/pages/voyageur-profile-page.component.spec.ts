/// <reference types="vite/client" />
import { computed, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ReservationsApiService } from '../../../core/api/reservations-api.service';
import { TrajetsApiService } from '../../../core/api/trajets-api.service';
import { VoyageursApiService } from '../../../core/api/voyageurs-api.service';
import { VoyageurSessionService } from '../../../core/auth/voyageur-session.service';
import { SanctionResponse, VoyageurResponse } from '../../../shared/models/voyageur.model';
import { VoyageurProfilePage } from './voyageur-profile-page.component';

describe('Participation dans le profil voyageur', () => {
  const paiement = vi.fn();
  const etat = signal<VoyageurResponse>({
    id: 1, matricule: 'V1001', nom: 'Martin', prenom: 'Lou', email: '',
    typeVoyageur: 'GLOBAL', agenceId: null, agenceNom: null, solde: 10000, peutProposerTrajet: true,
  });
  let historique: SanctionResponse[];

  beforeEach(async () => {
    paiement.mockReset();
    etat.update((profil) => ({
      ...profil,
      participation: {
        peutParticiper: false, peutCreerTrajet: false, peutRejoindreTrajet: false,
        suspensionActive: true, soldeDu: 10000, detteBloquante: true, code: 'VOYAGEUR_SUSPENDU',
        debutSuspension: '2026-03-27T12:00:00Z', finSuspension: '2026-04-03T12:00:00Z',
        message: 'Votre compte est suspendu.', motifRestriction: 'Trajet privé incomplet',
      },
    }));
    historique = [{
      id: 2, trajetId: 10, motif: 'Trajet privé incomplet', debut: '2026-03-27T12:00:00Z',
      fin: '2026-04-03T12:00:00Z', montant: 10000, payee: false, active: true,
    }];
    TestBed.configureTestingModule({
      imports: [VoyageurProfilePage],
      providers: [
        provideRouter([]),
        { provide: VoyageurSessionService, useValue: {
          voyageurId: () => 1, token: () => null,
          participation: computed(() => etat().participation),
          setVoyageur: (profil: VoyageurResponse) => etat.set(profil),
        } },
        { provide: VoyageursApiService, useValue: {
          getCurrent: () => of(etat()), getSanctions: () => of(historique),
        } },
        { provide: ReservationsApiService, useValue: { getByVoyageur: () => of([]) } },
        { provide: TrajetsApiService, useValue: { getByOrganisateur: () => of([]), payerSanction: paiement } },
      ],
    });
  });

  it('présente le complément avec son échéance et permet le règlement', () => {
    historique = [{ ...historique[0], debut: null, fin: null, active: false, montant: 5000,
      motif: 'Complément du trajet privé', echeanceComplement: '2027-01-21T09:30:00Z' }];
    paiement.mockReturnValue(of(undefined));
    const fixture = TestBed.createComponent(VoyageurProfilePage);
    fixture.detectChanges();
    const page: HTMLElement = fixture.nativeElement;
    expect(page.textContent).toContain('21/01/2027 09:30:00');
    expect(page.textContent).toContain('Trajet nº 10');
    Array.from(page.querySelectorAll('button')).find(b => b.textContent.includes('Payer le complément'))!.click();
    expect(paiement).toHaveBeenCalledExactlyOnceWith(10);
  });

  it('actualise le solde et conserve le blocage après règlement, puis réaffiche la création au retour des droits', () => {
    paiement.mockImplementation(() => {
      historique = historique.map((sanction) => ({ ...sanction, payee: true }));
      etat.update((profil) => ({
        ...profil, solde: 0, participation: {
          ...profil.participation!, soldeDu: 0, detteBloquante: false,
          message: 'Votre suspension reste toutefois active.',
        },
      }));
      return of(undefined);
    });
    const fixture = TestBed.createComponent(VoyageurProfilePage);
    fixture.detectChanges();
    const page: HTMLElement = fixture.nativeElement;
    const reglement = [...page.querySelectorAll('button')].find((b) =>
      b.textContent?.includes('Enregistrer le règlement interne'),
    )!;
    expect(page.textContent).toContain('FCFA');
    expect(page.textContent).not.toContain('100.00');
    expect(page.textContent).toContain('Trajet privé incomplet');
    expect(page.querySelector('a[href="/voyageur/trajets/new"]')).toBeNull();
    reglement.click();
    fixture.detectChanges();
    expect(paiement).toHaveBeenCalledExactlyOnceWith(10);
    expect(page.textContent).toContain('Votre suspension reste toutefois active.');
    expect(page.textContent).toContain('Règlement interne enregistré.');
    expect(page.textContent).not.toContain('Enregistrer le règlement interne');
    expect(page.querySelector('a[href="/voyageur/trajets/new"]')).toBeNull();

    etat.update((profil) => ({
      ...profil, participation: {
        ...profil.participation!, code: null, suspensionActive: false,
        peutParticiper: true, peutCreerTrajet: true, peutRejoindreTrajet: true,
        message: 'Vous pouvez à nouveau créer et rejoindre des trajets.',
      },
    }));
    fixture.detectChanges();
    expect(page.querySelector('a[href="/voyageur/trajets/new"]')).not.toBeNull();
  });

  it('affiche le refus métier et laisse le règlement disponible pour une nouvelle tentative', () => {
    paiement.mockReturnValue(throwError(() => ({ error: { message: 'Le solde doit être régularisé.' } })));
    const fixture = TestBed.createComponent(VoyageurProfilePage);
    fixture.detectChanges();
    fixture.componentInstance.payerSanction(historique[0]);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Le solde doit être régularisé.');
    expect(fixture.componentInstance.reglementEnCours()).toBeNull();
    expect(fixture.componentInstance.sanctions()[0].payee).toBe(false);
  });
});
