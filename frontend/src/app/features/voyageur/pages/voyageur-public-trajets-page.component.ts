import { instantIvoirien } from '../../../core/i18n/transport-localisation';
import { TrajetSearchComponent } from '../../../shared/components/trajet-search.component';
import { TrajetCardComponent } from '../../../shared/components/trajet-card.component';
import { RechercheTrajet } from '../../../shared/models/trajet.model';
import { CommonModule } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { RouterLink } from '@angular/router';
import { forkJoin, of } from 'rxjs';
import { ReservationResponse } from '../../../shared/models/reservation.model';
import { TrajetsApiService } from '../../../core/api/trajets-api.service';
import { ReservationsApiService } from '../../../core/api/reservations-api.service';
import { AgencesApiService } from '../../../core/api/agences-api.service';
import { VoyageurSessionService } from '../../../core/auth/voyageur-session.service';
import { LanguageService } from '../../../core/i18n/language.service';
import { TrajetResponse } from '../../../shared/models/trajet.model';
import { AgenceResponse } from '../../../shared/models/agence-vehicule.model';
import { extractApiErrorMessage } from '../../../shared/utils/api-error.util';

@Component({
  selector: 'app-voyageur-public-trajets-page',
  standalone: true,
  imports: [
    CommonModule,
    TrajetSearchComponent,
    TrajetCardComponent,
    ReactiveFormsModule,
    RouterLink,
    MatCardModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatProgressSpinnerModule,
  ],
  templateUrl: './voyageur-public-trajets-page.component.html',
})
export class VoyageurPublicTrajetsPage {
  private readonly trajetsApi = inject(TrajetsApiService);
  private readonly agencesApi = inject(AgencesApiService);
  private readonly reservationsApi = inject(ReservationsApiService);
  private readonly voyageurSession = inject(VoyageurSessionService);
  readonly language = inject(LanguageService);
  readonly participation = this.voyageurSession.participation;

  readonly loading = signal(false);
  readonly joiningTrajetId = signal<number | null>(null);
  readonly actionTrajetId = signal<number | null>(null);
  readonly editingTrajetId = signal<number | null>(null);
  readonly message = signal('');
  readonly errorMessage = signal('');
  readonly trajets = signal<TrajetResponse[]>([]);
  readonly reservations = signal<ReservationResponse[]>([]);
  readonly agences = signal<AgenceResponse[]>([]);
  readonly selectedAgenceId = signal<number>(0);
  readonly search = signal('');
  readonly editForm = new FormGroup({
    date: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    heureDebut: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    typeTrajet: new FormControl<'PUBLIC' | 'PRIVE'>('PUBLIC', {
      nonNullable: true,
      validators: [Validators.required],
    }),
  });

  readonly filteredTrajets = computed(() => {
    const agenceId = this.selectedAgenceId();
    const search = this.search().trim().toLowerCase();

    return this.trajets()
      .filter((trajet) => {
        const trajetsAgence = !agenceId || trajet.agenceId === agenceId;
        const haystack =
          `${trajet.vehiculeNom} ${trajet.agenceNom} ${trajet.organisateurNom} ${trajet.villeDepart} ${trajet.villeArrivee}`.toLowerCase();
        const trajetsSearch = !search || haystack.includes(search);
        return trajetsAgence && trajetsSearch;
      })
      .sort((a, b) => {
        const scoreA = this.isOrganizer(a) ? 0 : 1;
        const scoreB = this.isOrganizer(b) ? 0 : 1;
        return scoreA - scoreB;
      });
  });

  constructor() {
    this.loadData();
  }

  private filtres: RechercheTrajet = {};
  rechercher(filtres: RechercheTrajet): void {
    this.filtres = filtres;
    this.loadData();
  }

  loadData(): void {
    this.loading.set(true);
    this.message.set('');
    this.errorMessage.set('');

    const voyageurId = this.voyageurSession.voyageurId();
    forkJoin({
      reservations: voyageurId ? this.reservationsApi.getByVoyageur(voyageurId) : of([]),
      trajets: this.trajetsApi.getPublic(this.filtres),
      agences: this.agencesApi.getAll(),
    }).subscribe({
      next: ({ trajets, agences, reservations }) => {
        this.reservations.set(reservations);
        this.trajets.set(trajets);
        this.agences.set(agences);
        this.loading.set(false);
      },
      error: (error) => {
        this.trajets.set([]);
        this.reservations.set([]);
        this.loading.set(false);
        this.errorMessage.set(
          extractApiErrorMessage(error, this.language.t('voyageur.public.loadError'), (key) =>
            this.language.t(key),
          ),
        );
      },
    });
  }

  // Demande une place sur le trajet sélectionné pour le voyageur connecté.
  joinTrajet(trajet: TrajetResponse): void {
    if (this.joiningTrajetId() !== null) return;
    const voyageurId = this.voyageurSession.voyageurId();
    if (!voyageurId) {
      this.errorMessage.set(this.language.t('voyageur.public.noVoyageur'));
      return;
    }

    if (!this.canJoin(trajet)) {
      this.errorMessage.set(this.language.t('voyageur.public.joinBlocked'));
      return;
    }

    this.joiningTrajetId.set(trajet.id);
    this.message.set('');
    this.errorMessage.set('');

    this.reservationsApi
      .create({
        trajetId: trajet.id,
        voyageurId: voyageurId,
        requesterId: voyageurId,
      })
      .subscribe({
        next: (reservation) => {
          this.reservations.update(reservations => [...reservations, reservation]);
          this.joiningTrajetId.set(null);
          this.message.set(this.language.t('voyageur.public.joinSuccess'));
        },
        error: (error) => {
          this.joiningTrajetId.set(null);
          this.errorMessage.set(
            extractApiErrorMessage(error, this.language.t('voyageur.public.joinError'), (key) =>
              this.language.t(key),
            ),
          );
          // Une demande peut avoir été créée depuis un autre onglet entre deux lectures.
          if (error.status === 400) {
            this.reservationsApi.getByVoyageur(voyageurId).subscribe({
              next: (reservations) => {
                this.reservations.set(reservations);
                if (this.reservationActive(trajet)) {
                  this.errorMessage.set('');
                  this.message.set(this.language.t('voyageur.public.alreadyRequested'));
                }
              },
              error: () => {}, // Conserve le message métier initial si la relecture échoue.
            });
          }
        },
      });
  }

