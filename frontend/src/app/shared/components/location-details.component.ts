import { Component, Input } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { VilleOption } from '../models/trajet.model';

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

@Component({
  selector: 'app-location-details',
  standalone: true,
  imports: [ReactiveFormsModule, MatFormFieldModule, MatInputModule, MatSelectModule],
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
    `,
  ],
  template: `
    <fieldset [formGroup]="group">
      <legend>{{ title }}</legend>
      @if (abidjan) {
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
      <mat-form-field appearance="outline"
        ><mat-label>Quartier, secteur ou village</mat-label>
        <input matInput formControlName="zone" maxlength="120" />
        <mat-hint>Zone générale, sans adresse privée.</mat-hint>
        <mat-error>Vérifiez la zone, 120 caractères maximum.</mat-error>
      </mat-form-field>
      <mat-form-field appearance="outline"
        ><mat-label>{{
          title === 'Départ' ? 'Lieu exact de départ' : 'Lieu exact d’arrivée'
        }}</mat-label>
        <input matInput formControlName="lieu" maxlength="200" />
        <mat-error>Indiquez un lieu identifiable, 200 caractères maximum.</mat-error>
      </mat-form-field>
      <p class="help">
        {{
          title === 'Départ'
            ? 'Indiquez un lieu facilement identifiable où les voyageurs pourront vous retrouver.'
            : 'Indiquez précisément l’endroit où les voyageurs seront déposés.'
        }}
      </p>
      <mat-form-field appearance="outline"
        ><mat-label>Instructions complémentaires</mat-label>
        <textarea matInput formControlName="instructions" maxlength="500" rows="2"></textarea>
        <mat-hint>Facultatif, 500 caractères maximum.</mat-hint>
        <mat-error>Vérifiez les instructions.</mat-error>
      </mat-form-field>
    </fieldset>
  `,
})
export class LocationDetailsComponent {
  @Input({ required: true }) group!: ReturnType<typeof pointTrajetForm>;
  @Input() title = 'Départ';
  @Input() abidjan = false;
  @Input() communes: VilleOption[] = [];
  changerCommune(): void {
    this.group.controls.zone.reset();
    this.group.controls.lieu.reset();
    this.group.controls.instructions.reset();
  }
}
