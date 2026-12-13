import { Component, Input, OnChanges, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatSelectModule } from '@angular/material/select';
import { LocationDetailsComponent, pointTrajetForm } from './location-details.component';
import { TrajetsApiService } from '../../core/api/trajets-api.service';
import { TrajetResponse, VilleOption } from '../models/trajet.model';
import { GeographieTrajet, TypeDeplacement, modeDestination } from '../models/geographie.model';

@Component({
  selector: 'app-trajet-localisation-editor',
  standalone: true,
  imports: [
    ReactiveFormsModule,
    MatCheckboxModule,
    MatFormFieldModule,
    MatSelectModule,
    LocationDetailsComponent,
  ],
  styles: [
    `
      :host {
        display: block;
        min-width: 0;
      }
      .points {
        display: grid;
        grid-template-columns: repeat(2, minmax(0, 1fr));
        gap: 1rem;
      }
      mat-form-field {
        width: 100%;
      }
      @media (max-width: 768px) {
        .points {
          grid-template-columns: 1fr;
        }
      }
    `,
  ],
  template: `
    <mat-checkbox [checked]="actif()" [disabled]="!charge()" (change)="actif.set($event.checked)"
      >Compléter ou modifier les points de rendez-vous</mat-checkbox
    >
    @if (erreur()) {
      <p role="alert">{{ erreur() }}</p>
    }
    @if (actif()) {
      <div [formGroup]="form">
        <mat-form-field appearance="outline"
          ><mat-label>Type de déplacement</mat-label
          ><mat-select formControlName="typeDeplacement" (selectionChange)="changerMode()"
            ><mat-option value="DISTRICT_ABIDJAN">District autonome d’Abidjan</mat-option
            ><mat-option value="INTERURBAIN">Interurbain</mat-option></mat-select
          ></mat-form-field
        >
        <div class="points">
          <div>
            <mat-form-field appearance="outline"
              ><mat-label>Départ</mat-label
              ><mat-select
                formControlName="villeDepart"
                (selectionChange)="form.controls.depart.reset()"
              >
                @for (ville of destinations(); track ville.code) {
                  <mat-option [value]="ville.code">{{ ville.libelle }}</mat-option>
                }
              </mat-select></mat-form-field
            ><app-location-details
              title="Départ"
              [group]="form.controls.depart"
              [abidjan]="form.controls.villeDepart.value === 'ABIDJAN'"
              [communes]="communes()"
            />
          </div>
          <div>
            <mat-form-field appearance="outline"
              ><mat-label>Arrivée</mat-label
              ><mat-select
                formControlName="villeArrivee"
                (selectionChange)="form.controls.arrivee.reset()"
              >
                @for (ville of destinations(); track ville.code) {
                  <mat-option [value]="ville.code">{{ ville.libelle }}</mat-option>
                }
              </mat-select></mat-form-field
            ><app-location-details
              title="Arrivée"
              [group]="form.controls.arrivee"
              [abidjan]="form.controls.villeArrivee.value === 'ABIDJAN'"
              [communes]="communes()"
            />
          </div>
        </div>
      </div>
    }
  `,
})
export class TrajetLocalisationEditorComponent implements OnChanges {
  @Input({ required: true }) trajet!: TrajetResponse;
  private readonly api = inject(TrajetsApiService);
  readonly actif = signal(false);
  readonly charge = signal(false);
  readonly erreur = signal('');
  readonly catalogue = signal<VilleOption[]>([]);
  readonly form = new FormGroup({
    typeDeplacement: new FormControl<TypeDeplacement>('DISTRICT_ABIDJAN', { nonNullable: true }),
    villeDepart: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    villeArrivee: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    depart: pointTrajetForm(),
    arrivee: pointTrajetForm(),
  });
  constructor() {
    this.api
      .getVilles()
      .subscribe({
        next: (villes) => this.catalogue.set(villes),
        error: () => this.erreur.set('Catalogue indisponible.'),
      });
  }
  ngOnChanges(): void {
    this.erreur.set('');
    this.actif.set(false);
    this.charge.set(false);
    const id = this.trajet.id;
    this.form.reset({
      villeDepart: this.trajet.villeDepart ?? '',
      villeArrivee: this.trajet.villeArrivee ?? '',
      typeDeplacement: this.trajet.geographie?.typeDeplacement ?? 'DISTRICT_ABIDJAN',
    });
    this.api.getRendezVous(id).subscribe({
      next: (points) => {
        if (this.trajet.id !== id) return;
        this.form.patchValue({
          typeDeplacement: points.typeDeplacement ?? this.form.controls.typeDeplacement.value,
          depart: {
            ...points.depart,
            communePrecision: points.depart?.communePrecision ?? '',
            zone: points.depart?.zone ?? '',
            lieu: points.depart?.lieu ?? '',
            instructions: points.depart?.instructions ?? '',
          },
          arrivee: {
            ...points.arrivee,
            communePrecision: points.arrivee?.communePrecision ?? '',
            zone: points.arrivee?.zone ?? '',
            lieu: points.arrivee?.lieu ?? '',
            instructions: points.arrivee?.instructions ?? '',
          },
        });
        this.charge.set(true);
      },
      error: () => this.erreur.set('Les points existants ne peuvent pas être chargés.'),
    });
  }
  communes(): VilleOption[] {
    return this.catalogue().filter((v) => modeDestination(v) === 'DISTRICT_ABIDJAN');
  }
  destinations(): VilleOption[] {
    return this.catalogue().filter(
      (v) => modeDestination(v) === this.form.controls.typeDeplacement.value,
    );
  }
  changerMode(): void {
    for (const nom of ['villeDepart', 'villeArrivee'] as const)
      if (!this.destinations().some((v) => v.code === this.form.controls[nom].value))
        this.form.controls[nom].reset();
    this.form.controls.depart.reset();
    this.form.controls.arrivee.reset();
  }
  modification(): {
    villeDepart: string;
    villeArrivee: string;
    geographie: GeographieTrajet;
  } | null {
    if (!this.actif()) return null;
    this.form.markAllAsTouched();
    if (
      this.form.invalid ||
      this.form.controls.villeDepart.value === this.form.controls.villeArrivee.value
    ) {
      this.erreur.set('Complétez deux points distincts avec leurs lieux exacts.');
      return null;
    }
    const v = this.form.getRawValue();
    return {
      villeDepart: v.villeDepart,
      villeArrivee: v.villeArrivee,
      geographie: {
        typeDeplacement: v.typeDeplacement,
        depart: { ...v.depart, communePrecision: v.depart.communePrecision || null },
        arrivee: { ...v.arrivee, communePrecision: v.arrivee.communePrecision || null },
      },
    };
  }
}
