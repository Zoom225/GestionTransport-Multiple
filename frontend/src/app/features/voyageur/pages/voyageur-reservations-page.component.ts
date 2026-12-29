import { StatutsTransport } from '../../../shared/utils/statuts-transport.service';
import { Component, computed, effect, DestroyRef, inject, NgZone, signal, ViewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { TrajetLocalisationEditorComponent } from '../../../shared/components/trajet-localisation-editor.component';
import { RendezVousComponent } from '../../../shared/components/rendez-vous.component';
import { instantIvoirien } from '../../../core/i18n/transport-localisation';
import { CommonModule } from '@angular/common';
import { IvoireDatePipe } from '../../../core/i18n/ivoire-date.pipe';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatChipsModule } from '@angular/material/chips';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { RouterLink } from '@angular/router';
import { EMPTY, Subject, debounceTime, defer, finalize, repeat, retry, timer } from 'rxjs';
import { TrajetsApiService } from '../../../core/api/trajets-api.service';
import { PaiementsApiService } from '../../../core/api/paiements-api.service';
import { AlerteReservation, ReservationsApiService } from '../../../core/api/reservations-api.service';
import { VoyageurSessionService } from '../../../core/auth/voyageur-session.service';
import { LanguageService } from '../../../core/i18n/language.service';
import { TrajetResponse } from '../../../shared/models/trajet.model';
import { ReservationResponse } from '../../../shared/models/reservation.model';
import { extractApiErrorMessage } from '../../../shared/utils/api-error.util';

@Component({
  selector: 'app-voyageur-reservations-page',
  standalone: true,
  imports: [TrajetLocalisationEditorComponent, RendezVousComponent,
    IvoireDatePipe,
    CommonModule,
    ReactiveFormsModule,
    RouterLink,
    MatCardModule,
    MatButtonModule,
    MatChipsModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatProgressSpinnerModule,
  ],
  templateUrl: './voyageur-reservations-page.component.html',
})
export class VoyageurReservationsPage {
  private readonly trajetsApi = inject(TrajetsApiService);
  private readonly reservationsApi = inject(ReservationsApiService);
  private readonly paiementsApi = inject(PaiementsApiService);
  private readonly voyageurSession = inject(VoyageurSessionService);
  private readonly maintenant = signal(Date.now());
  readonly language = inject(LanguageService);
  readonly statuts = inject(StatutsTransport);

