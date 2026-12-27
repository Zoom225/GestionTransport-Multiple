import { LocationDetailsComponent, lirePointTrajet, pointTrajetForm } from '../../../shared/components/location-details.component';
import { modeDestination, TypeDeplacement } from '../../../shared/models/geographie.model';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { CommonModule } from '@angular/common';
import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { Subscription } from 'rxjs';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { TrajetsApiService } from '../../../core/api/trajets-api.service';
import { ReservationsApiService } from '../../../core/api/reservations-api.service';
import { AgencesApiService } from '../../../core/api/agences-api.service';
import { VehiculesApiService } from '../../../core/api/vehicules-api.service';
import { VoyageurSessionService } from '../../../core/auth/voyageur-session.service';
import { LanguageService } from '../../../core/i18n/language.service';
import { AdminSessionService } from '../../../core/auth/admin-session.service';
import { VoyageursApiService } from '../../../core/api/voyageurs-api.service';
import { VoyageurResponse } from '../../../shared/models/voyageur.model';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { VilleOption } from '../../../shared/models/trajet.model';
import { TrajetResponse } from '../../../shared/models/trajet.model';
import { AgenceResponse, VehiculeResponse } from '../../../shared/models/agence-vehicule.model';
import { extractApiErrorMessage } from '../../../shared/utils/api-error.util';
import { differentCitiesValidator } from '../../../shared/validators/different-cities.validator';

const formatDateForInput = (date: Date): string => {
  const year = date.getUTCFullYear();
  const month = `${date.getUTCMonth() + 1}`.padStart(2, '0');
  const day = `${date.getUTCDate()}`.padStart(2, '0');
  return `${year}-${month}-${day}`;
};

