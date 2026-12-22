import { IvoireDatePipe } from '../../../core/i18n/ivoire-date.pipe';
import { CommonModule } from '@angular/common';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { Component, computed, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, map, of } from 'rxjs';
import { VoyageursApiService } from '../../../core/api/voyageurs-api.service';
import { AgencesApiService } from '../../../core/api/agences-api.service';
import { AdminSessionService } from '../../../core/auth/admin-session.service';
import { VoyageurRequest, VoyageurResponse } from '../../../shared/models/voyageur.model';
import { TypeVoyageur } from '../../../shared/models/enums.model';
import { AgenceResponse } from '../../../shared/models/agence-vehicule.model';
import { extractApiErrorMessage } from '../../../shared/utils/api-error.util';
import { LanguageService } from '../../../core/i18n/language.service';

@Component({
  selector: 'app-admin-voyageurs-page',
  standalone: true,
  imports: [IvoireDatePipe,
    CommonModule,
    MatCheckboxModule,
    ReactiveFormsModule,
    RouterLink,
    MatCardModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatButtonModule,
    MatProgressSpinnerModule,
  ],
  styleUrl: './admin-voyageurs-page.component.scss',
  templateUrl: './admin-voyageurs-page.component.html',
})
export class AdminVoyageursPage {
  readonly historiqueVoyageurId = signal<number | null>(null);
  readonly historiqueRestrictions = signal<
    import('../../../shared/models/voyageur.model').RestrictionResponse[]
  >([]);

  // Affiche les restrictions du voyageur pour expliquer un blocage.
  voirRestrictions(id: number): void {
    this.historiqueVoyageurId.set(null);
    this.voyageursApi.getRestrictions(id).subscribe({
      next: (rows) => {
        this.historiqueRestrictions.set(rows);
        this.historiqueVoyageurId.set(id);
      },
      error: (error) =>
        this.errorMessage.set(
          extractApiErrorMessage(error, "L'historique est indisponible.", (key) =>
            this.language.t(key),
          ),
        ),
    });
  }
  readonly profilVip = new FormControl(false, { nonNullable: true });
  readonly zonesVip = new FormControl<number[]>([], { nonNullable: true });
  readonly erreurVip = signal('');
  readonly pretVip = signal(false);
  readonly envoiVip = signal(false);
  private demandeVip = 0;

  fermerZones(): void {
    this.demandeVip++;
  }

  ouvrirZones(id: number, panneau: HTMLDialogElement): void {
    const demande = ++this.demandeVip;
    this.pretVip.set(false);
    this.erreurVip.set('');
    panneau.showModal();
    this.voyageursApi.consulterZonesVip(id).subscribe({
      next: (acces) => {
        if (demande !== this.demandeVip) return;
        this.profilVip.setValue(acces.vip);
        this.zonesVip.setValue(acces.agenceIds);
        this.pretVip.set(true);
      },
      error: () => {
        if (demande === this.demandeVip) this.erreurVip.set('Chargement des zones impossible.');
      },
    });
  }

  // Enregistre les agences autorisées pour le profil VIP sélectionné.
  sauverZones(id: number, panneau: HTMLDialogElement): void {
    this.envoiVip.set(true);
    this.voyageursApi.attribuerZonesVip(id, {
      vip: this.profilVip.value,
      agenceIds: this.profilVip.value ? this.zonesVip.value : [],
    }).subscribe({
      next: () => { this.envoiVip.set(false); panneau.close(); },
      error: () => {
        this.envoiVip.set(false);
        this.erreurVip.set('Enregistrement impossible. Vérifiez vos droits et les agences.');
      },
    });
  }

  private readonly voyageursApi = inject(VoyageursApiService);
  private readonly agencesApi = inject(AgencesApiService);
  readonly adminSession = inject(AdminSessionService);
  readonly language = inject(LanguageService);

  readonly loading = signal(false);
  readonly message = signal('');
  readonly errorMessage = signal('');
  readonly editingId = signal<number | null>(null);
  readonly voyageurs = signal<VoyageurResponse[]>([]);
  readonly agences = signal<AgenceResponse[]>([]);
  readonly searchQuery = signal('');
  readonly typeFilter = signal('');
  readonly restrictedVoyageurIds = signal<Set<number>>(new Set());

  readonly filteredVoyageurs = computed(() => {
    const agenceId = this.adminSession.agenceId();
    if (this.adminSession.isGlobalAdmin() || !agenceId) {
      return this.voyageurs();
    }
    return this.voyageurs().filter((m) => m.agenceId === agenceId || m.agenceId === null);
  });

  readonly displayedVoyageurs = computed(() => {
    let list = this.filteredVoyageurs();
    const q = this.searchQuery().trim().toUpperCase();
    const t = this.typeFilter();
    if (q) {
      list = list.filter(
        (m) =>
          m.matricule.toUpperCase().includes(q) ||
          m.nom.toUpperCase().includes(q) ||
          m.prenom.toUpperCase().includes(q),
      );
    }
    if (t) {
      list = list.filter((m) => m.typeVoyageur === t);
    }
    return list;
  });

  countByType(type: string): number {
    return this.filteredVoyageurs().filter((m) => m.typeVoyageur === type).length;
  }

  typeBadgeClass(type: TypeVoyageur): string {
    if (type === 'GLOBAL') {
      return 'ds-badge-info';
    }
    if (type === 'AGENCE') {
      return 'ds-badge-success';
    }
    return 'ds-badge-warning';
  }

