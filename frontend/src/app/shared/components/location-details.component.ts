import { LanguageService } from '../../core/i18n/language.service';
import { Component, Input, OnChanges, SimpleChanges, inject } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatAutocompleteModule } from '@angular/material/autocomplete';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { VilleOption } from '../models/trajet.model';
import { LieuReel, lieuVerifie, lieuxDe, rechercherLieux } from '../models/lieux-rendez-vous';
import { CatalogueLieuxService } from '../../core/api/catalogue-lieux.service';
import { PointTrajet } from '../models/geographie.model';

const texte = Validators.pattern(/^[^<>\x00-\x1f\x7f]*$/);
export function pointTrajetForm() {
  return new FormGroup({
    communePrecision: new FormControl('', { nonNullable: true }),
    zone: new FormControl('', {
      nonNullable: true,
      validators: [Validators.maxLength(120), texte],
    }),
    lieu: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.pattern(/\S/), Validators.maxLength(200), texte],
    }),
    instructions: new FormControl('', {
      nonNullable: true,
      validators: [Validators.maxLength(500), texte],
    }),
  });
}

export function lirePointTrajet(formulaire: ReturnType<typeof pointTrajetForm>): PointTrajet {
  const point = formulaire.getRawValue();
  return { ...point, communePrecision: point.communePrecision || null };
}

@Component({
  selector: 'app-location-details',
  standalone: true,
  imports: [
    ReactiveFormsModule, MatFormFieldModule, MatInputModule, MatSelectModule,
    MatAutocompleteModule, MatButtonModule,
  ],
  styles: [
    `
      :host {
        display: block;
        min-width: 0;
      }
      fieldset {
        border: 1px solid var(--ui-border);
        border-radius: 16px;
        padding: 1.25rem;
        min-width: 0;
      }
      legend {
        padding: 0 0.5rem;
        font-weight: 700;
      }
      mat-form-field {
        width: 100%;
        margin-top: 0.5rem;
      }
      .help {
        font-size: 0.875rem;
        color: var(--ui-text-secondary);
      }
      .reperes { display: grid; gap: .45rem; margin-block: .4rem 1rem; }
      .repere {
        display: grid; gap: .18rem; padding: .65rem .85rem; text-align: start;
        border: 1px solid var(--ui-border); border-radius: .75rem; background: transparent;
        font: inherit; color: inherit; cursor: pointer; overflow-wrap: anywhere;
      }
      .repere:hover, .repere:focus-visible { border-color: var(--ui-primary); }
      .repere strong { color: var(--ui-primary-strong); }
      .erreur { color: var(--mat-sys-error); font-size: .875rem; }
    `,
  ],
  template: `
    <fieldset [formGroup]="group">
      <legend>{{ title }}</legend>
      @if (destination === 'ABIDJAN') {
        <mat-form-field appearance="outline"
          ><mat-label>Commune du district</mat-label>
          <mat-select formControlName="communePrecision" (selectionChange)="changerCommune()"
            ><mat-option value="">Non précisée</mat-option>
            @for (commune of communes; track commune.code) {
              <mat-option [value]="commune.code">{{ commune.libelle }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
      }
      @if (group.controls.lieu.value && !selection()) {
        <p class="help">Lieu enregistré : {{ group.controls.lieu.value }} {{ group.controls.zone.value }}</p>
      }
      @if (destination && catalogue.indisponible()) {
        <p class="erreur" role="alert">Catalogue indisponible. Réessayez pour sélectionner un lieu.</p>
        <button mat-button type="button" (click)="catalogue.charger()">Réessayer</button>
      } @else if (lieux().length) {
        <mat-form-field appearance="outline">
          <mat-label>Quartier, secteur ou village</mat-label>
          <mat-select [value]="zoneFiltre()" (selectionChange)="changerZone($event.value)">
            <mat-option value="">Toutes les zones</mat-option>
            @for (zone of zones(); track zone) {
              <mat-option [value]="zone">{{ zone }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>{{ title === 'Départ' ? 'Rechercher le lieu de départ' : 'Rechercher le lieu d’arrivée' }}</mat-label>
          <input matInput [value]="recherche ?? selection()?.nom ?? ''" [matAutocomplete]="suggestions"
            [attr.aria-invalid]="erreurLieu()" (input)="chercher($any($event.target).value)" maxlength="200" />
          <mat-autocomplete #suggestions="matAutocomplete" [displayWith]="afficherNom"
            (optionSelected)="choisir($event.option.value)">
            @for (lieu of resultats(); track lieu.id) {
              <mat-option [value]="lieu">{{ lieu.nom }} · {{ lieu.type }}</mat-option>
            } @empty {
              <mat-option disabled>Aucun lieu dans cette sélection</mat-option>
            }
          </mat-autocomplete>
        </mat-form-field>
        @if (!selection() && resultats().length) {
          <div class="reperes">
            <strong>{{ language.t(title === 'Départ' ? 'locations.pickup' : 'locations.dropoff') }}</strong>
            @for (lieu of resultats(); track lieu.id) {
              <button type="button" class="repere" (click)="choisir(lieu)">
                <strong>{{ lieu.nom }}</strong>
                <span class="help">{{ lieu.adresse || lieu.zone }} · {{ lieu.commune || lieu.ville }}</span>
              </button>
            }
          </div>
        }
        @if (selection(); as point) {
          <p class="help">{{ point.adresse || point.zone }} · {{ point.commune || point.ville }}</p>
          <p class="help">Lieu du catalogue · <a href="https://www.openstreetmap.org/copyright">© OpenStreetMap</a></p>
        }
      } @else if (destination && (destination !== 'ABIDJAN' || group.controls.communePrecision.value)) {
        <p class="help" role="status">Chargement des lieux…</p>
      }
      @if (destination === 'ABIDJAN' && !group.controls.communePrecision.value && !group.controls.lieu.value) {
        <p class="help">Sélectionnez une commune pour afficher les lieux disponibles.</p>
      }
      @if (!catalogue.indisponible() && !selection() && erreurLieu()) {
        <p class="erreur" role="alert">Sélectionnez un lieu dans le catalogue.</p>
      }
      <mat-form-field appearance="outline"
        ><mat-label>Instructions complémentaires</mat-label>
        <textarea matInput formControlName="instructions" maxlength="500" rows="2"></textarea>
        <mat-hint>Facultatif, 500 caractères maximum.</mat-hint>
        <mat-error>Vérifiez les instructions.</mat-error>
      </mat-form-field>
    </fieldset>
  `,
})
export class LocationDetailsComponent implements OnChanges {
  readonly language = inject(LanguageService);
  readonly catalogue = inject(CatalogueLieuxService);
  @Input({ required: true }) group!: ReturnType<typeof pointTrajetForm>;
  @Input() title = 'Départ';
  @Input() destination = '';
  @Input() communes: VilleOption[] = [];

