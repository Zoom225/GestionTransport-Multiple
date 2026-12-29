import { TestBed } from '@angular/core/testing';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { afterEach, expect, it, vi } from 'vitest';
import { of, throwError } from 'rxjs';
import { LocationDetailsComponent, pointTrajetForm } from './location-details.component';
import { modeDestination } from '../models/geographie.model';
import { TrajetLocalisationEditorComponent } from './trajet-localisation-editor.component';
import { RendezVousComponent } from './rendez-vous.component';
import { TrajetsApiService } from '../../core/api/trajets-api.service';
import { CatalogueLieuxService } from '../../core/api/catalogue-lieux.service';
import { LieuReel, repereAgence, carteDuLieu, lieuxDe, rechercherLieux } from '../models/lieux-rendez-vous';
import source from '../../../../../src/main/resources/geographie/lieux-rendez-vous.json';

const lieuxRendezVous: readonly LieuReel[] = source;
const mockCatalogue = {
  provide: CatalogueLieuxService,
  useValue: { charger: () => undefined, lieux: () => lieuxRendezVous, indisponible: () => false },
};

afterEach(() => TestBed.resetTestingModule());

it('charge au moins trois lieux distincts par destination et utilise les communes pour Abidjan', () => {
  const destinations = new Set(lieuxRendezVous.map((lieu) => lieu.destination));
  expect(destinations.size).toBe(39);
  expect(new Set(lieuxRendezVous.map((lieu) => lieu.id)).size).toBe(lieuxRendezVous.length);
  for (const destination of destinations) {
    expect(lieuxDe(lieuxRendezVous, destination)).toHaveLength(['COCODY', 'YAMOUSSOUKRO'].includes(destination) ? 4 : 3);
  }
  expect(lieuxDe(lieuxRendezVous, 'ABIDJAN')).toEqual([]);
  expect(lieuxDe(lieuxRendezVous, 'ABIDJAN', 'COCODY')).toEqual(lieuxDe(lieuxRendezVous, 'COCODY'));
  expect(lieuxDe(lieuxRendezVous, 'BOUAKE', 'COCODY')).toEqual(lieuxDe(lieuxRendezVous, 'BOUAKE'));
});

it('recherche par nom, quartier, commune et type sans distinguer accents et casse', () => {
  const lieux = lieuxDe(lieuxRendezVous, 'ABIDJAN', 'COCODY');
  const trouve = rechercherLieux(lieux, 'RIVIÉRA cocody centre abidjan', '');
  expect(trouve.map((lieu) => lieu.nom)).toEqual(['Abidjan Mall']);
  expect(rechercherLieux(lieux, 'RIVIÉRA cocody centre abidjan', 'Angré')).toEqual([]);
  expect(rechercherLieux(lieux, 'CAP SUD', '')).toEqual([]);
});

it('associe un lien cartographique au nom et à la zone du lieu dans la destination', () => {
  const [lieu] = lieuxDe(lieuxRendezVous, 'MARCORY');
  const point = { lieu: lieu.nom, zone: lieu.zone, communePrecision: 'MARCORY' };
  expect(carteDuLieu(lieuxRendezVous, 'ABIDJAN', point)).toBe(lieu.source);
  expect(carteDuLieu(lieuxRendezVous, 'ABIDJAN', { ...point, communePrecision: 'COCODY' })).toBeUndefined();
  expect(carteDuLieu(lieuxRendezVous, 'ABIDJAN', { ...point, zone: 'Autre zone' })).toBeUndefined();
  expect(carteDuLieu(lieuxRendezVous, 'MARCORY', { ...point, lieu: 'Saisie personnelle' })).toBeUndefined();
});

it('efface les précisions devenues incompatibles au changement de commune secondaire', () => {
  const depart = pointTrajetForm();
  const arrivee = pointTrajetForm();
  depart.setValue({communePrecision:'ADJAME',zone:'Niangon',lieu:'Lieu du test',instructions:'Ancienne indication'});
  arrivee.controls.lieu.setValue('Dépose conservée');
  TestBed.configureTestingModule({ providers: [mockCatalogue] });
  const component = TestBed.runInInjectionContext(() => new LocationDetailsComponent());
  component.group = depart;
  component.changerCommune();
  expect(depart.controls.communePrecision.value).toBe('ADJAME');
  expect(depart.controls.zone.value).toBe('');
  expect(depart.controls.lieu.value).toBe('');
  expect(depart.controls.instructions.value).toBe('');
  expect(arrivee.controls.lieu.value).toBe('Dépose conservée');
});

it('sépare Abidjan générique, ses communes et les destinations nationales via les métadonnées API', () => {
  expect(modeDestination({ code: 'ABIDJAN', libelle: 'Abidjan', groupe: 'ABIDJAN' })).toBe(
    'INTERURBAIN',
  );
  expect(modeDestination({ code: 'YOPOUGON', libelle: 'Yopougon', groupe: 'ABIDJAN' })).toBe(
    'DISTRICT_ABIDJAN',
  );
  expect(
    modeDestination({ code: 'BOUAKE', libelle: 'Bouaké', typeDeplacement: 'INTERURBAIN' }),
  ).toBe('INTERURBAIN');
});

it('valide les lieux obligatoires et les longueurs sans imposer de quartier fictif', () => {
  const form = pointTrajetForm();
  expect(form.invalid).toBe(true);
  form.controls.lieu.setValue('Gare du test');
  expect(form.valid).toBe(true);
  form.controls.zone.setValue('a'.repeat(121));
  expect(form.invalid).toBe(true);
  form.controls.zone.reset();
  form.controls.instructions.setValue('a'.repeat(501));
  expect(form.invalid).toBe(true);
});

