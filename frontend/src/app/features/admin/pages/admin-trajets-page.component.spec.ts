import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';
import { TrajetsApiService } from '../../../core/api/trajets-api.service';
import { ReservationsApiService } from '../../../core/api/reservations-api.service';
import { AgencesApiService } from '../../../core/api/agences-api.service';
import { AdminSessionService } from '../../../core/auth/admin-session.service';
import { TrajetResponse } from '../../../shared/models/trajet.model';
import { AdminTrajetsPage } from './admin-trajets-page.component';

const trajet = { id: 8, date: '2099-01-01', heureDebut: '09:00', statut: 'PLANIFIE',
  villeDepart: 'ABIDJAN', villeArrivee: 'BOUAKE', nbPassagersActuels: 0 } as TrajetResponse;
const supprimer = vi.fn();
let page: AdminTrajetsPage;

beforeEach(() => {
  supprimer.mockReset();
  TestBed.configureTestingModule({ providers: [
    { provide: TrajetsApiService, useValue: { getAll: () => of([trajet]), delete: supprimer } },
    { provide: ReservationsApiService, useValue: {} },
    { provide: AgencesApiService, useValue: { getAll: () => of([]) } },
    { provide: AdminSessionService, useValue: { isGlobalAdmin: () => true } },
  ] });
  page = TestBed.runInInjectionContext(() => new AdminTrajetsPage());
  vi.spyOn(window, 'confirm').mockReturnValue(true);
});

afterEach(() => { vi.restoreAllMocks(); TestBed.resetTestingModule(); });

it('distingue les départs passés et protège une place organisateur impayée', () => {
  expect(page.departPasse({ ...trajet, date: '2000-01-01' })).toBe(true);
  expect(page.departPasse({ ...trajet, date: '2000-01-01', statut: 'ANNULE' })).toBe(false);
  expect(page.peutSupprimer({ ...trajet, placesRestantes: 3 })).toBe(false);
});

it('préserve les trajets protégés ou non confirmés', () => {
  page.supprimer({ ...trajet, nbPassagersActuels: 1 });
  page.supprimer({ ...trajet, statut: 'ANNULE' });
  page.supprimer({ ...trajet, date: '2000-01-01' });
  expect(window.confirm).not.toHaveBeenCalled();
  vi.mocked(window.confirm).mockReturnValue(false);
  page.supprimer(trajet);
  expect(supprimer).not.toHaveBeenCalled();
});

it('retire la ligne et ferme les détails après succès', () => {
  supprimer.mockReturnValue(of(undefined));
  page.selectedTrajetId.set(8);
  page.supprimer(trajet);
  expect(supprimer).toHaveBeenCalledWith(8);
  expect(page.trajets()).toEqual([]);
  expect(page.selectedTrajetId()).toBeNull();
});

it('conserve la ligne après refus du serveur', () => {
  supprimer.mockReturnValue(throwError(() => new Error()));
  page.supprimer(trajet);
  expect(page.trajets()).toEqual([trajet]);
  expect(page.errorMessage()).toBeTruthy();
  expect(page.suppressionEnCours()).toBe(false);
});