@Component({
  selector: 'app-voyageur-create-trajet-page',
  standalone: true,
  imports: [
    CommonModule, LocationDetailsComponent,
    ReactiveFormsModule,
    RouterLink,
    MatCardModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatCheckboxModule,
    MatButtonModule,
    MatProgressSpinnerModule,
  ],
  templateUrl: './voyageur-create-trajet-page.component.html',
})
export class VoyageurCreateTrajetPage {
  private readonly agencesApi = inject(AgencesApiService);
  private readonly vehiculesApi = inject(VehiculesApiService);
  private readonly trajetsApi = inject(TrajetsApiService);
  private readonly reservationsApi = inject(ReservationsApiService);
  private readonly voyageurSession = inject(VoyageurSessionService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  readonly language = inject(LanguageService);

  readonly adminSession = inject(AdminSessionService);
  private readonly voyageursApi = inject(VoyageursApiService);
  readonly villes = signal<VilleOption[]>([]);
  readonly libelles = computed(() => Object.fromEntries(this.villes().map(v => [v.code, v.libelle])));
  readonly mode = signal<TypeDeplacement>('DISTRICT_ABIDJAN');
  readonly geographie = new FormGroup({
    typeDeplacement: new FormControl<TypeDeplacement>('DISTRICT_ABIDJAN', {nonNullable: true}),
    depart: pointTrajetForm(),
    arrivee: pointTrajetForm(),
  });
  readonly villesDuMode = computed(() => this.villes().filter(v => modeDestination(v) === this.mode()));
  readonly communes = computed(() => this.villes().filter(v => modeDestination(v) === 'DISTRICT_ABIDJAN'));

  changerMode(mode: TypeDeplacement): void {
    this.mode.set(mode);
    this.geographie.controls.typeDeplacement.setValue(mode);
    for (const nom of ['villeDepart', 'villeArrivee'] as const) {
      if (!this.villesDuMode().some(v => v.code === this.form.controls[nom].value)) this.form.controls[nom].reset();
    }
  }

  inverserPoints(): void {
    const depart = this.form.controls.villeDepart.value;
    const arrivee = this.form.controls.villeArrivee.value;
    const pointDepart = this.geographie.controls.depart.getRawValue();
    const pointArrivee = this.geographie.controls.arrivee.getRawValue();
    this.form.patchValue({villeDepart: arrivee, villeArrivee: depart}, {emitEvent: false});
    this.geographie.controls.depart.setValue(pointArrivee);
    this.geographie.controls.arrivee.setValue(pointDepart);
    this.proposerAgence();
  }
  readonly chauffeurs = signal<VoyageurResponse[]>([]);
  readonly loading = signal(false);
  readonly loadingVehicules = signal(false);
  readonly vehicleError = signal('');
  private vehiculesRequest?: Subscription;
  private readonly destroyRef = inject(DestroyRef);
  readonly message = signal('');
  readonly errorMessage = signal('');
  readonly agences = signal<AgenceResponse[]>([]);
  readonly vehicules = signal<VehiculeResponse[]>([]);
  readonly voyageur = computed(() => this.voyageurSession.voyageur());
  readonly isAgenceVoyageur = computed(() => !this.adminSession.isAuthenticated() && this.voyageur()?.typeVoyageur === 'AGENCE');
  readonly todayDate = computed(() => {
    const today = new Date();
    return formatDateForInput(today);
  });
  readonly form = new FormGroup({
    villeDepart: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    villeArrivee: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    publicationAutomatiqueAutorisee: new FormControl(false, { nonNullable: true }),
    chauffeurId: new FormControl<number | null>(null),
    agenceId: new FormControl<number | null>(null, { validators: [Validators.required] }),
    vehiculeId: new FormControl<number | null>({ value: null, disabled: true }, { validators: [Validators.required] }),
    date: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required],
    }),
    heureDebut: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    typeTrajet: new FormControl<'PUBLIC' | 'PRIVE'>('PUBLIC', {
      nonNullable: true,
      validators: [Validators.required],
    }),
    passager1: new FormControl('', { nonNullable: true }),
    passager2: new FormControl('', { nonNullable: true }),
    passager3: new FormControl('', { nonNullable: true }),
    passager4: new FormControl('', { nonNullable: true }),
  }, { validators: differentCitiesValidator('villeDepart', 'villeArrivee') });

  constructor() {
    this.form.controls.villeDepart.valueChanges.pipe(takeUntilDestroyed(this.destroyRef)).subscribe(() => {
      this.geographie.controls.depart.reset();
      this.proposerAgence();
    });
    this.form.controls.villeArrivee.valueChanges.pipe(takeUntilDestroyed(this.destroyRef)).subscribe(() => this.geographie.controls.arrivee.reset());
    this.destroyRef.onDestroy(() => this.vehiculesRequest?.unsubscribe());
    if (this.isAgenceVoyageur()) this.form.controls.agenceId.disable();
    if (!this.voyageurSession.isAuthenticated() && !this.adminSession.isAuthenticated()) {
      this.router.navigateByUrl('/voyageur');
      return;
    }

    this.applyPreferredTypeFromQuery();
    this.applyDefaultStartTime();
    this.applyDateBounds();
    this.trajetsApi.getVilles().subscribe({
      next: (villes) => { this.villes.set(villes); this.proposerAgence(); },
      error: () => this.errorMessage.set('Impossible de charger les villes.'),
    });
    if (this.adminSession.isAuthenticated()) {
      this.form.controls.chauffeurId.addValidators(Validators.required);
      this.voyageursApi.getAll().subscribe({
        next: (voyageurs) => this.chauffeurs.set(voyageurs.filter((v) => v.peutProposerTrajet)),
        error: () => this.errorMessage.set('Impossible de charger les chauffeurs.'),
      });
    }
    this.loadAgences();
  }

  private applyDefaultStartTime(): void {
    if (!this.form.controls.heureDebut.value) {
      this.form.controls.heureDebut.setValue('09:00');
    }
  }

  private applyPreferredTypeFromQuery(): void {
    const preferredType = this.route.snapshot.queryParamMap.get('type')?.toUpperCase();
    if (preferredType === 'PUBLIC' || preferredType === 'PRIVE') {
      this.form.controls.typeTrajet.setValue(preferredType);
    }
  }

  loadAgences(): void {
    this.loading.set(true);
    this.errorMessage.set('');
    this.agencesApi.getAll().subscribe({
      next: (agences) => {
        agences = this.adminSession.isAgenceAdmin()
          ? agences.filter((a) => a.id === this.adminSession.agenceId())
          : agences;
        this.agences.set(agences);
        const voyageur = this.voyageur();
        this.loading.set(false);
        if (this.isAgenceVoyageur() && voyageur?.agenceId) {
          this.form.controls.agenceId.setValue(voyageur.agenceId);
          this.onAgenceChange(voyageur.agenceId);
          return;
        }

        if (agences.length && !this.proposerAgence()) {
          const defaultAgenceId = agences[0].id;
          this.form.controls.agenceId.setValue(defaultAgenceId);
          this.onAgenceChange(defaultAgenceId);
        }
        this.loading.set(false);
      },
      error: (error) => {
        this.errorMessage.set(
          extractApiErrorMessage(error, this.language.t('voyageur.create.noAgenceLoaded'), (key) =>
            this.language.t(key),
          ),
        );
        this.loading.set(false);
      },
    });
  }

  // Propose uniquement une agence connue du départ, sans élargir le périmètre du compte.
  private proposerAgence(): boolean {
    if (this.adminSession.isAgenceAdmin() || this.isAgenceVoyageur()) return false;
    const depart = this.form.controls.villeDepart.value;
    if (!depart) return false;
    const code = this.communes().some(c => c.code === depart) ? 'ABIDJAN' : depart;
    const normaliser = (nom: string) => nom.normalize('NFD').replace(/\p{M}/gu, '')
      .toUpperCase().replace(/[- ]+/g, '_');
    const correspondances = this.agences().filter(a =>
      normaliser(a.nom.replace(/^Agence Mobilité /, '').replace(/ — DÉMONSTRATION$/, '')) === code);
    if (correspondances.length !== 1) return false;
    const id = correspondances[0].id;
    if (this.form.controls.agenceId.value !== id) {
      this.form.controls.agenceId.setValue(id);
      this.onAgenceChange(id);
    }
    return true;
  }

  // Actualise les choix du formulaire selon l’agence sélectionnée.
  onAgenceChange(agenceId: number | null): void {
    this.vehiculesRequest?.unsubscribe();
    this.vehicleError.set('');
    this.loadingVehicules.set(false);
    this.form.controls.vehiculeId.disable();
    this.form.controls.vehiculeId.setValue(null);
    this.vehicules.set([]);

    if (!agenceId) {
      return;
    }

    this.loadingVehicules.set(true);
    this.vehiculesRequest = this.vehiculesApi.getByAgence(agenceId).subscribe({
      next: (vehicules) => {
        vehicules = vehicules.filter((vehicule) => vehicule.disponible === true && vehicule.agenceId === agenceId);
        this.vehicules.set(vehicules);
        if (vehicules.length) this.form.controls.vehiculeId.enable();
        if (vehicules.length === 1) {
          this.form.controls.vehiculeId.setValue(vehicules[0].id);
        }
        this.loadingVehicules.set(false);
      },
      error: (error) => {
        const status = error?.status;
        if (status === 404) {
          this.vehicleError.set(this.language.t('voyageur.create.noAgenceLoaded'));
        } else if (status === 500) {
          this.vehicleError.set(this.language.t('voyageur.create.noVehiculeLoaded'));
        } else {
          this.vehicleError.set(
            extractApiErrorMessage(
              error,
              this.language.t('voyageur.create.noVehiculeLoaded'),
              (key) => this.language.t(key),
            ),
          );
        }
        this.vehicules.set([]);
        this.loadingVehicules.set(false);
      },
    });
  }

  // Prépare les données du trajet et demande sa création au serveur.
  submit(): void {
    if (this.voyageur()?.participation?.peutParticiper === false) {
      this.errorMessage.set(this.voyageur()!.participation!.message);
      return;
    }
    this.form.markAllAsTouched();
    this.geographie.markAllAsTouched();

    if (this.form.invalid || this.geographie.invalid || this.loading() || this.loadingVehicules()) {
      return;
    }

    const {
      vehiculeId,
      date,
      heureDebut,
      typeTrajet,
      villeDepart,
      villeArrivee,
      publicationAutomatiqueAutorisee,
      chauffeurId,
    } = this.form.getRawValue();
    if (!this.adminSession.isAuthenticated() && !this.voyageur()?.peutProposerTrajet) {
      this.errorMessage.set("Votre compte n'est pas autorisé à proposer des trajets.");
      return;
    }

    if (!vehiculeId) {
      this.errorMessage.set(this.language.t('voyageur.create.noVehicule'));
      return;
    }

    if (typeTrajet !== 'PUBLIC' && typeTrajet !== 'PRIVE') {
      this.errorMessage.set(this.language.t('voyageur.create.invalidType'));
      return;
    }

    this.loading.set(true);
    this.message.set('');
    this.errorMessage.set('');

    const trajetDate = `${date}T${heureDebut}:00`;

    const payload: import('../../../shared/models/trajet.model').CreateTrajetRequest = {
      geographie: {
        typeDeplacement: this.geographie.controls.typeDeplacement.value,
        depart: lirePointTrajet(this.geographie.controls.depart),
        arrivee: lirePointTrajet(this.geographie.controls.arrivee),
      },
      vehiculeId,
      trajetDate,
      trajetType: typeTrajet,
      villeDepart,
      villeArrivee,
      publicationAutomatiqueAutorisee,
      ...(this.adminSession.isAuthenticated() && chauffeurId ? { chauffeurId } : {}),
    };

    this.trajetsApi.create(payload).subscribe({
      next: (createdTrajet) => {
        this.handleInvites(createdTrajet);
      },
      error: (error) => {
        this.loading.set(false);
        this.errorMessage.set(this.toFriendlyCreationErrorMessage(error));
      },
    });
  }

  private applyDateBounds(): void {
    const dateControl = this.form.controls.date;
    const minDate = this.todayDate();
    const selectedDate = dateControl.getRawValue();

    if (!selectedDate || selectedDate < minDate) {
      dateControl.setValue(minDate);
    }

    dateControl.updateValueAndValidity({ emitEvent: false });
  }

  private toFriendlyCreationErrorMessage(error: unknown): string {
    const apiMessage = extractApiErrorMessage(
      error,
      this.language.t('voyageur.create.createError'),
      (key) => this.language.t(key),
    );
    const status = (error as any)?.status || (error as any)?.error?.status;

    const errorMappings: Record<string, string> = {
      'outstanding balance': this.language.t('voyageur.create.outstandingBalance'),
      'active restriction': this.language.t('voyageur.create.activeRestriction'),
      'ce créneau est déjà réservé': this.language.t('voyageur.create.slotTaken'),
      'agence est fermé': this.language.t('voyageur.create.agenceClosed'),
      "en dehors des heures d'ouverture": this.language.t('voyageur.create.outOfHours'),
      'ne peut créer un trajet que sur sa propre agence': this.language.t(
        'voyageur.create.agenceOnly',
      ),
    };

    const normalizedMessage = apiMessage
      .toLowerCase()
      .normalize('NFD')
      .replace(/\p{Diacritic}/gu, '')
      .replace(/ã©/g, 'e')
      .replace(/ã¨/g, 'e')
      .replace(/ãª/g, 'e')
      .replace(/ã /g, 'a');
    for (const [key, message] of Object.entries(errorMappings)) {
      const normalizedKey = key
        .toLowerCase()
        .normalize('NFD')
        .replace(/\p{Diacritic}/gu, '');
      if (normalizedMessage.includes(normalizedKey)) {
        return message;
      }
    }

    if (status === 500) {
      return this.language.t('voyageur.create.internalError');
    }

    return apiMessage;
  }

  // Traite les matricules invités après la création du trajet privé.
  private handleInvites(createdTrajet: TrajetResponse): void {
    const invitees = [
      this.form.controls.passager1.getRawValue(),
      this.form.controls.passager2.getRawValue(),
      this.form.controls.passager3.getRawValue(),
      this.form.controls.passager4.getRawValue(),
    ]
      .map((value) => value.trim().toUpperCase())
      .filter(Boolean);

    if (
      this.adminSession.isAuthenticated() ||
      this.form.controls.typeTrajet.getRawValue() !== 'PRIVE' ||
      !invitees.length
    ) {
      this.loading.set(false);
      this.message.set(this.language.t('voyageur.create.success'));
      setTimeout(
        () =>
          this.router.navigateByUrl(
            this.adminSession.isAuthenticated() ? '/admin/trajets' : '/voyageur/profile',
          ),
        1000,
      );
      return;
    }

    this.reservationsApi
      .createPrivateInvites({
        trajetId: createdTrajet.id,
        inviteeMatricules: invitees,
      })
      .subscribe({
        next: () => {
          this.loading.set(false);
          this.message.set(this.language.t('voyageur.create.successPrivate'));
          setTimeout(
            () =>
              this.router.navigateByUrl(
                this.adminSession.isAuthenticated() ? '/admin/trajets' : '/voyageur/profile',
              ),
            1000,
          );
        },
        error: (error) => {
          this.loading.set(false);
          this.message.set(this.language.t('voyageur.create.partialSuccess'));
          this.errorMessage.set(
            extractApiErrorMessage(
              error,
              this.language.t('voyageur.create.addPassagersError'),
              (key) => this.language.t(key),
            ),
          );
          setTimeout(
            () =>
              this.router.navigateByUrl(
                this.adminSession.isAuthenticated() ? '/admin/trajets' : '/voyageur/profile',
              ),
            2000,
          );
        },
      });
  }
}
