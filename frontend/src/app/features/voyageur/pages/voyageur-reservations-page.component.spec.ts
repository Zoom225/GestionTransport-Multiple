import { TestBed } from '@angular/core/testing';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { provideRouter } from '@angular/router';
import { of, Subject, throwError } from 'rxjs';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { TrajetsApiService } from '../../../core/api/trajets-api.service';
import { PaiementsApiService } from '../../../core/api/paiements-api.service';
import { ReservationsApiService } from '../../../core/api/reservations-api.service';
import { VoyageurSessionService } from '../../../core/auth/voyageur-session.service';
import { ReservationResponse } from '../../../shared/models/reservation.model';
import { TrajetResponse } from '../../../shared/models/trajet.model';
import { VoyageurReservationsPage } from './voyageur-reservations-page.component';

describe('VoyageurReservationsPage', () => {
  const farFuture = '2099-05-20';
  const paidReservation: ReservationResponse = {
    id: 21, trajetId: 7, trajetDateTime: farFuture + 'T09:00:00', voyageurId: 1,
    voyageurNom: 'Alex Démo', villeDepartLibelle: 'Yamoussoukro', villeArriveeLibelle: 'Bouaké',
    statut: 'CONFIRMEE', paiement: { id: 42, montant: 2500, statut: 'PAYE', datePaiement: '2099-05-02T09:00:00' }
  };
  const organizedTrajets: TrajetResponse[] = [
    {
      id: 1,
      vehiculeId: 1,
      vehiculeNom: 'Vehicule A',
      agenceNom: 'Lyon',
      organisateurId: 1,
      organisateurNom: 'Tom Bernard',
      date: farFuture,
      heureDebut: '09:00:00',
      heureFin: '10:30:00',
      typeTrajet: 'PUBLIC',
      statut: 'PLANIFIE',
      nbPassagersActuels: 2,
      prixParPassager: 15,
      dateConversionPublic: null
    },
    {
      id: 2,
      vehiculeId: 1,
      vehiculeNom: 'Vehicule A',
      agenceNom: 'Lyon',
      organisateurId: 1,
      organisateurNom: 'Tom Bernard',
      date: farFuture,
      heureDebut: '11:00:00',
      heureFin: '12:30:00',
      typeTrajet: 'PRIVE',
      statut: 'PLANIFIE',
      nbPassagersActuels: 1,
      prixParPassager: 15,
      dateConversionPublic: null
    }
  ];

  let trajetsApiMock: {
    getByOrganisateur: ReturnType<typeof vi.fn>;
    update: ReturnType<typeof vi.fn>;
    cancel: ReturnType<typeof vi.fn>;
  };
  let reservationsApiMock: {
    attendreAlerte: ReturnType<typeof vi.fn>;
    getByVoyageur: ReturnType<typeof vi.fn>;
    getByTrajet: ReturnType<typeof vi.fn>;
    create: ReturnType<typeof vi.fn>;
    createPrivateInvites: ReturnType<typeof vi.fn>;
    cancel: ReturnType<typeof vi.fn>;
  };

  beforeEach(async () => {
    trajetsApiMock = {
      getByOrganisateur: vi.fn().mockReturnValue(of(organizedTrajets)),
      update: vi.fn().mockImplementation((id: number, payload: Partial<TrajetResponse>) =>
        of({ ...organizedTrajets.find((m) => m.id === id)!, ...payload } as TrajetResponse)
      ),
      cancel: vi.fn().mockReturnValue(of(void 0))
    };

    reservationsApiMock = {
      attendreAlerte: vi.fn(),
      getByVoyageur: vi.fn().mockReturnValue(of([])),
      getByTrajet: vi.fn().mockReturnValue(of([])),
      create: vi.fn().mockReturnValue(of({ id: 1 })),
      createPrivateInvites: vi.fn().mockReturnValue(of([])),
      cancel: vi.fn().mockReturnValue(of(void 0))
    };

    await TestBed.configureTestingModule({
      imports: [VoyageurReservationsPage],
      providers: [
        provideRouter([]),
        provideNoopAnimations(),
        { provide: TrajetsApiService, useValue: trajetsApiMock },
        { provide: ReservationsApiService, useValue: reservationsApiMock },
        { provide: PaiementsApiService, useValue: { pay: vi.fn() } },
        { provide: VoyageurSessionService, useValue: { token: vi.fn().mockReturnValue(null), voyageurId: vi.fn().mockReturnValue(1), participation: () => undefined } }
      ]
    }).compileComponents();
  });

  it('affiche la cloche, marque la notification lue et arrête le flux en quittant la page', () => {
    const notifications = new Subject();
    reservationsApiMock.attendreAlerte.mockReturnValue(notifications);
    vi.mocked(TestBed.inject(VoyageurSessionService).token).mockReturnValue('session');
    const fixture = TestBed.createComponent(VoyageurReservationsPage);
    fixture.detectChanges();
    notifications.next({ curseur: 'a', statut: 'CONFIRMEE', trajetId: 7 });
    fixture.detectChanges();
    expect(fixture.componentInstance.nonLues()).toBe(1);
    fixture.nativeElement.querySelector('[aria-controls="notifications"]').click();
    fixture.detectChanges();
    expect(fixture.componentInstance.nonLues()).toBe(0);
    expect(fixture.nativeElement.querySelector('#notifications').textContent).toContain('#7');
    fixture.destroy();
    expect(notifications.observed).toBe(false);
  });

  afterEach(() => {
    vi.restoreAllMocks();
    TestBed.resetTestingModule();
  });

  it('n expose que les trajets PRIVE dans la gestion des passagers', () => {
    const fixture = TestBed.createComponent(VoyageurReservationsPage);
    const component = fixture.componentInstance;

    expect(component.organisedTrajets()).toHaveLength(2);
    expect(component.managedTrajets()).toHaveLength(1);
    expect(component.managedTrajets()[0].id).toBe(2);
  });

  it('bloque la selection d un trajet PUBLIC dans la gestion des passagers', () => {
    const fixture = TestBed.createComponent(VoyageurReservationsPage);
    const component = fixture.componentInstance;

    component.onManagedTrajetChange(1);

    expect(component.managedTrajetId()).toBeNull();
    expect(component.errorMessage()).toContain('réservée aux trajets PRIVÉS');
    expect(reservationsApiMock.getByTrajet).not.toHaveBeenCalled();
  });

  it('modifie un trajet PRIVÉ organisé', () => {
    const fixture = TestBed.createComponent(VoyageurReservationsPage);
    const component = fixture.componentInstance;

    component.onManagedTrajetChange(2);
    component.managedTrajetForm.patchValue({ date: '2026-05-22', heureDebut: '13:30', typeTrajet: 'PRIVE' });
    component.updateManagedTrajet();

    expect(trajetsApiMock.update).toHaveBeenCalledWith(
      2,
      expect.objectContaining({
        vehiculeId: 1,
        organisateurId: 1,
        date: '2026-05-22',
        heureDebut: '13:30',
        typeTrajet: 'PRIVE'
      })
    );
    expect(component.message()).toContain('Trajet mis à jour');
  });

  it('supprime (annule) un trajet PRIVÉ organisé', () => {
    const fixture = TestBed.createComponent(VoyageurReservationsPage);
    const component = fixture.componentInstance;

    component.onManagedTrajetChange(2);
    component.requestDeleteManagedTrajet();
    component.deleteManagedTrajet();

    expect(trajetsApiMock.cancel).toHaveBeenCalledWith(2, 1);
    expect(component.managedTrajetId()).toBeNull();
    expect(trajetsApiMock.getByOrganisateur).toHaveBeenCalled();
  });

  it('ne contacte pas API pour annuler un trajet deja parti', () => {
    const fixture = TestBed.createComponent(VoyageurReservationsPage);
    const component = fixture.componentInstance;

    const trajetPasse = { ...organizedTrajets[1], date: '2000-01-01' };
    expect(component.peutAnnulerTrajet(trajetPasse)).toBe(false);
  });

  it('autorise annulation pour le chauffeur affecte distinct de organisateur', () => {
    const fixture = TestBed.createComponent(VoyageurReservationsPage);
    const component = fixture.componentInstance;

    const trajetChauffeur = { ...organizedTrajets[1], organisateurId: 9, chauffeurId: 1 };
    expect(component.peutAnnulerTrajet(trajetChauffeur)).toBe(true);

    const trajetTiers = { ...organizedTrajets[1], organisateurId: 9, chauffeurId: 8 };
    expect(component.peutAnnulerTrajet(trajetTiers)).toBe(false);
  });

  it('demande confirmation, puis affiche le remboursement confirmé par la liste actualisée', () => {
    const refunded: ReservationResponse = {
      ...paidReservation, statut: 'ANNULEE', paiement: { ...paidReservation.paiement!, statut: 'REMBOURSE' }
    };
    const refresh = new Subject<ReservationResponse[]>();
    reservationsApiMock.getByVoyageur.mockReturnValueOnce(of([paidReservation])).mockReturnValueOnce(refresh);
    const fixture = TestBed.createComponent(VoyageurReservationsPage);
    const component = fixture.componentInstance;

    component.cancel(paidReservation);
    component.requestCancellation(paidReservation);
    expect(reservationsApiMock.cancel).not.toHaveBeenCalled();

    component.cancel(paidReservation);
    expect(reservationsApiMock.cancel).toHaveBeenCalledExactlyOnceWith(21);
    expect(reservationsApiMock.getByVoyageur).toHaveBeenCalledTimes(2);
    expect(component.message()).not.toContain('remboursé');

    refresh.next([refunded]);
    refresh.complete();
    fixture.detectChanges();

    const card = Array.from(fixture.nativeElement.querySelectorAll('mat-card') as NodeListOf<HTMLElement>)
      .find((element) => element.querySelector('mat-card-title')?.textContent?.includes('#21'))!;
    expect(card.textContent).toContain('Yamoussoukro → Bouaké');
    expect(card.textContent).toContain('20/05/2099 09:00');
    expect(card.textContent).toContain('Annulée');
    expect(card.textContent).toContain('Remboursé');
    expect(card.textContent).toContain('Montant remboursé');
    expect(card.textContent).toMatch(/(?:2[^\d]?500\s*FCFA|FCFA\s*2[^\d]?500)/);
    expect(Array.from(card.querySelectorAll('button')).every((button) => button.disabled)).toBe(true);
    expect(component.message()).toMatch(/2[^\d]?500 FCFA.*remboursé/);
  });

  it('présente la place organisateur à payer en premier et interdit son annulation individuelle', () => {
    const pending: ReservationResponse = {
      ...paidReservation, id: 11, placeOrganisateur: true, statut: 'EN_ATTENTE',
      paiement: { ...paidReservation.paiement!, statut: 'EN_ATTENTE', datePaiement: null },
    };
    reservationsApiMock.getByVoyageur.mockReturnValueOnce(of([paidReservation, pending]));
    const paiement = vi.mocked(TestBed.inject(PaiementsApiService).pay);
    paiement.mockReturnValue(of(paidReservation.paiement!));
    const fixture = TestBed.createComponent(VoyageurReservationsPage);
    fixture.detectChanges();
    const page = fixture.componentInstance;
    const billets = fixture.nativeElement.querySelectorAll('.booking-ticket');
    expect(billets.length).toBe(2);
    expect(billets[0].querySelector('mat-card-title').textContent).toContain('#11');
    expect(billets[0].textContent).not.toContain('Le départ est atteint');
    const expiree = { ...pending, limitePaiement: '2020-01-01T10:00:00' };
    expect(page.peutPayerReservation(expiree)).toBe(false);
    page.pay(expiree);
    expect(paiement).not.toHaveBeenCalled();
    expect(page.peutAnnulerReservation(pending)).toBe(false);
    expect(page.peutPayerReservation(pending, Date.parse('2099-05-20T09:00:00Z'))).toBe(false);
    const payer = Array.from(billets[0].querySelectorAll('button') as NodeListOf<HTMLButtonElement>)
      .find(b => b.textContent?.trim() === 'Payer')!;
    expect(payer.disabled).toBe(false);
    payer.click();
    expect(paiement).toHaveBeenCalledExactlyOnceWith(11, 1);
    fixture.destroy();
  });

  it('annonce uniquement l’annulation d’une réservation sans paiement', () => {
    const pending: ReservationResponse = {
      ...paidReservation, statut: 'EN_ATTENTE',
      paiement: { ...paidReservation.paiement!, statut: 'EN_ATTENTE', datePaiement: null }
    };
    reservationsApiMock.getByVoyageur.mockReturnValueOnce(of([pending])).mockReturnValueOnce(of([
      { ...pending, statut: 'ANNULEE', paiement: { ...pending.paiement!, statut: 'ANNULE' } }
    ]));
    const component = TestBed.createComponent(VoyageurReservationsPage).componentInstance;

    component.requestCancellation(pending);
    component.cancel(pending);

    expect(component.message()).toBe('Votre réservation a été annulée avec succès.');
    expect(component.reservations()[0].paiement?.statut).toBe('ANNULE');
  });

  it('affiche l’erreur API et préserve le statut si l’annulation est refusée', () => {
    reservationsApiMock.getByVoyageur.mockReturnValue(of([paidReservation]));
    reservationsApiMock.cancel.mockReturnValue(throwError(() => ({ error: { message: 'Annulation refusée.' } })));
    const component = TestBed.createComponent(VoyageurReservationsPage).componentInstance;

    component.requestCancellation(paidReservation);
    component.cancel(paidReservation);

    expect(component.errorMessage()).toContain('Annulation refusée.');
    expect(component.message()).toBe('');
    expect(component.reservations()[0].statut).toBe('CONFIRMEE');
    expect(reservationsApiMock.getByVoyageur).toHaveBeenCalledTimes(1);
  });

  it('garde le paiement en l’état si la vérification du remboursement échoue', () => {
    reservationsApiMock.getByVoyageur.mockReturnValueOnce(of([paidReservation]))
      .mockReturnValueOnce(throwError(() => ({ error: { message: 'Historique indisponible.' } })));
    const component = TestBed.createComponent(VoyageurReservationsPage).componentInstance;

    component.requestCancellation(paidReservation);
    component.cancel(paidReservation);

    expect(component.reservations()[0].statut).toBe('ANNULEE');
    expect(component.reservations()[0].paiement?.statut).toBe('PAYE');
    expect(component.message()).not.toContain('remboursé');
    expect(component.errorMessage()).toContain('Historique indisponible.');
  });

  it('empêche toute annulation dès le départ ivoirien', () => {
    vi.spyOn(Date, 'now').mockReturnValue(Date.parse('2099-05-20T09:00:00Z'));
    const component = TestBed.createComponent(VoyageurReservationsPage).componentInstance;

    component.requestCancellation(paidReservation);
    component.cancel(paidReservation);

    expect(component.pendingCancellationId()).toBeNull();
    expect(reservationsApiMock.cancel).not.toHaveBeenCalled();
  });

  it('actualise le décompte et désactive la confirmation au départ sans nouvelle requête', () => {
    vi.useFakeTimers({ toFake: ['Date', 'setInterval', 'clearInterval'] });
    vi.setSystemTime(new Date('2099-05-20T08:59:58Z'));
    const pending: ReservationResponse = {
      ...paidReservation, statut: 'EN_ATTENTE',
      paiement: { ...paidReservation.paiement!, statut: 'EN_ATTENTE', datePaiement: null }
    };
    reservationsApiMock.getByVoyageur.mockReturnValue(of([pending]));
    const fixture = TestBed.createComponent(VoyageurReservationsPage);
    try {
      fixture.detectChanges();
      const card = Array.from(fixture.nativeElement.querySelectorAll('mat-card') as NodeListOf<HTMLElement>)
        .find((element) => element.querySelector('mat-card-title')?.textContent?.includes('#21'))!;
      const bouton = (libelle: string) => Array.from(card.querySelectorAll('button'))
        .find((element) => element.textContent?.trim() === libelle)!;
      expect(card.textContent).toContain('20/05/2099 09:00:00');
      expect(card.textContent).toContain('heure d’Abidjan');
      expect(card.textContent).toContain('00:00:02');

      bouton('Annuler').click();
      fixture.detectChanges();
      vi.advanceTimersByTime(1000);
      fixture.detectChanges();
      expect(card.textContent).toContain('00:00:01');
      expect(bouton('Confirmer').disabled).toBe(false);

      vi.advanceTimersByTime(1000);
      fixture.detectChanges();
      expect(card.textContent).toContain('Vous ne pouvez plus annuler cette réservation.');
      expect(bouton('Annuler').disabled).toBe(true);
      expect(bouton('Confirmer').disabled).toBe(true);
      fixture.componentInstance.cancel(pending);
      expect(reservationsApiMock.cancel).not.toHaveBeenCalled();
      expect(reservationsApiMock.getByVoyageur).toHaveBeenCalledTimes(1);
    } finally {
      fixture.destroy();
      vi.useRealTimers();
    }
  });
});