  hasActiveRestriction(voyageurId: number): boolean {
    return this.restrictedVoyageurIds().has(voyageurId);
  }

  readonly form = new FormGroup({
    password: new FormControl('', {
      nonNullable: true,
      validators: [Validators.minLength(12), Validators.maxLength(128)],
    }),
    peutProposerTrajet: new FormControl(false, { nonNullable: true }),
    matricule: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    nom: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    prenom: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    email: new FormControl('', { nonNullable: true, validators: [Validators.email] }),
    typeVoyageur: new FormControl<TypeVoyageur>('GLOBAL', {
      nonNullable: true,
      validators: [Validators.required],
    }),
    agenceId: new FormControl<number | null>(null),
  });

  constructor() {
    this.loadData();
  }

  loadData(): void {
    this.loading.set(true);
    this.restrictedVoyageurIds.set(new Set());
    forkJoin({
      voyageurs: this.voyageursApi.getAll(),
      agences: this.agencesApi.getAll(),
    }).subscribe({
      next: ({ voyageurs, agences }) => {
        this.voyageurs.set(voyageurs);
        this.agences.set(
          this.adminSession.isGlobalAdmin()
            ? agences
            : agences.filter((s) => s.id === this.adminSession.agenceId()),
        );
        this.loadRestrictionStatuses(voyageurs);
        this.loading.set(false);
      },
      error: (error) => {
        this.loading.set(false);
        this.restrictedVoyageurIds.set(new Set());
        this.errorMessage.set(
          extractApiErrorMessage(error, this.language.t('admin.voyageurs.loadError'), (key) =>
            this.language.t(key),
          ),
        );
      },
    });
  }

  private loadRestrictionStatuses(voyageurs: VoyageurResponse[]): void {
    if (voyageurs.length === 0) {
      this.restrictedVoyageurIds.set(new Set());
      return;
    }

    forkJoin(
      voyageurs.map((voyageur) =>
        this.voyageursApi.hasRestriction(voyageur.id).pipe(
          map((hasRestriction) => ({ id: voyageur.id, hasRestriction })),
          catchError(() => of({ id: voyageur.id, hasRestriction: false })),
        ),
      ),
    ).subscribe((statuses) => {
      this.restrictedVoyageurIds.set(
        new Set(statuses.filter((status) => status.hasRestriction).map((status) => status.id)),
      );
    });
  }

  edit(voyageur: VoyageurResponse): void {
    this.editingId.set(voyageur.id);
    this.form.controls.typeVoyageur.disable();
    this.form.patchValue({
      peutProposerTrajet: !!voyageur.peutProposerTrajet,
      matricule: voyageur.matricule,
      nom: voyageur.nom,
      prenom: voyageur.prenom,
      email: voyageur.email,
      typeVoyageur: voyageur.typeVoyageur,
      agenceId: voyageur.agenceId,
    });
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  resetForm(): void {
    this.editingId.set(null);
    this.form.controls.typeVoyageur.enable();
    this.message.set('');
    this.errorMessage.set('');
    this.form.reset({
      password: '',
      peutProposerTrajet: false,
      matricule: '',
      nom: '',
      prenom: '',
      email: '',
      typeVoyageur: this.adminSession.isAgenceAdmin() ? 'AGENCE' : 'GLOBAL',
      agenceId: this.adminSession.isAgenceAdmin() ? this.adminSession.agenceId() : null,
    });
  }

  save(): void {
    if (this.form.invalid || this.loading()) return;

    this.loading.set(true);
    this.message.set('');
    this.errorMessage.set('');

    const payload = this.form.getRawValue() as VoyageurRequest;
    if (this.editingId()) delete payload.password;
    else if (!payload.password || payload.password.length < 12) {
      this.loading.set(false);
      this.errorMessage.set('Un mot de passe initial de 12 caractères minimum est obligatoire.');
      return;
    }
    if (this.adminSession.isAgenceAdmin()) {
      payload.agenceId = this.adminSession.agenceId() ?? undefined;
      payload.typeVoyageur = 'AGENCE';
    }

    const request$ = this.editingId()
      ? this.voyageursApi.update(this.editingId()!, payload)
      : this.voyageursApi.create(payload);

    request$.subscribe({
      next: () => {
        const wasEditing = this.editingId() !== null;
        this.loading.set(false);
        this.resetForm();
        this.message.set(
          wasEditing
            ? this.language.t('admin.voyageurs.updateSuccess')
            : this.language.t('admin.voyageurs.createSuccess'),
        );
        this.loadData();
      },
      error: (error) => {
        this.loading.set(false);
        this.errorMessage.set(
          extractApiErrorMessage(error, this.language.t('admin.voyageurs.saveError'), (key) =>
            this.language.t(key),
          ),
        );
      },
    });
  }

  remove(id: number): void {
    if (!confirm(this.language.t('admin.voyageurs.deleteConfirm'))) return;
    this.loading.set(true);
    this.message.set('');
    this.errorMessage.set('');

    this.voyageursApi.delete(id).subscribe({
      next: () => {
        this.loading.set(false);
        this.message.set(this.language.t('admin.voyageurs.deleteSuccess'));
        this.loadData();
      },
      error: (error) => {
        this.loading.set(false);
        this.errorMessage.set(
          extractApiErrorMessage(error, this.language.t('admin.voyageurs.deleteError'), (key) =>
            this.language.t(key),
          ),
        );
      },
    });
  }
}
