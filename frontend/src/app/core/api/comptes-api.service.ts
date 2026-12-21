import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { apiUrl } from './api-url';

export type Statut = 'ACTIF' | 'DESACTIVE' | 'EN_ATTENTE_ACTIVATION';
export interface Compte {
  id: number;
  type: 'voyageurs' | 'administrateurs';
  nom: string;
  identifiant: string;
  agence: string | null;
  statut: Statut;
  modifiable: boolean;
}

@Injectable({ providedIn: 'root' })
export class ComptesApiService {
  private readonly http = inject(HttpClient);
  private readonly url = apiUrl('/admin/comptes');

  consulter() {
    return this.http.get<Compte[]>(this.url);
  }

  changerStatut(compte: Compte, statut: Exclude<Statut, 'EN_ATTENTE_ACTIVATION'>) {
    return this.http.patch<Compte>(this.url + '/' + compte.type + '/' + compte.id, { statut });
  }
}
