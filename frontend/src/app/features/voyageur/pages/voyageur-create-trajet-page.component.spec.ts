import { CatalogueLieuxService } from '../../../core/api/catalogue-lieux.service';
import catalogue from '../../../../../../src/main/resources/geographie/lieux-rendez-vous.json';
import { TestBed } from '@angular/core/testing';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { ActivatedRoute } from '@angular/router';
import { provideRouter, Router } from '@angular/router';
import { of, Subject, throwError } from 'rxjs';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { TrajetsApiService } from '../../../core/api/trajets-api.service';
import { VoyageursApiService } from '../../../core/api/voyageurs-api.service';
import { ReservationsApiService } from '../../../core/api/reservations-api.service';
import { AgencesApiService } from '../../../core/api/agences-api.service';
import { VehiculesApiService } from '../../../core/api/vehicules-api.service';
import { VoyageurSessionService } from '../../../core/auth/voyageur-session.service';
import { TrajetResponse } from '../../../shared/models/trajet.model';
import { VoyageurResponse } from '../../../shared/models/voyageur.model';
import { AgenceResponse, VehiculeResponse } from '../../../shared/models/agence-vehicule.model';
import { VoyageurCreateTrajetPage } from './voyageur-create-trajet-page.component';

const formatDate = (date: Date): string => {
  const year = date.getFullYear();
  const month = `${date.getMonth() + 1}`.padStart(2, '0');
  const day = `${date.getDate()}`.padStart(2, '0');
  return `${year}-${month}-${day}`;
};

