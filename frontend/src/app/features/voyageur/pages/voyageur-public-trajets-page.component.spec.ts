import { TestBed } from '@angular/core/testing';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { provideRouter } from '@angular/router';
import { of, Subject, throwError } from 'rxjs';
import { ReservationResponse } from '../../../shared/models/reservation.model';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { TrajetsApiService } from '../../../core/api/trajets-api.service';
import { ReservationsApiService } from '../../../core/api/reservations-api.service';
import { AgencesApiService } from '../../../core/api/agences-api.service';
import { VoyageurSessionService } from '../../../core/auth/voyageur-session.service';
import { TrajetResponse } from '../../../shared/models/trajet.model';
import { VoyageurPublicTrajetsPage } from './voyageur-public-trajets-page.component';

describe('VoyageurPublicTrajetsPage', () => {
  const farFuture = '2099-05-20';
  const trajets: TrajetResponse[] = [
    {
      id: 1,
      vehiculeId: 1,
      vehiculeNom: 'Vehicule A',
      agenceNom: 'Lyon',
      organisateurId: 1,
      organisateurNom: 'Tom Bernard',
      date: farFuture,
      heureDebut: '11:00:00',
      heureFin: '12:30:00',
      typeTrajet: 'PUBLIC',
      statut: 'PLANIFIE',
      nbPassagersActuels: 2,
      prixParPassager: 15,
      dateConversionPublic: null
    },
    {
      id: 2,
      vehiculeId: 2,
      vehiculeNom: 'Vehicule B',
      agenceNom: 'Paris',
      organisateurId: 9,
      organisateurNom: 'Emma Dubois',
      date: farFuture,
      heureDebut: '13:00:00',
      heureFin: '14:30:00',
      typeTrajet: 'PUBLIC',
      statut: 'PLANIFIE',
      nbPassagersActuels: 1,
      prixParPassager: 15,
      dateConversionPublic: null
    }
  ];

  let trajetsApiMock: {
    getVilles: ReturnType<typeof vi.fn>;
    getPublic: ReturnType<typeof vi.fn>;
    update: ReturnType<typeof vi.fn>;
    cancel: ReturnType<typeof vi.fn>;
  };
  const reservation: ReservationResponse = {
    id: 10, trajetId: 2, trajetDateTime: farFuture + 'T13:00:00',
    voyageurId: 1, voyageurNom: 'Voyageur connecté', statut: 'EN_ATTENTE',
    paiement: { id: 20, montant: 2500, statut: 'EN_ATTENTE', datePaiement: null },
  };
  let reservationsApiMock: {
    create: ReturnType<typeof vi.fn>;
    getByVoyageur: ReturnType<typeof vi.fn>;
  };

  beforeEach(async () => {
    trajetsApiMock = {
      getVilles: vi.fn().mockReturnValue(of([])),
      getPublic: vi.fn().mockReturnValue(of(trajets)),
      update: vi.fn().mockImplementation((id: number, payload: Partial<TrajetResponse>) =>
        of({ ...trajets.find((m) => m.id === id)!, ...payload } as TrajetResponse)
      ),
      cancel: vi.fn().mockReturnValue(of(void 0))
    };

    reservationsApiMock = {
      create: vi.fn().mockReturnValue(of(reservation)),
      getByVoyageur: vi.fn().mockReturnValue(of([]))
    };

    await TestBed.configureTestingModule({
      imports: [VoyageurPublicTrajetsPage],
      providers: [
        provideRouter([]),
        provideNoopAnimations(),
        { provide: TrajetsApiService, useValue: trajetsApiMock },
        { provide: AgencesApiService, useValue: { getAll: vi.fn().mockReturnValue(of([{ id: 1, nom: 'Lyon' }, { id: 2, nom: 'Paris' }])) } },
        { provide: ReservationsApiService, useValue: reservationsApiMock },
        { provide: VoyageurSessionService, useValue: { voyageurId: vi.fn().mockReturnValue(1), participation: () => undefined } }
      ]
    }).compileComponents();
  });

  afterEach(() => {
    vi.restoreAllMocks();
    TestBed.resetTestingModule();
  });

  it('identifie correctement les trajets de l’organisateur connecté', () => {
    const fixture = TestBed.createComponent(VoyageurPublicTrajetsPage);
    const component = fixture.componentInstance;

    expect(component.isOrganizer(trajets[0])).toBe(true);
    expect(component.isOrganizer(trajets[1])).toBe(false);
  });

  it('affiche les trajets de l utilisateur en premier dans la liste filtree', () => {
    const fixture = TestBed.createComponent(VoyageurPublicTrajetsPage);
    const component = fixture.componentInstance;

    const ordered = component.filteredTrajets();

    expect(ordered[0].id).toBe(1);
    expect(component.isOrganizer(ordered[0])).toBe(true);
  });

  it('affiche le badge Mon trajet pour le trajet organisé par le voyageur connecté', () => {
    const fixture = TestBed.createComponent(VoyageurPublicTrajetsPage);
    fixture.detectChanges();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Mon trajet');
  });

  it('met à jour un trajet organisé depuis la liste publique', () => {
    const fixture = TestBed.createComponent(VoyageurPublicTrajetsPage);
    const component = fixture.componentInstance;

    component.startEdit(trajets[0]);
    component.editForm.patchValue({ date: '2099-05-22', heureDebut: '10:30', typeTrajet: 'PRIVE' });
    component.saveEdit(trajets[0]);

    expect(trajetsApiMock.update).toHaveBeenCalledWith(
      1,
      expect.objectContaining({
        vehiculeId: 1,
        organisateurId: 1,
        date: '2099-05-22',
        heureDebut: '10:30',
        typeTrajet: 'PRIVE'
      })
    );
  });

  it('supprime (annule) un trajet organisé depuis la liste publique', () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    const fixture = TestBed.createComponent(VoyageurPublicTrajetsPage);
    const component = fixture.componentInstance;

    component.cancelOwnTrajet(trajets[0]);

    expect(trajetsApiMock.cancel).toHaveBeenCalledWith(1, 1);
  });

  it('autorise annulation pour le chauffeur affecte et refuse un tiers', () => {
    const component = TestBed.createComponent(VoyageurPublicTrajetsPage).componentInstance;
    expect(component.canCancel({ ...trajets[1], chauffeurId: 1 })).toBe(true);
    expect(component.canCancel({ ...trajets[1], chauffeurId: 8 })).toBe(false);
  });

  it('ne contacte pas API pour annuler un trajet deja parti', () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    const component = TestBed.createComponent(VoyageurPublicTrajetsPage).componentInstance;
    component.cancelOwnTrajet({ ...trajets[0], date: '2000-01-01' });
    expect(trajetsApiMock.cancel).not.toHaveBeenCalled();
  });

  it('affiche le bouton annuler pour le chauffeur distinct de organisateur', () => {
    trajetsApiMock.getPublic.mockReturnValue(of([{ ...trajets[1], chauffeurId: 1 }]));
    const fixture = TestBed.createComponent(VoyageurPublicTrajetsPage);
    fixture.detectChanges();
    const bouton = fixture.nativeElement.querySelector('button[aria-label="Annuler le trajet #2"]') as HTMLButtonElement;
    expect(bouton).not.toBeNull();
    expect(bouton.disabled).toBe(false);
  });

  it('affiche un message clair après une demande de participation', () => {
    const fixture = TestBed.createComponent(VoyageurPublicTrajetsPage);
    const component = fixture.componentInstance;

    component.joinTrajet(trajets[1]);

    expect(component.message()).toContain("Votre place ne sera confirmée qu'après paiement");
  });

  it('reconnaît la demande en attente au chargement et propose le paiement sans doublon', () => {
    reservationsApiMock.getByVoyageur.mockReturnValue(of([reservation]));
    const fixture = TestBed.createComponent(VoyageurPublicTrajetsPage);
    fixture.detectChanges();
    expect(reservationsApiMock.getByVoyageur).toHaveBeenCalledWith(1);
    const card = fixture.nativeElement.querySelector('[data-trajet-id="2"]') as HTMLElement;
    const join = card.querySelector('button') as HTMLButtonElement;
    expect(join.disabled).toBe(true);
    expect(join.textContent).toContain('Paiement en attente');
    const payment = card.querySelector('a') as HTMLAnchorElement;
    expect(payment.textContent).toContain('Payer ma place');
    expect(payment.getAttribute('href')).toBe('/voyageur/reservations');
    fixture.componentInstance.joinTrajet(trajets[1]);
    expect(reservationsApiMock.create).not.toHaveBeenCalled();
  });

  it('affiche la place confirmée et son accès même quand le trajet est complet', () => {
    reservationsApiMock.getByVoyageur.mockReturnValue(of([{ ...reservation, statut: 'CONFIRMEE' }]));
    trajetsApiMock.getPublic.mockReturnValue(of([{ ...trajets[1], statut: 'COMPLET', placesRestantes: 0 }]));
    const fixture = TestBed.createComponent(VoyageurPublicTrajetsPage);
    fixture.detectChanges();
    const card = fixture.nativeElement.querySelector('[data-trajet-id="2"]') as HTMLElement;
    expect(card.querySelector('a')?.textContent).toContain('Voir ma réservation');
    fixture.componentInstance.joinTrajet(trajets[1]);
    expect(reservationsApiMock.create).not.toHaveBeenCalled();
  });

  it('retient la première demande réussie et ne crée pas une seconde réservation', () => {
    const component = TestBed.createComponent(VoyageurPublicTrajetsPage).componentInstance;
    component.joinTrajet(trajets[1]);
    component.joinTrajet(trajets[1]);
    expect(reservationsApiMock.create).toHaveBeenCalledTimes(1);
    expect(reservationsApiMock.create).toHaveBeenCalledWith({ trajetId: 2, voyageurId: 1, requesterId: 1 });
    expect(component.reservationActive(trajets[1])?.id).toBe(10);
    expect(component.canJoin(trajets[1])).toBe(false);
  });

  it('empêche le double clic pendant la réponse du serveur', () => {
    const response = new Subject<ReservationResponse>();
    reservationsApiMock.create.mockReturnValue(response);
    const component = TestBed.createComponent(VoyageurPublicTrajetsPage).componentInstance;
    component.joinTrajet(trajets[1]);
    component.joinTrajet(trajets[1]);
    expect(reservationsApiMock.create).toHaveBeenCalledTimes(1);
    expect(component.canJoin(trajets[1])).toBe(false);
    response.next(reservation);
    response.complete();
    expect(component.joiningTrajetId()).toBeNull();
  });

  it.each(['ANNULEE', 'EXPIREE'] as const)('autorise une nouvelle demande après une réservation %s', statut => {
    reservationsApiMock.getByVoyageur.mockReturnValue(of([{ ...reservation, statut }]));
    const component = TestBed.createComponent(VoyageurPublicTrajetsPage).componentInstance;
    expect(component.canJoin(trajets[1])).toBe(true);
    component.joinTrajet(trajets[1]);
    expect(reservationsApiMock.create).toHaveBeenCalledTimes(1);
  });

  it('permet de renouveler une demande dont le délai est dépassé avant le passage du scheduler', () => {
    reservationsApiMock.getByVoyageur.mockReturnValue(of([{ ...reservation, limitePaiement: '2000-01-01T10:00:00' }]));
    const component = TestBed.createComponent(VoyageurPublicTrajetsPage).componentInstance;
    expect(component.canJoin(trajets[1])).toBe(true);
    component.joinTrajet(trajets[1]);
    expect(reservationsApiMock.create).toHaveBeenCalledTimes(1);
  });

  it('attend de connaître les réservations avant de permettre une nouvelle demande', () => {
    const reservations = new Subject<ReservationResponse[]>();
    reservationsApiMock.getByVoyageur.mockReturnValue(reservations);
    const component = TestBed.createComponent(VoyageurPublicTrajetsPage).componentInstance;
    component.joinTrajet(trajets[1]);
    expect(reservationsApiMock.create).not.toHaveBeenCalled();
    reservations.next([]);
    reservations.complete();
    expect(component.canJoin(trajets[1])).toBe(true);
  });

  it('reconnaît une demande créée dans un autre onglet après un refus du serveur', () => {
    reservationsApiMock.getByVoyageur.mockReturnValueOnce(of([])).mockReturnValue(of([reservation]));
    reservationsApiMock.create.mockReturnValue(throwError(() => ({
      status: 400, error: { message: 'Ce voyageur est déjà inscrit à ce trajet.' },
    })));
    const component = TestBed.createComponent(VoyageurPublicTrajetsPage).componentInstance;
    component.joinTrajet(trajets[1]);
    expect(component.reservationActive(trajets[1])?.id).toBe(10);
    expect(component.errorMessage()).toBe('');
    expect(component.message()).toContain('Une réservation existe déjà');
    expect(component.canJoin(trajets[1])).toBe(false);
  });

  it('conserve un véritable refus métier et permet une nouvelle tentative après correction', () => {
    reservationsApiMock.create.mockReturnValueOnce(throwError(() => ({
      status: 400, error: { message: 'Le trajet est déjà complet.' },
    }))).mockReturnValue(of(reservation));
    const component = TestBed.createComponent(VoyageurPublicTrajetsPage).componentInstance;
    component.joinTrajet(trajets[1]);
    expect(component.errorMessage()).toBe('Le trajet est déjà complet.');
    expect(component.reservationActive(trajets[1])).toBeUndefined();
    component.joinTrajet(trajets[1]);
    expect(reservationsApiMock.create).toHaveBeenCalledTimes(2);
    expect(component.reservationActive(trajets[1])?.id).toBe(10);
  });

});