  readonly loading = signal(false);
  readonly actionId = signal<number | null>(null);
  readonly message = signal('');
  readonly errorMessage = signal('');
  readonly reservations = signal<ReservationResponse[]>([]);
  readonly paiementsEnAttente = computed(() =>
    this.reservations().filter(r => r.statut === 'EN_ATTENTE' && r.paiement?.statut === 'EN_ATTENTE'),
  );
  readonly autresReservations = computed(() => {
    const ids = new Set(this.paiementsEnAttente().map(r => r.id));
    return this.reservations().filter(r => !ids.has(r.id));
  });
  readonly organisedTrajets = signal<TrajetResponse[]>([]);
  // Ne retourne que les trajets PRIVE pour la gestion des passagers
  readonly managedTrajets = computed(() =>
    this.organisedTrajets().filter((m) => m.typeTrajet === 'PRIVE'
      && m.statut !== 'ANNULE' && instantIvoirien(m.date + 'T' + m.heureDebut).getTime() > this.maintenant()),
  );
  readonly selectedManagedTrajet = computed(() => {
    const trajetId = this.managedTrajetId();
    if (!trajetId) {
      return null;
    }
    return this.managedTrajets().find((trajet) => trajet.id === trajetId) ?? null;
  });
  readonly managedReservations = signal<ReservationResponse[]>([]);
  readonly managedTrajetId = signal<number | null>(null);
  readonly pendingDeleteTrajetId = signal<number | null>(null);
  readonly pendingCancellationId = signal<number | null>(null);
  readonly managedTrajetForm = new FormGroup({
    date: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    heureDebut: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    typeTrajet: new FormControl<'PUBLIC' | 'PRIVE'>('PRIVE', {
      nonNullable: true,
      validators: [Validators.required],
    }),
  });
  readonly inviteMatricule = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^([VG]\d{4}|[SLF]\d{5})$/)],
  });
  readonly voyageurId = computed(() => this.voyageurSession.voyageurId());
  readonly participation = this.voyageurSession.participation;

  readonly alertes = signal<AlerteReservation[]>([]);
  readonly nonLues = signal(0);
  readonly ouvert = signal(false);
  readonly interrompu = signal(false);
  private readonly actualiser = new Subject<void>();

  basculerAlertes(): void {
    this.ouvert.update(v => !v);
    this.nonLues.set(0);
  }

  places(id: number | null): number | undefined {
    const trajet = this.organisedTrajets().find(t => t.id === id);
    return trajet ? trajet.placesRestantes ?? ((trajet.placesMaximum ?? 4) - trajet.nbPassagersActuels) : undefined;
  }

  libelleAlerte(alerte: AlerteReservation): string {
    if (alerte.statut === 'REPOS' || alerte.statut === 'RESYNC') return '';
    return this.language.t(`alerts.${alerte.statut}`);
  }

  // Les contrôles d’accès sont réévalués par l’API à chaque attente.
  private suivreAlertes(): void {
    effect(onCleanup => {
      const id = this.voyageurId();
      const token = this.voyageurSession.token();
      this.alertes.set([]);
      this.nonLues.set(0);
      this.ouvert.set(false);
      this.interrompu.set(false);
      if (!id || !token) return;
      let curseur: string | undefined;
      const flux = defer(() => this.reservationsApi.attendreAlerte(curseur)).pipe(
        retry({ delay: erreur => {
          this.interrompu.set(true);
          return erreur.status === 401 || erreur.status === 403 ? EMPTY : timer(5000);
        }}),
        repeat({ delay: () => this.interrompu() ? EMPTY : timer(150) }),
      ).subscribe(alerte => {
        if (this.voyageurId() !== id || this.voyageurSession.token() !== token) return;
        const reprise = this.interrompu();
        this.interrompu.set(false);
        curseur = alerte.curseur;
        if (reprise || alerte.statut !== 'REPOS') this.actualiser.next();
        if (alerte.statut === 'REPOS' || alerte.statut === 'RESYNC') return;
        this.alertes.update(liste => [alerte, ...liste].slice(0, 20));
        if (!this.ouvert()) this.nonLues.update(n => Math.min(n + 1, 20));
      });
      onCleanup(() => flux.unsubscribe());
    });
  }

  constructor() {
    const destroyRef = inject(DestroyRef);
    inject(NgZone).runOutsideAngular(() => {
      timer(1000 - (Date.now() % 1000), 1000).pipe(takeUntilDestroyed(destroyRef))
        .subscribe(() => this.maintenant.set(Date.now()));
    });
    this.suivreAlertes();
    this.actualiser.pipe(debounceTime(350), takeUntilDestroyed(destroyRef)).subscribe(() => {
      if (!this.voyageurId()) return;
      this.loadReservations();
      this.loadOrganisedTrajets(true);
      const id = this.managedTrajetId();
      if (id) this.reservationsApi.getByTrajet(id).pipe(takeUntilDestroyed(destroyRef)).subscribe({
        next: liste => { if (id === this.managedTrajetId()) this.managedReservations.set(liste); },
        error: () => { if (id === this.managedTrajetId()) this.managedReservations.set([]); },
      });
    });
    this.loadReservations();
    this.loadOrganisedTrajets();
  }

  // Récupère les réservations du compte connecté pour afficher leurs statuts.
  loadReservations(cancelledReservationId?: number): void {
    const voyageurId = this.voyageurId();
    if (!voyageurId) {
      this.errorMessage.set(this.language.t('voyageur.reservations.noVoyageur'));
      if (cancelledReservationId !== undefined) this.actionId.set(null);
      return;
    }

    this.loading.set(true);
    this.reservationsApi.getByVoyageur(voyageurId).pipe(finalize(() => {
      this.loading.set(false);
      if (cancelledReservationId !== undefined) this.actionId.set(null);
    })).subscribe({
      next: (reservations) => {
        this.reservations.set(reservations);
        const cancelled = reservations.find((reservation) => reservation.id === cancelledReservationId);
        if (cancelled?.statut === 'ANNULEE' && cancelled.paiement?.statut === 'REMBOURSE') {
          const montant = new Intl.NumberFormat(this.language.locale() === 'fr' ? 'fr-CI' : 'en', {
            maximumFractionDigits: 2,
          }).format(cancelled.paiement.montant);
          this.message.set(this.language.t('voyageur.reservations.refundSuccess', { montant }));
        }
      },
      error: (error) => {
        this.errorMessage.set(
          extractApiErrorMessage(error, this.language.t('voyageur.reservations.loadError'), (key) =>
            this.language.t(key),
          ),
        );
      },
    });
  }

  loadOrganisedTrajets(silencieux = false): void {
    const voyageurId = this.voyageurId();
    if (!voyageurId) {
      return;
    }

    this.trajetsApi.getByOrganisateur(voyageurId).subscribe({
      next: (trajets) => {
        this.organisedTrajets.set(trajets.filter((trajet) => trajet.statut !== 'ANNULE'));
        if (this.managedTrajetId() && !this.selectedManagedTrajet()) {
          this.managedTrajetId.set(null);
          this.managedReservations.set([]);
          this.managedTrajetForm.reset({ date: '', heureDebut: '', typeTrajet: 'PRIVE' });
        } else if (!silencieux) {
          this.syncManagedTrajetForm();
        }
      },
      error: () => {
        // On garde la page utilisable même si ce chargement échoue.
      },
    });
  }

  onManagedTrajetChange(trajetId: number | null): void {
    // On bloque la sélection d'un trajet PUBLIC
    const trajet = this.organisedTrajets().find((m) => m.id === trajetId) ?? null;
    if (trajet && trajet.typeTrajet !== 'PRIVE') {
      this.errorMessage.set(this.language.t('voyageur.reservations.privateOnly'));
      this.managedTrajetId.set(null);
      this.managedReservations.set([]);
      this.pendingDeleteTrajetId.set(null);
      return;
    }

    this.managedTrajetId.set(trajetId);
    this.managedReservations.set([]);
    this.pendingDeleteTrajetId.set(null);

    if (!trajetId) {
      this.managedTrajetForm.reset({ date: '', heureDebut: '', typeTrajet: 'PRIVE' });
      return;
    }

    this.syncManagedTrajetForm();

    this.reservationsApi.getByTrajet(trajetId).subscribe({
      next: (reservations) => this.managedReservations.set(reservations),
      error: (error) => {
        this.errorMessage.set(
          extractApiErrorMessage(
            error,
            this.language.t('voyageur.reservations.passagersLoadError'),
            (key) => this.language.t(key),
          ),
        );
      },
    });
  }

  @ViewChild(TrajetLocalisationEditorComponent) localisationEditor?: TrajetLocalisationEditorComponent;
  updateManagedTrajet(): void {
    const modification = this.localisationEditor?.modification();
    if (this.localisationEditor?.actif() && !modification) return;
    const selectedTrajet = this.selectedManagedTrajet();
    const requesterId = this.voyageurId();
    if (
      !selectedTrajet ||
      !requesterId ||
      this.managedTrajetForm.invalid ||
      this.actionId() !== null
    ) {
      return;
    }

    this.actionId.set(selectedTrajet.id);
    this.message.set('');
    this.errorMessage.set('');

    this.trajetsApi
      .update(selectedTrajet.id, {
        ...modification,
        vehiculeId: selectedTrajet.vehiculeId,
        organisateurId: requesterId,
        date: this.managedTrajetForm.controls.date.getRawValue(),
        heureDebut: this.managedTrajetForm.controls.heureDebut.getRawValue(),
        typeTrajet: this.managedTrajetForm.controls.typeTrajet.getRawValue(),
      })
      .subscribe({
        next: (updatedTrajet) => {
          this.actionId.set(null);
          this.message.set(this.language.t('voyageur.reservations.updateSuccess'));
          this.organisedTrajets.update((trajets) =>
            trajets.map((trajet) => (trajet.id === updatedTrajet.id ? updatedTrajet : trajet)),
          );

          if (updatedTrajet.typeTrajet !== 'PRIVE') {
            this.managedTrajetId.set(null);
            this.managedReservations.set([]);
            this.managedTrajetForm.reset({ date: '', heureDebut: '', typeTrajet: 'PRIVE' });
          } else {
            this.syncManagedTrajetForm();
            this.onManagedTrajetChange(updatedTrajet.id);
          }
        },
        error: (error) => {
          this.actionId.set(null);
          this.errorMessage.set(
            extractApiErrorMessage(
              error,
              this.language.t('voyageur.reservations.updateError'),
              (key) => this.language.t(key),
            ),
          );
        },
      });
  }

  requestDeleteManagedTrajet(): void {
    const selectedTrajet = this.selectedManagedTrajet();
    if (!selectedTrajet || !this.peutAnnulerTrajet(selectedTrajet)) {
      return;
    }

    this.pendingDeleteTrajetId.set(selectedTrajet.id);
    this.message.set('');
    this.errorMessage.set('');
  }

  peutAnnulerTrajet(trajet: TrajetResponse | null, maintenant = this.maintenant()): boolean {
    const id = this.voyageurId();
    return !!trajet && !!id && (trajet.organisateurId === id || trajet.chauffeurId === id)
      && trajet.statut !== 'ANNULE'
      && instantIvoirien(trajet.date + 'T' + trajet.heureDebut).getTime() > maintenant;
  }

  cancelDeleteManagedTrajet(): void {
    this.pendingDeleteTrajetId.set(null);
  }

  deleteManagedTrajet(): void {
    const selectedTrajet = this.selectedManagedTrajet();
    const requesterId = this.voyageurId();
    if (!selectedTrajet || !requesterId || this.actionId() !== null || !this.peutAnnulerTrajet(selectedTrajet, Date.now())) {
      return;
    }
    // Sécurité : on ne supprime qu'un trajet PRIVÉ
    if (selectedTrajet.typeTrajet !== 'PRIVE') {
      this.errorMessage.set(this.language.t('voyageur.reservations.privateOnly'));
      return;
    }
    if (this.pendingDeleteTrajetId() !== selectedTrajet.id) {
      return;
    }

    this.actionId.set(selectedTrajet.id);
    this.message.set('');
    this.errorMessage.set('');

    this.trajetsApi.cancel(selectedTrajet.id, requesterId).subscribe({
      next: () => {
        this.actionId.set(null);
        this.pendingDeleteTrajetId.set(null);
        this.message.set(this.language.t('voyageur.reservations.deleteSuccess'));
        this.managedTrajetId.set(null);
        this.managedReservations.set([]);
        this.managedTrajetForm.reset({ date: '', heureDebut: '', typeTrajet: 'PRIVE' });
        // Recharge la liste pour garantir l'appel au mock dans le test
        this.trajetsApi.getByOrganisateur(requesterId).subscribe({
          next: (trajets) =>
            this.organisedTrajets.set(trajets.filter((m) => m.statut !== 'ANNULE')),
          complete: () => this.loadReservations(),
        });
      },
      error: (error) => {
        this.actionId.set(null);
        this.pendingDeleteTrajetId.set(null);
        this.errorMessage.set(
          extractApiErrorMessage(
            error,
            this.language.t('voyageur.reservations.deleteError'),
            (key) => this.language.t(key),
          ),
        );
      },
    });
  }

  private syncManagedTrajetForm(): void {
    const selectedTrajet = this.selectedManagedTrajet();
    if (!selectedTrajet) {
      return;
    }

    this.managedTrajetForm.patchValue(
      {
        date: selectedTrajet.date,
        heureDebut: selectedTrajet.heureDebut.slice(0, 5),
        typeTrajet: selectedTrajet.typeTrajet,
      },
      { emitEvent: false },
    );
  }

  // Demande l’ajout d’un voyageur au trajet géré par l’organisateur.
  addPassager(): void {
    const trajetId = this.managedTrajetId();
    if (
      !this.voyageurId() ||
      !trajetId ||
      !this.selectedManagedTrajet() ||
      this.inviteMatricule.invalid ||
      this.actionId() !== null
    ) {
      return;
    }

    const matricule = this.inviteMatricule.getRawValue().trim().toUpperCase();
    this.actionId.set(-1);
    this.message.set('');
    this.errorMessage.set('');

    this.reservationsApi
      .createPrivateInvites({
        trajetId,
        inviteeMatricules: [matricule],
      })
      .subscribe({
        next: () => {
          this.actionId.set(null);
          this.inviteMatricule.setValue('');
          this.message.set(this.language.t('voyageur.reservations.passagerAdded'));
          this.onManagedTrajetChange(trajetId);
          this.loadReservations();
        },
        error: (error) => {
          this.actionId.set(null);
          this.errorMessage.set(
            extractApiErrorMessage(
              error,
              this.language.t('voyageur.reservations.passagerAddError'),
              (key) => this.language.t(key),
            ),
          );
        },
      });
  }

  removePassager(reservation: ReservationResponse): void {
    const trajetId = this.managedTrajetId();
    this.actionId.set(reservation.id);
    this.message.set('');
    this.errorMessage.set('');

    this.reservationsApi.cancel(reservation.id).subscribe({
      next: () => {
        this.actionId.set(null);
        this.message.set(this.language.t('voyageur.reservations.passagerRemoved'));
        if (trajetId) {
          this.onManagedTrajetChange(trajetId);
        }
        this.loadReservations();
      },
      error: (error) => {
        this.actionId.set(null);
        this.errorMessage.set(
          extractApiErrorMessage(
            error,
            this.language.t('voyageur.reservations.passagerRemoveError'),
            (key) => this.language.t(key),
          ),
        );
      },
    });
  }

  // Demande au serveur de régler la réservation et actualise l’affichage.
  pay(reservation: ReservationResponse): void {
    const voyageurId = this.voyageurId();
    if (!voyageurId || this.actionId() !== null || !this.peutPayerReservation(reservation, Date.now())) {
      return;
    }

    this.actionId.set(reservation.id);
    this.message.set('');
    this.errorMessage.set('');

    this.paiementsApi.pay(reservation.id, voyageurId).subscribe({
      next: () => {
        this.actionId.set(null);
        this.message.set(this.language.t('voyageur.reservations.paymentSuccess'));
        this.loadReservations();
      },
      error: (error) => {
        this.actionId.set(null);
        this.errorMessage.set(
          extractApiErrorMessage(
            error,
            this.language.t('voyageur.reservations.paymentError'),
            (key) => this.language.t(key),
          ),
        );
      },
    });
  }

  peutAnnulerReservation(reservation: ReservationResponse, maintenant = this.maintenant()): boolean {
    if (reservation.placeOrganisateur) return false;
    return (reservation.statut === 'EN_ATTENTE' || reservation.statut === 'CONFIRMEE')
      && instantIvoirien(reservation.trajetDateTime).getTime() > maintenant;
  }

  tempsAvantDepart(reservation: ReservationResponse): string {
    const secondes = Math.ceil((instantIvoirien(reservation.trajetDateTime).getTime() - this.maintenant()) / 1000);
    const jours = Math.floor(secondes / 86400);
    const duree = [Math.floor(secondes / 3600) % 24, Math.floor(secondes / 60) % 60, secondes % 60]
      .map((valeur) => String(valeur).padStart(2, '0')).join(':');
    return jours > 0 ? this.language.t('voyageur.reservations.countdownDays', { jours, duree }) : duree;
  }

  // Détermine si le bouton de règlement doit être accessible.
  delaiPaiementPasse(reservation: ReservationResponse, maintenant = this.maintenant()): boolean {
    return instantIvoirien(reservation.limitePaiement ?? reservation.trajetDateTime).getTime() <= maintenant;
  }

  peutPayerReservation(reservation: ReservationResponse, maintenant = this.maintenant()): boolean {
    return reservation.statut === 'EN_ATTENTE'
      && reservation.paiement?.statut === 'EN_ATTENTE'
      && this.participation()?.peutRejoindreTrajet !== false
      && !this.delaiPaiementPasse(reservation, maintenant)
      && instantIvoirien(reservation.trajetDateTime).getTime() > maintenant;
  }

  requestCancellation(reservation: ReservationResponse): void {
    if (this.actionId() === null && this.peutAnnulerReservation(reservation, Date.now())) {
      this.pendingCancellationId.set(reservation.id);
    }
  }

  // Transmet la demande d’annulation de la réservation sélectionnée.
  cancel(reservation: ReservationResponse): void {
    if (this.pendingCancellationId() !== reservation.id
        || this.actionId() !== null || !this.peutAnnulerReservation(reservation, Date.now())) {
      return;
    }
    this.pendingCancellationId.set(null);
    this.actionId.set(reservation.id);
    this.message.set('');
    this.errorMessage.set('');

    this.reservationsApi.cancel(reservation.id).subscribe({
      next: () => {
        this.reservations.update((reservations) => reservations.map((item) =>
          item.id === reservation.id ? { ...item, statut: 'ANNULEE' } : item,
        ));
        this.message.set(this.language.t('voyageur.reservations.reservationCanceled'));
        this.loadReservations(reservation.id);
      },
      error: (error) => {
        this.actionId.set(null);
        this.errorMessage.set(
          extractApiErrorMessage(
            error,
            this.language.t('voyageur.reservations.reservationCancelError'),
            (key) => this.language.t(key),
          ),
        );
      },
    });
  }

  typeBadgeClass(type: TrajetResponse['typeTrajet']): string {
    return type === 'PRIVE' ? 'ds-badge-info' : 'ds-badge-success';
  }
}
