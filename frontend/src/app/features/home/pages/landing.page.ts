import { LanguageService } from '../../../core/i18n/language.service';
import { Component, ViewChild, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { TrajetsApiService } from '../../../core/api/trajets-api.service';
import { AgencesApiService } from '../../../core/api/agences-api.service';
import { AgenceResponse } from '../../../shared/models/agence-vehicule.model';
import { VoyageurSessionService } from '../../../core/auth/voyageur-session.service';
import { TrajetSearchComponent } from '../../../shared/components/trajet-search.component';
import { TrajetCardComponent } from '../../../shared/components/trajet-card.component';
import { RechercheTrajet, TrajetResponse } from '../../../shared/models/trajet.model';
import { CarHeroCarouselComponent } from '../../../shared/components/car-hero-carousel.component';


@Component({
  selector: 'app-landing-page',
  standalone: true,
  imports: [
    RouterLink,
    MatButtonModule,
    MatProgressSpinnerModule,
    TrajetSearchComponent,
    TrajetCardComponent,
    CarHeroCarouselComponent,

  ],
  template: `
    <app-car-hero-carousel />
    <div class="content">
      <div id="recherche" tabindex="-1" class="search-panel"><app-trajet-search (recherche)="rechercher($event)" /></div>
      <section class="benefits" [attr.aria-label]="language.t('benefits.label')">
        <article><span aria-hidden="true">✓</span><div><h2>{{ language.t('benefits.driverTitle') }}</h2><p>{{ language.t('benefits.driverBody') }}</p></div></article>
        <article><span aria-hidden="true">FCFA</span><div><h2>{{ language.t('benefits.priceTitle') }}</h2><p>{{ language.t('benefits.priceBody') }}</p></div></article>
        <article><span aria-hidden="true">↗</span><div><h2>{{ language.t('benefits.simpleTitle') }}</h2><p>{{ language.t('benefits.simpleBody') }}</p></div></article>
      </section>
      <section id="trajets" class="available" aria-labelledby="available-title">
        <div class="section-title">
          <div>
            <p class="eyebrow">{{ language.t('transport.onRoad') }}</p>
            <h2 id="available-title">{{ language.t('transport.find') }}</h2>
          </div>
          <span>{{ language.t('transport.paymentDemo') }}</span>
        </div>
        @if (loading()) {
          <div class="loading" role="status">
            <mat-spinner
              [attr.aria-label]="language.t('transport.searching')"
              diameter="28"
            /><span>{{ language.t('transport.searching') }}</span>
          </div>
        }
        @if (erreur()) {
          <p class="status-error" role="alert">{{ erreur() }}</p>
          <button mat-stroked-button (click)="rechercher(derniereRecherche)">
            {{ language.t('transport.retry') }}
          </button>
        }
        <div class="trip-grid">
          @for (trajet of trajets(); track trajet.id) {
            <app-trajet-card [trajet]="trajet" (reservationDemandee)="reserver()" />
          }
        </div>
        @if (!loading() && !erreur() && !trajets().length) {
          <div class="empty">
            <h3>{{ language.t('transport.noRides') }}</h3>
            <p>{{ language.t('transport.tryOther') }}</p>
          </div>
        }
      </section>

      <!-- Bannière animée ultra-légère SVG / CSS pur -->
      <section id="destinations" class="destination-section">
        <p class="eyebrow">{{ language.t('transport.ivoire') }}</p>
        <h2>{{ language.locale() === 'fr' ? 'Découvrez la Côte d’Ivoire' : 'Discover Côte d’Ivoire' }}</h2>
        <div class="destination-grid">
          @for (destination of destinations; track destination.code) {
            <button type="button" class="destination-card" (click)="rechercher({arrivee: destination.code, typeDeplacement: 'INTERURBAIN'})">
              <img [src]="'images/hero/' + destination.image + '.webp'" [alt]="destination.subject" width="640" height="426" loading="lazy" decoding="async" />
              <span><span aria-hidden="true">↗</span><strong>{{ destination.name }}</strong><small>{{ destination.subject }}</small></span>
            </button>
          }
        </div>
        <p class="photo-attributions"><a href="https://commons.wikimedia.org/wiki/File:Mont_KORHOGO.jpg" target="_blank" rel="noopener noreferrer">Mont Korhogo · Yaomathurin</a> · <a href="https://commons.wikimedia.org/wiki/File:Grand_Bassam,_Ivory_Coast.jpg" target="_blank" rel="noopener noreferrer">Grand-Bassam · Kateregga1</a> · <a href="https://creativecommons.org/licenses/by-sa/4.0/">CC BY-SA 4.0</a> · WebP</p>
      </section>
      @if (agences().length) {
        <section class="agency-section" id="agences">
          <h2>{{ language.locale() === 'fr' ? 'Un réseau d’agences à vos côtés' : 'Agencies by your side' }}</h2>
          <div class="agency-grid">
            @for (agence of agences(); track agence.id) {
              <article><h3>{{ agence.nom }}</h3><p>{{ agence.heureOuverture.slice(0,5) }} – {{ agence.heureFermeture.slice(0,5) }}</p></article>
            }
          </div>
        </section>
      }

      <section class="popular">
        <p class="eyebrow">{{ language.t('transport.ivoire') }}</p>
        <h2>{{ language.t('transport.popular') }}</h2>
        <p>{{ language.t('transport.suggestions') }}</p>
        <div class="popular-grid">
          <button (click)="rechercher({ depart: 'YOPOUGON', arrivee: 'PLATEAU', typeDeplacement: 'DISTRICT_ABIDJAN' })">
            Yopougon <span>→</span> Plateau
          </button>
          <button (click)="rechercher({ depart: 'ABOBO', arrivee: 'PLATEAU', typeDeplacement: 'DISTRICT_ABIDJAN' })">
            Abobo <span>→</span> Plateau
          </button>
          <button (click)="rechercher({ depart: 'COCODY', arrivee: 'PLATEAU', typeDeplacement: 'DISTRICT_ABIDJAN' })">
            Cocody <span>→</span> Plateau
          </button>
          <button (click)="rechercher({ depart: 'PLATEAU', arrivee: 'ADJAME', typeDeplacement: 'DISTRICT_ABIDJAN' })">
            Plateau <span>→</span> Adjamé
          </button>
          <button (click)="rechercher({ depart: 'ADJAME', arrivee: 'PLATEAU', typeDeplacement: 'DISTRICT_ABIDJAN' })">
            Adjamé <span>→</span> Plateau
          </button>
          <button (click)="rechercher({ depart: 'PLATEAU', arrivee: 'MARCORY', typeDeplacement: 'DISTRICT_ABIDJAN' })">
            Plateau <span>→</span> {{ language.t('ui.marcory') }}
          </button>
        </div>
      </section>
      <section id="fonctionnement" class="how">
        <p class="eyebrow">{{ language.t('transport.withYou') }}</p>
        <h2>{{ language.t('transport.how') }}</h2>
        <div class="steps">
          <article>
            <h3>{{ language.t('transport.findStep') }}</h3>
            <p>{{ language.t('transport.findBody') }}</p>
          </article>
          <article>
            <h3>{{ language.t('transport.payStep') }}</h3>
            <p>{{ language.t('transport.payBody') }}</p>
          </article>
          <article>
            <h3>{{ language.t('transport.travelStep') }}</h3>
            <p>{{ language.t('transport.travelBody') }}</p>
          </article>
        </div>
      </section>
      <section class="driver-call">
        <div>
          <h2>{{ language.t('transport.shareWheel') }}</h2>
          <p>{{ language.t('transport.driverBody') }}</p>
        </div>
        <a mat-flat-button routerLink="/voyageur">{{ language.t('transport.myArea') }}</a>
      </section>
    </div>
  `,
  styles: [
    `
      :host {
        display: block;
      }
      .destination-section, .agency-section { padding-top: var(--ui-space-section); }
      .destination-grid { display: grid; grid-template-columns: repeat(3,minmax(0,1fr)); gap: 1.25rem; }
      .destination-card { text-align: left; padding: 0; overflow: hidden; background: var(--ui-navy); border-radius: var(--ui-radius); cursor: pointer;
        position:relative; isolation:isolate; display:grid; align-items:end; min-height:15rem; border:0; }
      .destination-card img { width:100%; object-fit:cover; position:absolute; inset:0; height:100%; transition:transform .45s ease; z-index:-1; }
      .destination-card > span { display:block; padding:4rem 1.25rem 1.4rem; color:white; background:linear-gradient(transparent,#071b32ed 55%); }
      .destination-section > h2 { margin-bottom:1.25rem; }
      .destination-card > span > span { float:right; border:1px solid #ffffff99; border-radius:50%; padding:.45rem .7rem; }
      @media (hover:hover) and (prefers-reduced-motion:no-preference) {
        .destination-card:hover img { transform:scale(1.055); }
      }
      .destination-card strong, .destination-card small { display: block; }
      .destination-card strong { font-size: 1.4rem; letter-spacing:-.03em; }
      .destination-card small { margin-top: .5rem; color: #e1fff3; }
      .agency-grid { display: grid; grid-template-columns: repeat(auto-fit,minmax(min(100%,210px),1fr)); gap: 1rem; }
      .agency-grid article { border-top: 2px solid var(--ui-primary); padding: 1rem; background: var(--ui-surface-subtle); border-radius: 0 0 12px 12px; }
      .agency-grid h3 { font-size: 1rem; }
      .agency-grid p { color: var(--ui-text); font-size: .88rem; }
      @media(max-width: 900px) { .destination-grid { grid-template-columns: repeat(2,minmax(0,1fr)); } }
      @media(max-width: 430px) { .destination-grid { grid-template-columns: 1fr; } }
      .content { width: min(1312px, calc(100% - var(--space-gutter) * 2)); margin-inline: auto; }
      .eyebrow {
        font-size: 0.72rem;
        font-weight: 750;
        letter-spacing: 0.13em;
        color: var(--ui-teal-strong);
        text-transform: uppercase;
        margin: 0 0 1rem;
      }
      .search-panel {
        position: relative;
        z-index: 1;
        padding: clamp(1rem, 2.8vw, 2rem);
        margin-top: -2.55rem;
        border: 1px solid var(--ui-border);
        background: var(--ui-surface);
        border-radius: var(--ui-radius-large);
        box-shadow: var(--ui-shadow-raised);
      }
      .available,
      .popular,
      .how {
        padding-top: var(--ui-space-section);
      }
      .benefits { display: grid; grid-template-columns: repeat(3, minmax(0,1fr)); gap: 1.5rem; padding-block: 2.3rem; border-bottom: 1px solid var(--ui-border); }
      .benefits article { display: flex; gap: 1rem; align-items: start; }
      .benefits article > span { display: grid; place-items: center; width: 44px; min-width: 44px; height: 44px; border-radius: 14px; background: var(--ui-teal-soft); color: var(--ui-primary-strong); font-weight: 750; }
      .benefits h2 { font-size: 1rem; margin: 0 0 .5rem; letter-spacing: -.015em; }
      .benefits p { font-size: .9rem; color: var(--ui-text-secondary); margin: 0; }
      .section-title {
        display: flex;
        align-items: end;
        justify-content: space-between;
        flex-wrap: wrap;
        gap: 1rem;
        margin-bottom: 1.5rem;
      }
      .section-title h2 {
        margin: 0;
      }
      .section-title > span {
        font-size: 0.8rem;
        color: var(--ui-text-secondary);
      }
      .section-title .eyebrow {
        margin-bottom: 0.5rem;
      }
      .trip-grid {
        display: grid;
        grid-template-columns: repeat(3, minmax(0, 1fr));
        gap: 1.25rem;
      }
      .empty {
        padding: 3rem 1.5rem;
        border: 1px dashed var(--ui-border);
        border-radius: var(--ui-radius);
        background: var(--ui-surface);
        text-align: center;
      }
      .empty p,
      .steps p,
      .popular > p {
        color: var(--ui-text-secondary);
        line-height: 1.8;
      }
      .loading {
        display: flex;
        align-items: center;
        gap: 1rem;
        padding: 2rem;
      }
      .popular-grid {
        display: grid;
        grid-template-columns: repeat(3, minmax(0, 1fr));
        gap: 1rem;
      }
      .popular-grid button {
        display: flex;
        justify-content: space-between;
        gap: 0.5rem;
        align-items: center;
        padding: 1.15rem;
        min-height: 64px;
        border: 1px solid var(--ui-border);
        border-radius: var(--ui-radius-button);
        background: var(--ui-surface);
        color: var(--ui-navy);
        font-weight: 650;
        cursor: pointer;
        text-align: left;
        transition: background var(--ui-motion), border-color var(--ui-motion);
      }
      .popular-grid button:hover:not(:disabled) {
        border-color: var(--ui-primary);
        color: var(--ui-primary-strong);
        background: var(--ui-primary-soft);
      }
      .popular-grid span {
        color: var(--ui-teal-strong);
      }
      .steps {
        display: grid;
        grid-template-columns: repeat(3, minmax(0, 1fr));
        gap: 1.25rem;
      }
      .steps article {
        padding: 1.75rem;
        background: var(--ui-surface);
        border: 1px solid var(--ui-border);
        border-top: 3px solid var(--color-accent);
        border-radius: var(--ui-radius);
      }
      .steps h3 {
        font-size: 1.1rem;
        margin: 0 0 0.75rem;
      }
      .steps p {
        font-size: 0.9rem;
        margin: 0;
      }
      .driver-call {
        display: flex;
        justify-content: space-between;
        align-items: center;
        flex-wrap: wrap;
        gap: 1.5rem;
        margin: 4rem 0 1rem;
        padding: 2.5rem;
        border-radius: 20px;
        color: var(--ui-surface);
        background: var(--ui-navy);
      }
      .driver-call h2 {
        margin-top: 0;
      }
      .driver-call p {
        color: var(--ui-surface);
        margin-bottom: 0;
      }
      @media (max-width: 1000px) {
        .trip-grid,
        .popular-grid {
          grid-template-columns: repeat(2, minmax(0, 1fr));
        }

        .steps {
          gap: 1rem;
        }
        .steps article {
          padding: 1.25rem;
        }
      }
      @media (max-width: 720px) {
        .search-panel {
          padding: 1rem;
          margin-top: -1.35rem;
        }
        .trip-grid,
        .popular-grid,
        .steps,
        .benefits {
          grid-template-columns: 1fr;
        }
        .available,
        .popular,
        .how {
          padding-top: 2.5rem;
        }
        .driver-call {
          padding: 1.5rem;
          margin-top: 2.5rem;
        }
      }
    `,
  ],
})
export class LandingPage {
  @ViewChild(TrajetSearchComponent) searchForm?: TrajetSearchComponent;
  readonly language = inject(LanguageService);
  private readonly api = inject(TrajetsApiService);
  private readonly agencesApi = inject(AgencesApiService);
  readonly agences = signal<AgenceResponse[]>([]);
  readonly destinations = [
    {code:'ABIDJAN', name:'Abidjan', subject:'Plateau', image:'abidjan-plateau'},
    {code:'YAMOUSSOUKRO', name:'Yamoussoukro', subject:'Mairie de Yamoussoukro', image:'yamoussoukro'},
    {code:'BOUAKE', name:'Bouaké', subject:'Bouaké', image:'bouake'},
    {code:'SAN_PEDRO', name:'San-Pédro', subject:'Port de San-Pédro', image:'san-pedro'},
    {code:'KORHOGO', name:'Korhogo', subject:'Mont Korhogo', image:'korhogo'},
    {code:'GRAND_BASSAM', name:'Grand-Bassam', subject:'Grand-Bassam', image:'grand-bassam'},
  ];
  private readonly router = inject(Router);
  private readonly session = inject(VoyageurSessionService);
  readonly trajets = signal<TrajetResponse[]>([]);
  readonly loading = signal(false);
  readonly erreur = signal('');
  derniereRecherche: RechercheTrajet = {};
  constructor() {
    this.rechercher({});
    this.agencesApi.getAll().subscribe({next: agences => this.agences.set(agences), error: () => this.agences.set([])});
  }
  // Applique les critères de départ, d’arrivée et de date au catalogue public.
  rechercher(filtres: RechercheTrajet): void {
    const mode = filtres.typeDeplacement;
    if (mode === 'DISTRICT_ABIDJAN' || mode === 'INTERURBAIN') {
      this.searchForm?.form.patchValue({typeDeplacement: mode, depart: filtres.depart ?? '',
        arrivee: filtres.arrivee ?? '', date: filtres.date ?? ''}, {emitEvent: false});
    }
    this.derniereRecherche = filtres;
    this.loading.set(true);
    this.erreur.set('');
    this.trajets.set([]);
    this.api.getPublic(filtres).subscribe({
      next: (trajets) => {
        this.trajets.set(trajets);
        this.loading.set(false);
      },
      error: () => {
        this.erreur.set(this.language.t('ui.loadError'));
        this.loading.set(false);
      },
    });
  }
  // Oriente le visiteur vers le parcours de réservation du trajet choisi.
  reserver(): void {
    this.router.navigateByUrl(this.session.isAuthenticated() ? '/voyageur/trajets' : '/voyageur');
  }
}