  recherche: string | null = null;
  readonly afficherNom = (lieu?: LieuReel): string => lieu?.nom ?? '';

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['destination'] || changes['group']) {
      this.recherche = null;
      if (this.destination) this.catalogue.charger();
    }
  }

  lieux(): readonly LieuReel[] {
    return lieuxDe(this.catalogue.lieux(), this.destination, this.group.controls.communePrecision.value);
  }

  zones(): string[] {
    return [...new Set(this.lieux().map((lieu) => lieu.zone))];
  }

  zoneFiltre(): string {
    return this.group.controls.lieu.value && !this.selection() ? '' : this.group.controls.zone.value;
  }

  resultats(): readonly LieuReel[] {
    return rechercherLieux(this.lieux(), this.recherche ?? '', this.zoneFiltre());
  }

  selection(): LieuReel | undefined {
    return lieuVerifie(this.catalogue.lieux(), this.destination, this.group.getRawValue());
  }

  erreurLieu(): boolean {
    const lieu = this.group.controls.lieu;
    return lieu.touched && lieu.invalid;
  }

  changerCommune(): void {
    this.changerZone('');
    this.group.controls.instructions.reset();
  }

  changerZone(zone: string): void {
    this.group.controls.zone.setValue(zone);
    this.group.controls.lieu.reset();
    this.recherche = null;
  }

  chercher(texte: string): void {
    if (this.group.controls.lieu.value && !this.selection()) this.group.controls.zone.reset();
    this.recherche = texte;
    this.group.controls.lieu.setValue('');
  }

  choisir(lieu: LieuReel): void {
    this.group.patchValue({ zone: lieu.zone, lieu: lieu.nom });
    this.recherche = null;
  }
}