describe('VoyageurCreateTrajetPage', () => {
  const voyageur: VoyageurResponse = {
    id: 1,
    matricule: 'S10001',
    nom: 'Bernard',
    prenom: 'Tom',
    email: 'tom.bernard@email.com',
    typeVoyageur: 'AGENCE',
    agenceId: 1,
    agenceNom: 'Agence Lyon',
    peutProposerTrajet: true,
    solde: 0
  };

  const agences: AgenceResponse[] = [
    {
      id: 1,
      nom: 'Agence Lyon',
      adresse: 'Lyon',
      heureOuverture: '08:00',
      heureFermeture: '22:00',
      dureeTrajetMinutes: 90,
      dureeEntreTrajetMinutes: 15,
      anneeCivile: 2026
    }
  ];

  const vehicules: VehiculeResponse[] = [
    { id: 10, nom: 'Vehicule A', agenceId: 1, agenceNom: 'Agence Lyon', disponible: true }
  ];

  const createdTrajet: TrajetResponse = {
    id: 99,
    vehiculeId: 10,
    vehiculeNom: 'Vehicule A',
    agenceNom: 'Agence Lyon',
    organisateurId: 1,
    organisateurNom: 'Tom Bernard',
    date: '2026-05-10',
    heureDebut: '09:00',
    heureFin: '10:30',
    typeTrajet: 'PRIVE',
    statut: 'PLANIFIE',
    nbPassagersActuels: 1,
    prixParPassager: 15,
    dateConversionPublic: null
  };

  let agencesApiMock: { getAll: ReturnType<typeof vi.fn> };
  let vehiculesApiMock: { getByAgence: ReturnType<typeof vi.fn> };
  let trajetsApiMock: { getVilles: ReturnType<typeof vi.fn>; create: ReturnType<typeof vi.fn> };
  let reservationsApiMock: { createPrivateInvites: ReturnType<typeof vi.fn> };
  let voyageurSessionMock: {
    isAuthenticated: ReturnType<typeof vi.fn>;
    voyageur: ReturnType<typeof vi.fn>;
  };
  let activatedRouteMock: { snapshot: { queryParamMap: { get: ReturnType<typeof vi.fn> } } };

  beforeEach(async () => {
    agencesApiMock = {
      getAll: vi.fn().mockReturnValue(of(agences))
    };
    vehiculesApiMock = {
      getByAgence: vi.fn().mockReturnValue(of(vehicules))
    };
    trajetsApiMock = {
      getVilles: vi.fn().mockReturnValue(of([{code:'YOPOUGON',libelle:'Yopougon'},{code:'PLATEAU',libelle:'Plateau'}])),
      create: vi.fn().mockReturnValue(of(createdTrajet))
    };
    reservationsApiMock = {
      createPrivateInvites: vi.fn().mockReturnValue(of([]))
    };
    voyageurSessionMock = {
      isAuthenticated: vi.fn().mockReturnValue(true),
      voyageur: vi.fn().mockReturnValue(voyageur)
    };
    activatedRouteMock = {
      snapshot: {
        queryParamMap: {
          get: vi.fn().mockReturnValue(null)
        }
      }
    };

    await TestBed.configureTestingModule({
      imports: [VoyageurCreateTrajetPage],
      providers: [
        provideRouter([]),
        { provide: CatalogueLieuxService, useValue: {
          charger: vi.fn(), lieux: () => catalogue, indisponible: () => false,
        } },
        provideNoopAnimations(),
        { provide: AgencesApiService, useValue: agencesApiMock },
        { provide: VehiculesApiService, useValue: vehiculesApiMock },
        { provide: TrajetsApiService, useValue: trajetsApiMock },
        { provide: VoyageursApiService, useValue: {getAll: vi.fn().mockReturnValue(of([]))} },
        { provide: ReservationsApiService, useValue: reservationsApiMock },
        { provide: VoyageurSessionService, useValue: voyageurSessionMock },
        { provide: ActivatedRoute, useValue: activatedRouteMock }
      ]
    }).compileComponents();
  });

  it('affiche le récapitulatif uniquement avec deux lieux sélectionnés', () => {
    const fixture = TestBed.createComponent(VoyageurCreateTrajetPage);
    const page = fixture.componentInstance;
    const recap = () => {
      fixture.changeDetectorRef.markForCheck();
      fixture.detectChanges();
      return fixture.nativeElement.querySelector('.recap');
    };
    expect(recap()).toBeNull();
    page.form.patchValue({ villeDepart: 'YOPOUGON', villeArrivee: 'PLATEAU' });
    const [depart, arrivee] = ['YOPOUGON', 'PLATEAU'].map(code => catalogue.find(p => p.destination === code)!);
    page.geographie.controls.depart.patchValue({ zone: depart.zone, lieu: depart.nom });
    expect(recap()).toBeNull();
    page.geographie.controls.arrivee.patchValue({ zone: arrivee.zone, lieu: arrivee.nom });
    expect(recap().textContent).toContain(depart.nom);
    expect(recap().textContent).toContain(arrivee.nom);
    expect(recap().querySelectorAll('svg')).toHaveLength(2);
    page.geographie.controls.arrivee.controls.lieu.reset();
    expect(recap()).toBeNull();
  });

  afterEach(() => {
    vi.restoreAllMocks();
    TestBed.resetTestingModule();
  });

  it('suit le départ, réinitialise la voiture et conserve le choix sans agence locale', () => {
    voyageurSessionMock.voyageur.mockReturnValue({ ...voyageur, typeVoyageur: 'GLOBAL' });
    agencesApiMock.getAll.mockReturnValue(of(['Abidjan', 'Bouaké', 'Yamoussoukro', 'San-Pédro', 'Korhogo']
      .map((ville, i) => ({...agences[0], id: i + 1, nom: 'Agence Mobilité ' + ville}))));
    trajetsApiMock.getVilles.mockReturnValue(of([{code:'COCODY', libelle:'Cocody', groupe:'ABIDJAN'}]));
    const page = TestBed.createComponent(VoyageurCreateTrajetPage).componentInstance;
    const form = page.form.controls;
    form.villeDepart.setValue('BOUAKE');
    expect(form.agenceId.value).toBe(2);
    expect(form.vehiculeId.value).toBeNull();
    form.villeDepart.setValue('SAN_PEDRO');
    expect(form.agenceId.value).toBe(4);
    form.villeDepart.setValue('MAN');
    expect(form.agenceId.value).toBe(4);
    form.villeDepart.setValue('COCODY');
    expect(form.agenceId.value).toBe(1);
    form.villeArrivee.setValue('YAMOUSSOUKRO');
    page.inverserPoints();
    expect(form.agenceId.value).toBe(3);
    form.villeDepart.setValue('KORHOGO');
    expect(form.agenceId.value).toBe(5);
  });

  it('respecte le rattachement AGENCE même en cas de départ ailleurs', () => {
    agencesApiMock.getAll.mockReturnValue(of([...agences, {...agences[0], id: 2, nom:'Agence Mobilité Bouaké'}]));
    const page = TestBed.createComponent(VoyageurCreateTrajetPage).componentInstance;
    page.form.controls.villeDepart.setValue('BOUAKE');
    expect(page.form.controls.agenceId.value).toBe(1);
    expect(vehiculesApiMock.getByAgence).not.toHaveBeenCalledWith(2);
  });

  it('initialise cette agence, le vehicule et la date minimale pour un voyageur AGENCE', () => {
    const fixture = TestBed.createComponent(VoyageurCreateTrajetPage);
    const component = fixture.componentInstance;
    component.form.patchValue({villeDepart:'YOPOUGON',villeArrivee:'PLATEAU'});

    expect(component.isAgenceVoyageur()).toBe(true);
    expect(component.form.controls.agenceId.disabled).toBe(true);
    expect(component.form.getRawValue().agenceId).toBe(1);
    expect(component.form.controls.agenceId.value).toBe(1);
    expect(component.form.controls.vehiculeId.value).toBe(10);
    expect(component.form.controls.date.value).toBe(component.todayDate());
    expect(vehiculesApiMock.getByAgence).toHaveBeenCalledWith(1);
  });

  it('préselectionne le type PRIVE si le query param type=PRIVE est fourni', () => {
    activatedRouteMock.snapshot.queryParamMap.get.mockReturnValue('PRIVE');
    const fixture = TestBed.createComponent(VoyageurCreateTrajetPage);
    const component = fixture.componentInstance;
    component.form.patchValue({villeDepart:'YOPOUGON',villeArrivee:'PLATEAU'});

    expect(component.form.controls.typeTrajet.value).toBe('PRIVE');
  });

  it('demande un choix explicite parmi plusieurs véhicules disponibles de cette agence', () => {
    vehiculesApiMock.getByAgence.mockReturnValue(of([
      ...vehicules, {...vehicules[0], id:11}, {...vehicules[0], id:12, disponible:false},
      {...vehicules[0], id:13, agenceId:2}
    ]));
    const component = TestBed.createComponent(VoyageurCreateTrajetPage).componentInstance;
    expect(component.vehicules().map(v=>v.id)).toEqual([10,11]);
    expect(component.form.controls.vehiculeId.enabled).toBe(true);
    expect(component.form.controls.vehiculeId.value).toBeNull();
  });

  it('garde le choix désactivé lorsqu’aucun véhicule n’est disponible', () => {
    vehiculesApiMock.getByAgence.mockReturnValue(of([{...vehicules[0], disponible:false}]));
    const component = TestBed.createComponent(VoyageurCreateTrajetPage).componentInstance;
    expect(component.vehicules()).toEqual([]);
    expect(component.form.controls.vehiculeId.disabled).toBe(true);
    expect(component.loadingVehicules()).toBe(false);
  });

  it('annule le chargement précédent quand cette agence change', () => {
    const first = new Subject<VehiculeResponse[]>();
    const second = new Subject<VehiculeResponse[]>();
    vehiculesApiMock.getByAgence.mockReturnValueOnce(first).mockReturnValueOnce(second);
    const component = TestBed.createComponent(VoyageurCreateTrajetPage).componentInstance;
    expect(component.loadingVehicules()).toBe(true);
    component.form.controls.agenceId.setValue(2);
    component.onAgenceChange(2);
    first.next(vehicules);
    expect(component.vehicules()).toEqual([]);
    expect(component.form.controls.vehiculeId.disabled).toBe(true);
    second.next([{...vehicules[0], id:20, agenceId:2}]);
    expect(component.form.controls.vehiculeId.value).toBe(20);
    expect(component.loadingVehicules()).toBe(false);
  });

  it('permet de recharger les véhicules après une erreur réseau', () => {
    vehiculesApiMock.getByAgence.mockReturnValueOnce(throwError(()=>({status:0}))).mockReturnValueOnce(of(vehicules));
    const component = TestBed.createComponent(VoyageurCreateTrajetPage).componentInstance;
    expect(component.vehicleError()).not.toBe('');
    expect(component.form.controls.vehiculeId.disabled).toBe(true);
    component.onAgenceChange(1);
    expect(component.vehicleError()).toBe('');
    expect(component.form.controls.vehiculeId.value).toBe(10);
  });

  it('refuse un départ et une destination identiques', () => {
    const fixture = TestBed.createComponent(VoyageurCreateTrajetPage);
    const component = fixture.componentInstance;
    component.form.patchValue({villeDepart:'YOPOUGON',villeArrivee:'YOPOUGON',date:component.todayDate(),heureDebut:'10:00'});
    component.geographie.controls.depart.patchValue({zone: 'Zone test', lieu: 'Rendez-vous du test'});
    component.geographie.controls.arrivee.patchValue({zone: 'Zone test', lieu: 'Dépose du test'});
    component.submit();
    expect(trajetsApiMock.create).not.toHaveBeenCalled();
    expect(component.form.hasError('sameCity')).toBe(true);
  });

  it('affiche immédiatement la règle et revalide le formulaire après correction', () => {
    const fixture = TestBed.createComponent(VoyageurCreateTrajetPage);
    const component = fixture.componentInstance;
    component.form.patchValue({villeDepart:'YOPOUGON',villeArrivee:'YOPOUGON'});
    fixture.detectChanges();
    expect(component.form.hasError('sameCity')).toBe(true);
    expect(fixture.nativeElement.querySelector('[role=alert]')?.textContent).toContain('ne peuvent pas être identiques');
    expect(fixture.nativeElement.querySelector('button[type=submit]').disabled).toBe(true);
    component.form.controls.villeArrivee.setValue('PLATEAU');
    fixture.detectChanges();
    expect(component.form.hasError('sameCity')).toBe(false);
    expect(fixture.nativeElement.querySelector('[role=alert]')).toBeNull();
  });

  it('réserve le consentement au mode privé et l’efface en repassant au public', () => {
    const fixture = TestBed.createComponent(VoyageurCreateTrajetPage);
    const controls = fixture.componentInstance.form.controls;
    const caseConsentement = () => fixture.nativeElement.querySelector(
      'mat-checkbox[formControlName="publicationAutomatiqueAutorisee"] input',
    );
    controls.typeTrajet.setValue('PUBLIC');
    fixture.detectChanges();
    expect(caseConsentement()).toBeNull();
    controls.typeTrajet.setValue('PRIVE');
    fixture.detectChanges();
    expect(caseConsentement().checked).toBe(false);
    expect(fixture.nativeElement.textContent).toContain('24 h');
    expect(fixture.nativeElement.textContent).toContain('10 000 FCFA');
    expect(fixture.nativeElement.textContent).toContain('2 500 FCFA');
    expect(controls.consentementFinancier.invalid).toBe(true);
    expect(fixture.nativeElement.textContent).toContain('7 jours');
    caseConsentement().click();
    expect(controls.publicationAutomatiqueAutorisee.value).toBe(true);
    expect(controls.consentementFinancier.invalid).toBe(true);
    fixture.nativeElement.querySelector('mat-checkbox[formControlName="consentementFinancier"] input').click();
    expect(controls.consentementFinancier.valid).toBe(true);
    controls.typeTrajet.setValue('PUBLIC');
    fixture.detectChanges();
    expect(caseConsentement()).toBeNull();
    expect(fixture.nativeElement.textContent).not.toContain('10 000 FCFA');
    expect(controls.consentementFinancier.value).toBe(false);
    expect(controls.consentementFinancier.valid).toBe(true);
    controls.typeTrajet.setValue('PRIVE');
    fixture.detectChanges();
    expect(caseConsentement().checked).toBe(false);
  });

  it('crée un trajet privé et ajoute les passagers invités', () => {
    const router = TestBed.inject(Router);
    const navigateSpy = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    vi.useFakeTimers();
    const fixture = TestBed.createComponent(VoyageurCreateTrajetPage);
    const component = fixture.componentInstance;
    component.form.patchValue({villeDepart:'YOPOUGON',villeArrivee:'PLATEAU'});

    component.form.patchValue({
      date: component.todayDate(),
      heureDebut: '09:00',
      typeTrajet: 'PRIVE',
      passager1: 'g1002',
      passager2: 'l10001'
    });

    component.geographie.controls.depart.patchValue({zone: 'Zone test', lieu: 'Rendez-vous du test'});
    component.geographie.controls.arrivee.patchValue({zone: 'Zone test', lieu: 'Dépose du test'});
    component.submit();

    expect(trajetsApiMock.create).not.toHaveBeenCalled();
    component.form.controls.consentementFinancier.setValue(true);
    component.submit();
    expect(trajetsApiMock.create).toHaveBeenCalledWith({
      consentementFinancier: true,
      geographie: {typeDeplacement: 'DISTRICT_ABIDJAN',
        depart: {communePrecision: null, zone: 'Zone test', lieu: 'Rendez-vous du test', instructions: ''},
        arrivee: {communePrecision: null, zone: 'Zone test', lieu: 'Dépose du test', instructions: ''}},
      vehiculeId: 10,
      trajetDate: `${component.todayDate()}T09:00:00`,
      trajetType: 'PRIVE',
      villeDepart:'YOPOUGON', villeArrivee:'PLATEAU', publicationAutomatiqueAutorisee:false,
    });
    expect(reservationsApiMock.createPrivateInvites).toHaveBeenCalledWith({
      trajetId: 99,
      inviteeMatricules: ['G1002', 'L10001']
    });
    expect(component.message()).toContain('Les invitations sont en attente de paiement');
    vi.runAllTimers();
    expect(navigateSpy).toHaveBeenCalledWith('/voyageur/reservations');
    vi.useRealTimers();
  });

  it('refuse une création si le compte ne peut pas proposer de trajet', () => {
    voyageurSessionMock.voyageur.mockReturnValue({...voyageur,peutProposerTrajet:false});
    const fixture = TestBed.createComponent(VoyageurCreateTrajetPage);
    const component = fixture.componentInstance;
    component.form.patchValue({villeDepart:'YOPOUGON',villeArrivee:'PLATEAU',date:component.todayDate(),heureDebut:'10:00'});
    component.geographie.controls.depart.patchValue({zone: 'Zone test', lieu: 'Rendez-vous du test'});
    component.geographie.controls.arrivee.patchValue({zone: 'Zone test', lieu: 'Dépose du test'});
    component.submit();
    expect(trajetsApiMock.create).not.toHaveBeenCalled();
    expect(component.errorMessage()).toContain("n'est pas autorisé");
  });

  it('affiche une erreur métier sans code HTTP technique', () => {
    trajetsApiMock.create.mockReturnValue(
      throwError(() => ({
        status: 400,
        error: {
          status: 400,
          message: 'Vous avez une restriction active et ne pouvez pas créer de trajet.'
        }
      }))
    );
    const fixture = TestBed.createComponent(VoyageurCreateTrajetPage);
    const component = fixture.componentInstance;
    component.form.patchValue({villeDepart:'YOPOUGON',villeArrivee:'PLATEAU'});

    component.form.patchValue({
      date: component.todayDate(),
      heureDebut: '09:00',
      typeTrajet: 'PUBLIC'
    });

    component.geographie.controls.depart.patchValue({zone: 'Zone test', lieu: 'Rendez-vous du test'});
    component.geographie.controls.arrivee.patchValue({zone: 'Zone test', lieu: 'Dépose du test'});
    component.submit();

    expect(component.errorMessage()).toContain('Vous avez une restriction active');
    expect(component.errorMessage()).not.toContain('code 400');
    expect(component.errorMessage()).not.toContain('Erreur :');
  });
  it('réinitialise les points incompatibles au changement de mode en conservant la date', () => {
    const component = TestBed.createComponent(VoyageurCreateTrajetPage).componentInstance;
    component.villes.set([{code:'YOPOUGON',libelle:'Yopougon',groupe:'ABIDJAN'}, {code:'BOUAKE',libelle:'Bouaké',groupe:'AUTRES'}]);
    component.form.patchValue({villeDepart:'YOPOUGON',villeArrivee:'YOPOUGON',date:'2027-01-20'});
    component.geographie.controls.depart.patchValue({zone:'Niangon',lieu:'Carrefour du test'});
    component.changerMode('INTERURBAIN');
    expect(component.form.controls.villeDepart.value).toBe('');
    expect(component.form.controls.villeArrivee.value).toBe('');
    expect(component.geographie.controls.depart.controls.lieu.value).toBe('');
    expect(component.form.controls.date.value).toBe('2027-01-20');
    expect(component.villesDuMode().map(v=>v.code)).toEqual(['BOUAKE']);
  });

  it('inverse toutes les précisions avec les destinations', () => {
    const component = TestBed.createComponent(VoyageurCreateTrajetPage).componentInstance;
    component.changerMode('INTERURBAIN');
    component.form.patchValue({villeDepart:'ABIDJAN',villeArrivee:'BOUAKE'});
    const depart={communePrecision:'ADJAME',zone:'Secteur gare',lieu:'Gare fictive A',instructions:'Entrée A'};
    const arrivee={communePrecision:'',zone:'Commerce',lieu:'Gare fictive B',instructions:'Entrée B'};
    component.geographie.controls.depart.setValue(depart);
    component.geographie.controls.arrivee.setValue(arrivee);
    component.inverserPoints();
    expect(component.form.controls.villeDepart.value).toBe('BOUAKE');
    expect(component.form.controls.villeArrivee.value).toBe('ABIDJAN');
    expect(component.geographie.controls.depart.getRawValue()).toEqual(arrivee);
    expect(component.geographie.controls.arrivee.getRawValue()).toEqual(depart);
    expect(component.mode()).toBe('INTERURBAIN');
  });

  it('refuse une création dont un lieu exact manque', () => {
    const component = TestBed.createComponent(VoyageurCreateTrajetPage).componentInstance;
    component.form.patchValue({villeDepart:'YOPOUGON',villeArrivee:'PLATEAU',heureDebut:'10:00'});
    component.geographie.controls.depart.controls.lieu.setValue('Départ fictif');
    component.submit();
    expect(trajetsApiMock.create).not.toHaveBeenCalled();
    expect(component.geographie.controls.arrivee.controls.lieu.hasError('required')).toBe(true);
  });
});
