import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { provideRouter } from '@angular/router';
import { AdminComptesPage } from './admin-comptes.page';
import { Compte, ComptesApiService } from '../../../core/api/comptes-api.service';

describe('Gestion des comptes', () => {
  const client: Compte = { id: 1, nom: 'Test', identifiant: 'G1234', agence: 'Cocody',
    type: 'voyageurs', statut: 'ACTIF', modifiable: true };
  const admin: Compte = { ...client, type: 'administrateurs', identifiant: 'admin@example.org', modifiable: false };
  const changerStatut = vi.fn();

  beforeEach(() => {
    changerStatut.mockReset();
    TestBed.configureTestingModule({ imports: [AdminComptesPage], providers: [
      provideRouter([]), { provide: ComptesApiService, useValue: { consulter: () => of([client, admin]), changerStatut } },
    ] });
  });

  it('distingue deux comptes de même id et protège la ligne en lecture seule', () => {
    const fixture = TestBed.createComponent(AdminComptesPage);
    fixture.detectChanges();
    const page = fixture.componentInstance;
    expect(fixture.nativeElement.querySelectorAll('article button')).toHaveLength(1);
    page.confirmer(admin);
    expect(changerStatut).not.toHaveBeenCalled();
    changerStatut.mockReturnValue(of({ ...client, statut: 'DESACTIVE' }));
    page.confirmer(client);
    expect(changerStatut).toHaveBeenCalledWith(client, 'DESACTIVE');
    expect(page.comptes()[1].statut).toBe('ACTIF');
    page.filtre.set('DESACTIVE');
    expect(page.visibles().map(c => c.identifiant)).toEqual(['G1234']);
  });

  it('conserve le statut si le serveur refuse la modification', () => {
    const page = TestBed.createComponent(AdminComptesPage).componentInstance;
    changerStatut.mockReturnValue(throwError(() => ({ status: 403 })));
    page.confirmer(client);
    expect(page.erreur()).toBeTruthy();
    expect(page.envoi()).toBe(false);
    expect(page.comptes()[0].statut).toBe('ACTIF');
  });
});
