import { MembershipPlansComponent } from '../components/membership-plans.component';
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
    MembershipPlansComponent,

  ],
  templateUrl: './landing.page.html',
  styleUrl: './landing.page.scss',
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
