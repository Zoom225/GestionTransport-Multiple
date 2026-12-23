import { CommonModule } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatChipsModule } from '@angular/material/chips';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { Router } from '@angular/router';
import { VoyageurSessionService } from '../../../core/auth/voyageur-session.service';
import { LanguageService } from '../../../core/i18n/language.service';
import { VoyageurResponse } from '../../../shared/models/voyageur.model';

@Component({
  selector: 'app-voyageur-home-page',
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    MatCardModule,
    MatFormFieldModule,
    MatInputModule,
    MatButtonModule,
    MatProgressSpinnerModule,
    MatChipsModule,
  ],
  styleUrl: './voyageur-home-page.component.scss',
  templateUrl: './voyageur-home-page.component.html',
})
export class VoyageurHomePage {
  private readonly voyageurSession = inject(VoyageurSessionService);
  private readonly router = inject(Router);
  readonly language = inject(LanguageService);

  readonly loading = signal(false);
  readonly errorMessage = signal('');
  readonly foundVoyageur = signal<VoyageurResponse | null>(null);
  showVoyageurPassword = false;

  readonly form = new FormGroup({
    matricule: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.pattern(/^([VG]\d{4}|[SLF]\d{5})$/i)],
    }),
    password: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required],
    }),
  });

  constructor() {
    if (this.voyageurSession.isAuthenticated()) {
      this.router.navigateByUrl('/voyageur/profile');
    }
  }

  // Envoie les identifiants du voyageur et traite le résultat de la connexion.
  submit(): void {
    if (this.form.invalid || this.loading() || this.foundVoyageur()) {
      return;
    }

    this.loading.set(true);
    this.errorMessage.set('');
    this.foundVoyageur.set(null);

    const matricule = this.form.controls.matricule.getRawValue().trim().toUpperCase();
    const password = this.form.controls.password.getRawValue();

    this.voyageurSession.login(matricule, password).subscribe({
      next: (voyageur) => {
        this.foundVoyageur.set(voyageur);
        this.loading.set(false);
        setTimeout(() => this.router.navigateByUrl('/voyageur/profile'), 600);
      },
      error: (error) => {
        this.loading.set(false);
        this.errorMessage.set(error.status === 0 ? this.language.t('ui.networkError') : this.language.t('voyageur.home.invalid'));
      },
    });
  }

  toggleVoyageurPassword(): void {
    this.showVoyageurPassword = !this.showVoyageurPassword;
  }
}
