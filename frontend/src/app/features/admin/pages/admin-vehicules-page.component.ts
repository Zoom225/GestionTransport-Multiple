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
import { forkJoin } from 'rxjs';
import { AgencesApiService } from '../../../core/api/agences-api.service';
import { VehiculesApiService } from '../../../core/api/vehicules-api.service';
import { AdminSessionService } from '../../../core/auth/admin-session.service';
import { LanguageService } from '../../../core/i18n/language.service';
import {
  AgenceResponse,
  VehiculeRequest,
  VehiculeResponse,
} from '../../../shared/models/agence-vehicule.model';
import { extractApiErrorMessage } from '../../../shared/utils/api-error.util';

@Component({
  selector: 'app-admin-vehicules-page',
  standalone: true,
  imports: [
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
  styleUrl: './admin-vehicules-page.component.scss',
  templateUrl: './admin-vehicules-page.component.html',
})
export class AdminVehiculesPage {
  private readonly vehiculesApi = inject(VehiculesApiService);
  private readonly agencesApi = inject(AgencesApiService);
  readonly adminSession = inject(AdminSessionService);
  readonly language = inject(LanguageService);

  readonly loading = signal(false);
  readonly message = signal('');
  readonly errorMessage = signal('');
  readonly editingId = signal<number | null>(null);
  readonly vehicules = signal<VehiculeResponse[]>([]);
  readonly agences = signal<AgenceResponse[]>([]);

  readonly filteredVehicules = computed(() => {
    if (this.adminSession.isGlobalAdmin()) {
      return this.vehicules();
    }
    return this.vehicules().filter(
      (vehicule) => vehicule.agenceId === this.adminSession.agenceId(),
    );
  });

  readonly form = new FormGroup({
    disponible: new FormControl(true, { nonNullable: true }),
    nom: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    agenceId: new FormControl<number | null>(null, { validators: [Validators.required] }),
  });

  constructor() {
    if (this.adminSession.isAgenceAdmin()) this.form.controls.agenceId.disable();
    this.loadData();
  }

  loadData(): void {
    this.loading.set(true);
    this.errorMessage.set('');
    forkJoin({
      vehicules: this.vehiculesApi.getAll(),
      agences: this.agencesApi.getAll(),
    }).subscribe({
      next: ({ vehicules, agences }) => {
        this.vehicules.set(vehicules);
        const filteredAgences = this.adminSession.isGlobalAdmin()
          ? agences
          : agences.filter((agence) => agence.id === this.adminSession.agenceId());
        this.agences.set(filteredAgences);
        if (this.adminSession.isAgenceAdmin() && this.adminSession.agenceId()) {
          this.form.controls.agenceId.setValue(this.adminSession.agenceId());
        }
        this.loading.set(false);
      },
      error: (error) => {
        this.loading.set(false);
        this.errorMessage.set(
          extractApiErrorMessage(error, this.language.t('admin.vehicules.loadError'), (key) =>
            this.language.t(key),
          ),
        );
      },
    });
  }

  edit(vehicule: VehiculeResponse): void {
    this.editingId.set(vehicule.id);
    this.form.patchValue({
      nom: vehicule.nom,
      agenceId: vehicule.agenceId,
      disponible: vehicule.disponible !== false,
    });
  }

  resetForm(): void {
    this.editingId.set(null);
    this.message.set('');
    this.errorMessage.set('');
    this.form.reset({
      nom: '',
      disponible: true,
      agenceId: this.adminSession.isAgenceAdmin() ? this.adminSession.agenceId() : null,
    });
  }

  // Enregistre les informations du véhicule et son rattachement à une agence.
  save(): void {
    if (this.form.invalid || this.loading() || !this.form.controls.agenceId.value) {
      return;
    }

    this.loading.set(true);
    this.message.set('');
    this.errorMessage.set('');
    const payload = this.form.getRawValue() as VehiculeRequest;
    if (this.adminSession.isAgenceAdmin()) {
      payload.agenceId = this.adminSession.agenceId()!;
    }

    const request$ = this.editingId()
      ? this.vehiculesApi.update(this.editingId()!, payload)
      : this.vehiculesApi.create(payload);
    request$.subscribe({
      next: () => {
        const wasEditing = this.editingId() !== null;
        this.loading.set(false);
        this.resetForm();
        this.message.set(
          wasEditing
            ? this.language.t('admin.vehicules.updateSuccess')
            : this.language.t('admin.vehicules.createSuccess'),
        );
        this.loadData();
      },
      error: (error) => {
        this.loading.set(false);
        this.errorMessage.set(
          extractApiErrorMessage(error, this.language.t('admin.vehicules.saveError'), (key) =>
            this.language.t(key),
          ),
        );
      },
    });
  }

  remove(id: number): void {
    this.message.set('');
    this.errorMessage.set('');

    if (!confirm(this.language.t('admin.vehicules.deleteConfirm'))) {
      return;
    }

    this.vehiculesApi.delete(id).subscribe({
      next: () => {
        this.message.set(this.language.t('admin.vehicules.deleteSuccess'));
        this.loadData();
      },
      error: (error) => {
        this.errorMessage.set(
          extractApiErrorMessage(error, this.language.t('admin.vehicules.deleteError'), (key) =>
            this.language.t(key),
          ),
        );
      },
    });
  }
}
