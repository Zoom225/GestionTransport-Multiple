import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import {
  ReservationInviteRequest,
  ReservationRequest,
  ReservationResponse
} from '../../shared/models/reservation.model';
import { apiUrl } from './api-url';

@Injectable({ providedIn: 'root' })
export class ReservationsApiService {
  declarerAbsence(id: number, motif: string): Observable<ReservationResponse> {
    return this.http.post<ReservationResponse>(apiUrl(`/reservations/${id}/absence`), { motif });
  }
  constructor(private readonly http: HttpClient) {}

  statistiques() {
    return this.http.get<{ total: number; enAttente: number; recettes: number }>(
      apiUrl('/admin/statistiques'),
    );
  }

  create(payload: ReservationRequest): Observable<ReservationResponse> {
    return this.http.post<ReservationResponse>(apiUrl('/reservations'), payload);
  }

  createPrivateInvites(payload: ReservationInviteRequest): Observable<ReservationResponse[]> {
    return this.http.post<ReservationResponse[]>(apiUrl('/reservations/private-invites'), payload);
  }

  getById(id: number): Observable<ReservationResponse> {
    return this.http.get<ReservationResponse>(apiUrl(`/reservations/${id}`));
  }

  getByTrajet(trajetId: number): Observable<ReservationResponse[]> {
    return this.http.get<ReservationResponse[]>(apiUrl(`/reservations/trajet/${trajetId}`));
  }

  getByVoyageur(voyageurId: number): Observable<ReservationResponse[]> {
    return this.http.get<ReservationResponse[]>(apiUrl(`/reservations/voyageur/${voyageurId}`));
  }

  cancel(id: number): Observable<void> {
    return this.http.patch<void>(apiUrl(`/reservations/${id}/cancel`), {});
  }
}
