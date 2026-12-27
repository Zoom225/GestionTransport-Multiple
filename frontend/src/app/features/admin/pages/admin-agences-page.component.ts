import { CatalogueLieuxService } from '../../../core/api/catalogue-lieux.service';
import { repereAgence } from '../../../shared/models/lieux-rendez-vous';
import { CommonModule } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';
import { AgencesApiService } from '../../../core/api/agences-api.service';
import { AdminSessionService } from '../../../core/auth/admin-session.service';
import { LanguageService } from '../../../core/i18n/language.service';
import { AgenceRequest, AgenceResponse } from '../../../shared/models/agence-vehicule.model';
import { extractApiErrorMessage } from '../../../shared/utils/api-error.util';

@Component({
  selector: 'app-admin-agences-page',
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    RouterLink,
    MatCardModule,
    MatFormFieldModule,
    MatInputModule,
    MatButtonModule,
    MatProgressSpinnerModule,
  ],
  styleUrl: './admin-agences-page.component.scss',
  templateUrl: './admin-agences-page.component.html',
})
export class AdminAgencesPage {
  private readonly agencesApi = inject(AgencesApiService);
  private readonly adminSession = inject(AdminSessionService);
  readonly language = inject(LanguageService);

  readonly loading = signal(false);
  readonly message = signal('');
  readonly errorMessage = signal('');
  readonly editingId = signal<number | null>(null);
  readonly agences = signal<AgenceResponse[]>([]);

  readonly form = new FormGroup({
    nom: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    adresse: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    heureOuverture: new FormControl('08:00', {
      nonNullable: true,
      validators: [Validators.required],
    }),
    heureFermeture: new FormControl('22:00', {
      nonNullable: true,
      validators: [Validators.required],
    }),
    dureeTrajetMinutes: new FormControl(90, {
      nonNullable: true,
      validators: [Validators.required],
    }),
    dureeEntreTrajetMinutes: new FormControl(15, {
      nonNullable: true,
      validators: [Validators.required],
    }),
    anneeCivile: new FormControl(new Date().getFullYear(), {
      nonNullable: true,
      validators: [Validators.required],
    }),
  });

  readonly catalogue = inject(CatalogueLieuxService);
  readonly repereAgence = repereAgence;

  constructor() {
    this.catalogue.charger();
    this.loadAgences();
  }

  loadAgences(): void {
    this.agencesApi.getAll().subscribe({
      next: (agences) => {
        this.agences.set(
          this.adminSession.isGlobalAdmin()
            ? agences
            : agences.filter((agence) => agence.id === this.adminSession.agenceId()),
        );
      },
      error: (error) => {
        this.errorMessage.set(
          extractApiErrorMessage(error, this.language.t('admin.agences.loadError'), (key) =>
            this.language.t(key),
          ),
        );
      },
    });
  }

  edit(agence: AgenceResponse): void {
    this.editingId.set(agence.id);
    this.form.patchValue({ ...agence });
  }

  resetForm(): void {
    this.editingId.set(null);
    this.form.reset({
      nom: '',
      adresse: '',
      heureOuverture: '08:00',
      heureFermeture: '22:00',
      dureeTrajetMinutes: 90,
      dureeEntreTrajetMinutes: 15,
      anneeCivile: new Date().getFullYear(),
    });
  }

  // Enregistre les paramètres de l’agence depuis le formulaire.
  save(): void {
    if (this.form.invalid || this.loading() || this.adminSession.isAgenceAdmin()) {
      if (this.adminSession.isAgenceAdmin()) {
        this.errorMessage.set(this.language.t('admin.agences.agenceAdminEditBlocked'));
      }
      return;
    }

    this.loading.set(true);
    const payload = this.form.getRawValue() as AgenceRequest;
    const request$ = this.editingId()
      ? this.agencesApi.update(this.editingId()!, payload)
      : this.agencesApi.create(payload);
    request$.subscribe({
      next: () => {
        const wasEditing = this.editingId() !== null;
        this.loading.set(false);
        this.resetForm();
        this.message.set(
          wasEditing
            ? this.language.t('admin.agences.updateSuccess')
            : this.language.t('admin.agences.createSuccess'),
        );
        this.loadAgences();
      },
      error: (error) => {
        this.loading.set(false);
        this.errorMessage.set(
          extractApiErrorMessage(error, this.language.t('admin.agences.saveError'), (key) =>
            this.language.t(key),
          ),
        );
      },
    });
  }

  remove(id: number): void {
    if (this.adminSession.isAgenceAdmin()) {
      this.errorMessage.set(this.language.t('admin.agences.agenceAdminDeleteBlocked'));
      return;
    }

    if (!confirm(this.language.t('admin.agences.deleteConfirm'))) {
      return;
    }

    this.agencesApi.delete(id).subscribe({
      next: () => {
        this.message.set(this.language.t('admin.agences.deleteSuccess'));
        this.loadAgences();
      },
      error: (error) => {
        this.errorMessage.set(
          extractApiErrorMessage(error, this.language.t('admin.agences.deleteError'), (key) =>
            this.language.t(key),
          ),
        );
      },
    });
  }
}
