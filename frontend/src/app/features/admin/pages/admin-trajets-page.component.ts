import { StatutsTransport } from '../../../shared/utils/statuts-transport.service';
import { instantIvoirien } from '../../../core/i18n/transport-localisation';
import { RendezVousComponent } from '../../../shared/components/rendez-vous.component';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatSelectModule } from '@angular/material/select';
import { IvoireDatePipe } from '../../../core/i18n/ivoire-date.pipe';
import { CommonModule } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { forkJoin } from 'rxjs';
import { TrajetsApiService } from '../../../core/api/trajets-api.service';
import { ReservationsApiService } from '../../../core/api/reservations-api.service';
import { AgencesApiService } from '../../../core/api/agences-api.service';
import { AdminSessionService } from '../../../core/auth/admin-session.service';
import { LanguageService } from '../../../core/i18n/language.service';
import { TrajetResponse } from '../../../shared/models/trajet.model';
import { ReservationResponse } from '../../../shared/models/reservation.model';
import { AgenceResponse } from '../../../shared/models/agence-vehicule.model';
import { extractApiErrorMessage } from '../../../shared/utils/api-error.util';

@Component({
  selector: 'app-admin-trajets-page',
  standalone: true,
  imports: [IvoireDatePipe, RendezVousComponent, MatFormFieldModule, MatSelectModule,
    CommonModule,
    RouterLink,
    MatCardModule,
    MatButtonModule,
    MatProgressSpinnerModule,
    ReactiveFormsModule,
  ],
  styleUrl: './admin-trajets-page.component.scss',
  templateUrl: './admin-trajets-page.component.html',
})
export class AdminTrajetsPage {
  readonly absenceSelectionnee = signal<number | null>(null);
  readonly absenceEnCours = signal(false);
  readonly motifAbsence = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.maxLength(500)],
  });

  peutDeclarerAbsence(reservation: ReservationResponse, trajet: TrajetResponse): boolean {
    return (
      trajet.statut !== 'ANNULE' &&
      reservation.statut === 'CONFIRMEE' &&
      reservation.paiement?.statut === 'PAYE' &&
      instantIvoirien(reservation.trajetDateTime).getTime() <= Date.now()
    );
  }

  // Transmet la déclaration d’absence associée à une réservation.
  declarerAbsence(reservation: ReservationResponse): void {
    if (this.motifAbsence.invalid || this.absenceEnCours()) return;
    this.absenceEnCours.set(true);
    this.errorMessage.set('');
    this.reservationsApi.declarerAbsence(reservation.id, this.motifAbsence.value).subscribe({
      next: (updated) => {
        this.selectedReservations.update((rows) =>
          rows.map((row) => (row.id === updated.id ? updated : row)),
        );
        this.absenceSelectionnee.set(null);
        this.motifAbsence.reset();
        this.absenceEnCours.set(false);
        this.message.set(
          'Déclaration enregistrée. La sanction dépend de la politique explicitement activée.',
        );
      },
      error: (error) => {
        this.absenceEnCours.set(false);
        this.errorMessage.set(
          extractApiErrorMessage(error, "La déclaration n'a pas pu être enregistrée.", (key) =>
            this.language.t(key),
          ),
        );
      },
    });
  }
  private readonly trajetsApi = inject(TrajetsApiService);
  private readonly reservationsApi = inject(ReservationsApiService);
  private readonly agencesApi = inject(AgencesApiService);
  private readonly adminSession = inject(AdminSessionService);
  readonly language = inject(LanguageService);
  readonly statuts = inject(StatutsTransport);

  readonly loading = signal(false);
  readonly message = signal('');
  readonly errorMessage = signal('');
  readonly trajets = signal<TrajetResponse[]>([]);
  readonly agences = signal<AgenceResponse[]>([]);
  readonly filtreMode = signal('');
  readonly selectedTrajetId = signal<number | null>(null);
  readonly selectedReservations = signal<ReservationResponse[]>([]);

  readonly filteredTrajets = computed(() => {
    const trajets = this.trajets().filter(t => !this.filtreMode() || t.geographie?.typeDeplacement === this.filtreMode());
    if (this.adminSession.isGlobalAdmin()) {
      return trajets;
    }
    const agenceIds = new Set(this.agences().map((agence) => agence.id));
    return trajets.filter(
      (trajet) => trajet.agenceId != null && agenceIds.has(trajet.agenceId),
    );
  });

  readonly suppressionEnCours = signal(false);

  // Le serveur vérifie aussi les anciennes réservations et les restrictions liées.
  peutSupprimer(trajet: TrajetResponse): boolean {
    return trajet.statut === 'PLANIFIE' && trajet.nbPassagersActuels === 0 &&
      (trajet.placesRestantes ?? 4) === 4 &&
      !trajet.sanctionImputeeLe && !trajet.sanctionPayeeLe &&
      instantIvoirien(trajet.date + 'T' + trajet.heureDebut).getTime() > Date.now();
  }

  supprimer(trajet: TrajetResponse): void {
    if (this.suppressionEnCours() || !this.peutSupprimer(trajet)) return;
    const parcours = (trajet.villeDepartLibelle ?? trajet.villeDepart) + ' → ' +
      (trajet.villeArriveeLibelle ?? trajet.villeArrivee);
    const details = '#' + trajet.id + ' · ' + parcours + ' · ' + trajet.date + ' ' + trajet.heureDebut;
    if (!window.confirm(this.language.t('admin.trajets.confirmDelete') + '\n' + details)) return;

    this.message.set('');
    this.errorMessage.set('');
    this.suppressionEnCours.set(true);
    this.trajetsApi.delete(trajet.id).subscribe({
      next: () => {
        this.suppressionEnCours.set(false);
        if (this.selectedTrajetId() === trajet.id) {
          this.selectedTrajetId.set(null);
          this.selectedReservations.set([]);
        }
        this.trajets.update(rows => rows.filter(row => row.id !== trajet.id));
        this.message.set(this.language.t('admin.trajets.deleteSuccess'));
      },
      error: () => {
        this.suppressionEnCours.set(false);
        this.errorMessage.set(this.language.t('admin.trajets.deleteError'));
      },
    });
  }

  constructor() {
    this.loadData();
  }

  loadData(): void {
    this.loading.set(true);
    forkJoin({
      trajets: this.trajetsApi.getAll(),
      agences: this.agencesApi.getAll(),
    }).subscribe({
      next: ({ trajets, agences }) => {
        this.trajets.set(trajets);
        this.agences.set(
          this.adminSession.isGlobalAdmin()
            ? agences
            : agences.filter((agence) => agence.id === this.adminSession.agenceId()),
        );
        this.loading.set(false);
      },
      error: (error) => {
        this.loading.set(false);
        this.errorMessage.set(
          extractApiErrorMessage(error, this.language.t('admin.trajets.loadError'), (key) =>
            this.language.t(key),
          ),
        );
      },
    });
  }

  // Affiche les voyageurs inscrits au trajet choisi.
  showReservations(trajet: TrajetResponse): void {
    if (this.selectedTrajetId() === trajet.id) {
      this.selectedTrajetId.set(null);
      this.selectedReservations.set([]);
      return;
    }

    this.selectedTrajetId.set(trajet.id);
    this.reservationsApi.getByTrajet(trajet.id).subscribe({
      next: (reservations) => this.selectedReservations.set(reservations),
      error: (error) => {
        this.errorMessage.set(
          extractApiErrorMessage(error, this.language.t('admin.trajets.reservationsError'), (key) =>
            this.language.t(key),
          ),
        );
      },
    });
  }

  // Demande le passage du trajet privé au catalogue public.
  convertToPublic(trajetId: number): void {
    this.message.set('');
    this.errorMessage.set('');

    this.trajetsApi.convertToPublic(trajetId).subscribe({
      next: () => {
        this.message.set(this.language.t('admin.trajets.convertSuccess'));
        this.loadData();
      },
      error: (error) => {
        this.errorMessage.set(
          extractApiErrorMessage(error, this.language.t('admin.trajets.convertError'), (key) =>
            this.language.t(key),
          ),
        );
      },
    });
  }

  typeBadgeClass(type: TrajetResponse['typeTrajet']): string {
    return type === 'PRIVE' ? 'ds-badge-info' : 'ds-badge-neutral';
  }

  departPasse(trajet: TrajetResponse): boolean {
    return trajet.statut !== 'ANNULE' &&
      instantIvoirien(trajet.date + 'T' + trajet.heureDebut).getTime() <= Date.now();
  }

  statusBadgeClass(statut: TrajetResponse['statut']): string {
    if (statut === 'PLANIFIE') {
      return 'ds-badge-success';
    }
    if (statut === 'COMPLET') {
      return 'ds-badge-warning';
    }
    return 'ds-badge-danger';
  }

  trajetStatusLabel(statut: TrajetResponse['statut']): string {
    if (statut === 'PLANIFIE') {
      return this.language.t('common.trajetPlanned');
    }
    if (statut === 'COMPLET') {
      return this.language.t('common.trajetFull');
    }
    return this.language.t('common.trajetCanceled');
  }
}