  // Retrouve la demande en attente ou la place confirmée du voyageur connecté.
  reservationActive(trajet: TrajetResponse): ReservationResponse | undefined {
    return this.reservations().find(reservation =>
      reservation.trajetId === trajet.id
      && reservation.voyageurId === this.voyageurSession.voyageurId()
      && (reservation.statut === 'CONFIRMEE' || (reservation.statut === 'EN_ATTENTE'
        && (!reservation.limitePaiement || instantIvoirien(reservation.limitePaiement).getTime() > Date.now()))),
    );
  }

  isOrganizer(trajet: TrajetResponse): boolean {
    return trajet.organisateurId === this.voyageurSession.voyageurId();
  }

  isAssignedDriver(trajet: TrajetResponse): boolean {
    return trajet.chauffeurId === this.voyageurSession.voyageurId();
  }

  canCancel(trajet: TrajetResponse): boolean {
    return !!this.voyageurSession.voyageurId()
      && (this.isOrganizer(trajet) || this.isAssignedDriver(trajet))
      && trajet.statut !== 'ANNULE'
      && instantIvoirien(trajet.date + 'T' + trajet.heureDebut).getTime() > Date.now();
  }

  // Détermine si l’écran peut proposer de rejoindre ce trajet.
  canJoin(trajet: TrajetResponse): boolean {
    if (this.loading() || this.joiningTrajetId() !== null || this.reservationActive(trajet)) return false;
    if (this.participation()?.peutRejoindreTrajet === false) return false;
    if (this.isOrganizer(trajet)) {
      return false;
    }

    return trajet.statut === 'PLANIFIE' && !this.isAssignedDriver(trajet)
      && (trajet.placesRestantes ?? 4 - trajet.nbPassagersActuels) > 0
      && instantIvoirien(trajet.date + 'T' + trajet.heureDebut).getTime() > Date.now();
  }

  canModify(trajet: TrajetResponse): boolean {
    return this.isOrganizer(trajet) && this.startsInMoreThan24Hours(trajet);
  }

  startEdit(trajet: TrajetResponse): void {
    if (!this.canModify(trajet)) {
      this.errorMessage.set(this.language.t('voyageur.public.modifyTooLate'));
      return;
    }

    this.editingTrajetId.set(trajet.id);
    this.editForm.patchValue({
      date: trajet.date,
      heureDebut: trajet.heureDebut.slice(0, 5),
      typeTrajet: trajet.typeTrajet,
    });
  }

  cancelEdit(): void {
    this.editingTrajetId.set(null);
  }

  // Envoie les modifications du trajet au serveur pour validation.
  saveEdit(trajet: TrajetResponse): void {
    const voyageurId = this.voyageurSession.voyageurId();
    if (!voyageurId || this.editForm.invalid) {
      return;
    }

    this.actionTrajetId.set(trajet.id);
    this.message.set('');
    this.errorMessage.set('');

    this.trajetsApi
      .update(trajet.id, {
        vehiculeId: trajet.vehiculeId,
        organisateurId: voyageurId,
        date: this.editForm.controls.date.getRawValue(),
        heureDebut: this.editForm.controls.heureDebut.getRawValue(),
        typeTrajet: this.editForm.controls.typeTrajet.getRawValue(),
      })
      .subscribe({
        next: () => {
          this.actionTrajetId.set(null);
          this.editingTrajetId.set(null);
          this.message.set(this.language.t('voyageur.public.updateSuccess'));
          this.loadData();
        },
        error: (error) => {
          this.actionTrajetId.set(null);
          this.errorMessage.set(
            extractApiErrorMessage(error, this.language.t('voyageur.public.updateError'), (key) =>
              this.language.t(key),
            ),
          );
        },
      });
  }

  cancelOwnTrajet(trajet: TrajetResponse): void {
    if (!this.canCancel(trajet)) return;
    const voyageurId = this.voyageurSession.voyageurId();
    if (!voyageurId) {
      return;
    }

    if (!confirm(this.language.t('voyageur.public.deleteConfirm', { id: trajet.id }))) {
      return;
    }

    this.actionTrajetId.set(trajet.id);
    this.message.set('');
    this.errorMessage.set('');

    this.trajetsApi.cancel(trajet.id, voyageurId).subscribe({
      next: () => {
        this.actionTrajetId.set(null);
        this.editingTrajetId.set(null);
        this.message.set(this.language.t('voyageur.public.deleteSuccess'));
        this.loadData();
      },
      error: (error) => {
        this.actionTrajetId.set(null);
        this.errorMessage.set(
          extractApiErrorMessage(error, this.language.t('voyageur.public.deleteError'), (key) =>
            this.language.t(key),
          ),
        );
      },
    });
  }

  private startsInMoreThan24Hours(trajet: TrajetResponse): boolean {
    const startDateTime = instantIvoirien(`${trajet.date}T${trajet.heureDebut}`);
    return startDateTime.getTime() - Date.now() >= 24 * 60 * 60 * 1000;
  }
}
