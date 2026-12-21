import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { SanctionResponse, VoyageurRequest, VoyageurResponse } from '../../shared/models/voyageur.model';
import { apiUrl } from './api-url';

export interface AccesVip { vip: boolean; agenceIds: number[] }

@Injectable({ providedIn: 'root' })
export class VoyageursApiService {
  getRestrictions(id: number): Observable<import('../../shared/models/voyageur.model').RestrictionResponse[]> {
    return this.http.get<import('../../shared/models/voyageur.model').RestrictionResponse[]>(apiUrl(`/voyageurs/${id}/restrictions`));
  }
  constructor(private readonly http: HttpClient) {}

  consulterZonesVip(id: number) {
    return this.http.get<AccesVip>(apiUrl('/admin/voyageurs/' + id + '/zones-vip'));
  }

  attribuerZonesVip(id: number, acces: AccesVip) {
    return this.http.put<AccesVip>(apiUrl('/admin/voyageurs/' + id + '/zones-vip'), acces);
  }

  getAll(): Observable<VoyageurResponse[]> {
    return this.http.get<VoyageurResponse[]>(apiUrl('/voyageurs'));
  }

  getById(id: number): Observable<VoyageurResponse> {
    return this.http.get<VoyageurResponse>(apiUrl(`/voyageurs/${id}`));
  }

  getCurrent(): Observable<VoyageurResponse> {
    return this.http.get<VoyageurResponse>(apiUrl('/voyageurs/me'));
  }

  getSanctions(): Observable<SanctionResponse[]> {
    return this.http.get<SanctionResponse[]>(apiUrl('/voyageurs/me/sanctions'));
  }

  getByMatricule(matricule: string): Observable<VoyageurResponse> {
    return this.http.get<VoyageurResponse>(apiUrl(`/voyageurs/matricule/${matricule}`));
  }

  hasRestriction(id: number): Observable<boolean> {
    return this.http.get<boolean>(apiUrl(`/voyageurs/${id}/restriction`));
  }

  hasBalance(id: number): Observable<boolean> {
    return this.http.get<boolean>(apiUrl(`/voyageurs/${id}/balance`));
  }

  create(payload: VoyageurRequest): Observable<VoyageurResponse> {
    return this.http.post<VoyageurResponse>(apiUrl('/voyageurs'), payload);
  }

  update(id: number, payload: VoyageurRequest): Observable<VoyageurResponse> {
    return this.http.put<VoyageurResponse>(apiUrl(`/voyageurs/${id}`), payload);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(apiUrl(`/voyageurs/${id}`));
  }
}
