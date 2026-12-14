import { Component, Input, OnChanges, SimpleChanges, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { TrajetsApiService } from '../../core/api/trajets-api.service';
import { PointTrajet, RendezVousTrajet } from '../models/geographie.model';
import { carteDuLieu } from '../models/lieux-rendez-vous';
import { CatalogueLieuxService } from '../../core/api/catalogue-lieux.service';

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
      .actions { display: flex; flex-wrap: wrap; gap: .5rem; }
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
      @for (etape of [
        { titre: 'Départ', point: points.depart, code: villeDepart, ville: libelleDepart },
        { titre: 'Arrivée', point: points.arrivee, code: villeArrivee, ville: libelleArrivee }
      ]; track etape.titre) {
        <div class="point">
          <strong>{{ etape.titre }}</strong>
          <p>{{ localisation(etape.point, etape.ville) }}</p>
          <p>{{ etape.point?.lieu || 'Lieu de rendez-vous non renseigné.' }}</p>
          @if (etape.point?.instructions) { <p>{{ etape.point?.instructions }}</p> }
          @if (etape.point?.lieu) {
            <div class="actions">
              <button mat-stroked-button type="button" (click)="copierPoint(etape.point, etape.ville)">
                Copier le lieu
              </button>
              @if (carteDuLieu(etape.code, etape.point); as carte) {
                <a mat-stroked-button [href]="carte" target="_blank" rel="noopener noreferrer"
                  [attr.aria-label]="'Voir sur la carte — ' + etape.titre + ' — OpenStreetMap'">
                  Voir sur la carte
                </a>
              }
            </div>
          }
        </div>
      }
      @if (points.depart?.lieu || points.arrivee?.lieu) {
        <button mat-stroked-button type="button" (click)="copier()">Copier les lieux</button>
      }
    }
  `,
})
export class RendezVousComponent implements OnChanges {
  @Input({ required: true }) trajetId!: number;
  @Input() villeDepart = '';
  @Input() villeArrivee = '';
  @Input() libelleDepart = '';
  @Input() libelleArrivee = '';
  private readonly api = inject(TrajetsApiService);
  private readonly catalogue = inject(CatalogueLieuxService);
  readonly points = signal<RendezVousTrajet | null>(null);
  readonly chargement = signal(false);
  readonly charge = signal(false);
  readonly message = signal('');

  ngOnChanges(changes: SimpleChanges): void {
    if (!changes['trajetId'] || changes['trajetId'].firstChange) return;
    this.points.set(null);
    this.charge.set(false);
    this.chargement.set(false);
    this.message.set('');
  }

  localisation(point: PointTrajet | null, ville: string): string {
    return [point?.communePrecisionLibelle, ville, point?.zone].filter(Boolean).join(' · ');
  }

  carteDuLieu(destination: string, point: PointTrajet | null): string | undefined {
    return carteDuLieu(this.catalogue.lieux(), destination, point);
  }

  charger(): void {
    this.catalogue.charger();
    this.message.set('');
    this.chargement.set(true);
    const id = this.trajetId;
    this.api.getRendezVous(id).subscribe({
      next: (points) => {
        if (this.trajetId !== id) return;
        this.points.set(points);
        this.charge.set(true);
        this.chargement.set(false);
      },
      error: () => {
        if (this.trajetId !== id) return;
        this.message.set(
          'Accès réservé au responsable, au chauffeur, aux voyageurs confirmés et aux administrateurs autorisés.',
        );
        this.chargement.set(false);
      },
    });
  }
  copierPoint(point: PointTrajet | null, ville: string): Promise<void> {
    return this.copierTexte([point?.lieu, this.localisation(point, ville)].filter(Boolean).join(' · '));
  }

  copier(): Promise<void> {
    const points = this.points();
    return this.copierTexte(
      [points?.depart?.lieu, points?.arrivee?.lieu].filter(Boolean).join(' → '),
    );
  }

  private async copierTexte(texte: string): Promise<void> {
    try {
      await navigator.clipboard.writeText(texte);
      this.message.set('Copié dans le presse-papiers.');
    } catch {
      this.message.set('Sélectionnez le texte des lieux pour le copier.');
    }
  }
}
