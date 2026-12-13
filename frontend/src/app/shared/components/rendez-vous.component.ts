import { Component, Input, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { TrajetsApiService } from '../../core/api/trajets-api.service';
import { RendezVousTrajet } from '../models/geographie.model';

@Component({
  selector: 'app-rendez-vous',
  standalone: true,
  imports: [MatButtonModule],
  styles: [
    `
      :host {
        display: block;
        padding: 1rem 0;
      }
      p {
        overflow-wrap: anywhere;
      }
      .point {
        border-inline-start: 2px solid var(--ui-primary);
        padding-inline-start: 1rem;
        margin-block: 1rem;
      }
    `,
  ],
  template: `
    <h3>Votre rendez-vous avec le chauffeur</h3>
    @if (!charge()) {
      <button mat-stroked-button type="button" (click)="charger()" [disabled]="chargement()">
        Afficher les lieux exacts
      </button>
    }
    @if (message()) {
      <p role="status">{{ message() }}</p>
    }
    @if (points(); as points) {
      <div class="point">
        <strong>Départ</strong>
        <p>{{ points.depart?.communePrecisionLibelle }} {{ points.depart?.zone }}</p>
        <p>{{ points.depart?.lieu || 'Lieu de rendez-vous non renseigné.' }}</p>
        <p>{{ points.depart?.instructions }}</p>
      </div>
      <div class="point">
        <strong>Arrivée</strong>
        <p>{{ points.arrivee?.communePrecisionLibelle }} {{ points.arrivee?.zone }}</p>
        <p>{{ points.arrivee?.lieu || 'Lieu de rendez-vous non renseigné.' }}</p>
        <p>{{ points.arrivee?.instructions }}</p>
      </div>
      @if (points.depart?.lieu || points.arrivee?.lieu) {
        <button mat-stroked-button type="button" (click)="copier()">Copier les lieux</button>
      }
    }
  `,
})
export class RendezVousComponent {
  @Input({ required: true }) trajetId!: number;
  private readonly api = inject(TrajetsApiService);
  readonly points = signal<RendezVousTrajet | null>(null);
  readonly chargement = signal(false);
  readonly charge = signal(false);
  readonly message = signal('');
  charger(): void {
    this.message.set('');
    this.chargement.set(true);
    this.api.getRendezVous(this.trajetId).subscribe({
      next: (points) => {
        this.points.set(points);
        this.charge.set(true);
        this.chargement.set(false);
      },
      error: () => {
        this.message.set(
          'Accès réservé au responsable, au chauffeur, aux voyageurs confirmés et aux administrateurs autorisés.',
        );
        this.chargement.set(false);
      },
    });
  }
  async copier(): Promise<void> {
    const points = this.points();
    try {
      await navigator.clipboard.writeText(
        [points?.depart?.lieu, points?.arrivee?.lieu].filter(Boolean).join(' → '),
      );
      this.message.set('Lieux copiés.');
    } catch {
      this.message.set('Sélectionnez le texte des lieux pour le copier.');
    }
  }
}
