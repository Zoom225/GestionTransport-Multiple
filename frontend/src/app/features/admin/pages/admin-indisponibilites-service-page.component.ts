import { CommonModule } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { IndisponibilitesServiceApiService } from '../../../core/api/indisponibilites-service-api.service';
import { AgencesApiService } from '../../../core/api/agences-api.service';
import { AdminSessionService } from '../../../core/auth/admin-session.service';
import { LanguageService } from '../../../core/i18n/language.service';
import {
  IndisponibiliteServiceResponse,
  AgenceResponse,
} from '../../../shared/models/agence-vehicule.model';
import { extractApiErrorMessage } from '../../../shared/utils/api-error.util';

@Component({
  selector: 'app-admin-indisponibilites-service-page',
  standalone: true,
  imports: [
    CommonModule,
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
  styleUrl: './admin-indisponibilites-service-page.component.scss',
  templateUrl: './admin-indisponibilites-service-page.component.html',
})
export class AdminIndisponibilitesServicePage {
  private readonly indisponibilitesServiceApi = inject(IndisponibilitesServiceApiService);
  private readonly agencesApi = inject(AgencesApiService);
  private readonly adminSession = inject(AdminSessionService);
  readonly language = inject(LanguageService);

  readonly loading = signal(false);
  readonly message = signal('');
  readonly errorMessage = signal('');
  readonly jours = signal<IndisponibiliteServiceResponse[]>([]);
  readonly agences = signal<AgenceResponse[]>([]);

  readonly filteredJours = computed(() => {
    if (this.adminSession.isGlobalAdmin()) {
      return this.jours();
    }
    const agenceId = this.adminSession.agenceId();
    return this.jours().filter((j) => j.global || j.agenceId === agenceId);
  });

  readonly form = new FormGroup({
    date: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    raison: new FormControl('', { nonNullable: true }),
    global: new FormControl(false, { nonNullable: true }),
    agenceId: new FormControl<number | null>(null),
  });

  constructor() {
    this.loadData();
    if (this.adminSession.isAgenceAdmin()) {
      this.form.controls.agenceId.setValue(this.adminSession.agenceId());
    }
  }

  loadData(): void {
    this.loading.set(true);
    forkJoin({
      jours: this.indisponibilitesServiceApi.getAll(),
      agences: this.agencesApi.getAll(),
    }).subscribe({
      next: ({ jours, agences }) => {
        this.jours.set(jours);
        this.agences.set(
          this.adminSession.isGlobalAdmin()
            ? agences
            : agences.filter((s) => s.id === this.adminSession.agenceId()),
        );
        this.loading.set(false);
      },
      error: (error) => {
        this.loading.set(false);
        this.errorMessage.set(
          extractApiErrorMessage(
            error,
            this.language.t('admin.indisponibilites.loadError'),
            (key) => this.language.t(key),
          ),
        );
      },
    });
  }

  onGlobalChange(isGlobal: boolean): void {
    if (isGlobal) {
      this.form.controls.agenceId.setValue(null);
      this.form.controls.agenceId.disable();
    } else {
      this.form.controls.agenceId.enable();
    }
  }

  resetForm(): void {
    this.form.controls.agenceId.enable();
    this.message.set('');
    this.errorMessage.set('');
    this.form.reset({
      date: '',
      raison: '',
      global: false,
      agenceId: this.adminSession.isAgenceAdmin() ? this.adminSession.agenceId() : null,
    });
  }

  // Enregistre une fermeture globale ou limitée à une agence.
  save(): void {
    if (this.form.invalid || this.loading()) {
      return;
    }

    this.loading.set(true);
    this.message.set('');
    this.errorMessage.set('');

    const raw = this.form.getRawValue();
    this.indisponibilitesServiceApi
      .create({
        date: raw.date,
        raison: raw.raison,
        global: raw.global,
        agenceId: raw.global ? null : raw.agenceId,
      })
      .subscribe({
        next: () => {
          this.loading.set(false);
          this.resetForm();
          this.message.set(this.language.t('admin.indisponibilites.addSuccess'));
          this.loadData();
        },
        error: (error) => {
          this.loading.set(false);
          this.errorMessage.set(
            extractApiErrorMessage(
              error,
              this.language.t('admin.indisponibilites.addError'),
              (key) => this.language.t(key),
            ),
          );
        },
      });
  }

  remove(id: number): void {
    this.message.set('');
    this.errorMessage.set('');

    this.indisponibilitesServiceApi.delete(id).subscribe({
      next: () => {
        this.message.set(this.language.t('admin.indisponibilites.deleteSuccess'));
        this.loadData();
      },
      error: (error) => {
        this.errorMessage.set(
          extractApiErrorMessage(
            error,
            this.language.t('admin.indisponibilites.deleteError'),
            (key) => this.language.t(key),
          ),
        );
      },
    });
  }
}