it('refuse HTML, contrôle et lieu blanc dans les nouveaux champs', () => {
  const form = pointTrajetForm();
  for (const lieu of ['   ', '<script>alert(1)</script>', 'ligne\nseconde']) {
    form.controls.lieu.setValue(lieu);
    expect(form.invalid).toBe(true);
  }
});

it('préremplit les précisions autorisées et préserve un trajet ancien tant que la modification reste désactivée', async () => {
  const points = {
    typeDeplacement: 'INTERURBAIN',
    depart: {
      communePrecision: 'ADJAME',
      zone: 'Secteur gare',
      lieu: 'Gare fictive A',
      instructions: '',
    },
    arrivee: { communePrecision: null, zone: 'Commerce', lieu: 'Gare fictive B', instructions: '' },
  };
  await TestBed.configureTestingModule({
    imports: [TrajetLocalisationEditorComponent],
    providers: [
      mockCatalogue,
      provideNoopAnimations(),
      {
        provide: TrajetsApiService,
        useValue: { getVilles: () => of([]), getRendezVous: () => of(points) },
      },
    ],
  }).compileComponents();
  const fixture = TestBed.createComponent(TrajetLocalisationEditorComponent);
  fixture.componentRef.setInput('trajet', {
    id: 1,
    villeDepart: 'ABIDJAN',
    villeArrivee: 'BOUAKE',
  });
  fixture.detectChanges();
  const editor = fixture.componentInstance;
  expect(editor.modification()).toBeNull();
  editor.actif.set(true);
  fixture.detectChanges();
  expect(fixture.nativeElement.textContent).toContain('Gare fictive B');
  expect(fixture.nativeElement.querySelector('input[formcontrolname=lieu]')).toBeNull();
  editor.form.controls.arrivee.controls.instructions.setValue('Devant la gare');
  expect(editor.modification()?.geographie.arrivee.instructions).toBe('Devant la gare');
  expect(editor.modification()?.geographie.depart.communePrecision).toBe('ADJAME');
  expect(editor.modification()?.geographie.arrivee.lieu).toBe('Gare fictive B');
});

it('affiche les anciens rendez-vous absents sans inventer d’adresse', async () => {
  await TestBed.configureTestingModule({
    imports: [RendezVousComponent],
    providers: [
      mockCatalogue,
      {
        provide: TrajetsApiService,
        useValue: {
          getRendezVous: () => of({ typeDeplacement: null, depart: null, arrivee: null }),
        },
      },
    ],
  }).compileComponents();
  const fixture = TestBed.createComponent(RendezVousComponent);
  fixture.componentRef.setInput('trajetId', 1);
  fixture.componentInstance.charger();
  fixture.detectChanges();
  expect(fixture.nativeElement.textContent).toContain('Lieu de rendez-vous non renseigné');
});

it('traite le refus de confidentialité retourné par l’API', async () => {
  const api = { getRendezVous: vi.fn(() => throwError(() => ({ status: 403 }))) };
  await TestBed.configureTestingModule({
    imports: [RendezVousComponent],
    providers: [mockCatalogue, { provide: TrajetsApiService, useValue: api }],
  }).compileComponents();
  const fixture = TestBed.createComponent(RendezVousComponent);
  fixture.componentRef.setInput('trajetId', 1);
  fixture.componentInstance.charger();
  fixture.detectChanges();
  expect(fixture.componentInstance.points()).toBeNull();
  expect(fixture.nativeElement.textContent).toContain('voyageurs confirmés');
});

it('propose les repères des cinq agences et conserve le bon lieu dans chaque sens', () => {
  for (const ville of ['Abidjan', 'Bouaké', 'Yamoussoukro', 'Korhogo', 'San-Pédro']) {
    expect(repereAgence(lieuxRendezVous, 'Agence Mobilité ' + ville)?.ville).toBe(ville);
  }
  expect(repereAgence(lieuxRendezVous, 'Autre agence')).toBeUndefined();
  const depart = lieuxDe(lieuxRendezVous, 'ABIDJAN', 'COCODY');
  const arrivee = lieuxDe(lieuxRendezVous, 'YAMOUSSOUKRO');
  expect(rechercherLieux(depart, 'boulevard des martyrs', '')[0].nom).toBe('Mairie de Cocody');
  expect(rechercherLieux(arrivee, 'cathedrale', '')[0].nom).toBe('Cathédrale Saint-Augustin');
  expect(rechercherLieux(arrivee, 'mairie de cocody', '')).toEqual([]);
});

it('bloque la saisie libre si le catalogue échoue et conserve les instructions', async () => {
  const catalogue = { charger: vi.fn(), lieux: () => [], indisponible: () => true };
  await TestBed.configureTestingModule({
    imports: [LocationDetailsComponent],
    providers: [provideNoopAnimations(), { provide: CatalogueLieuxService, useValue: catalogue }],
  }).compileComponents();
  const fixture = TestBed.createComponent(LocationDetailsComponent);
  const group = pointTrajetForm();
  fixture.componentRef.setInput('group', group);
  fixture.componentRef.setInput('destination', 'BOUAKE');
  fixture.detectChanges();
  const root = fixture.nativeElement;
  expect(root.querySelector('input')).toBeNull();
  expect(root.querySelector('textarea[formcontrolname=instructions]')).toBeTruthy();
  expect(group.invalid).toBe(true);
  root.querySelector('button').click();
  expect(catalogue.charger).toHaveBeenCalledTimes(2);
});
