import { CommonModule } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { TrajetsApiService } from '../../../core/api/trajets-api.service';
import { VoyageursApiService } from '../../../core/api/voyageurs-api.service';
import { ReservationsApiService } from '../../../core/api/reservations-api.service';
import { AgencesApiService } from '../../../core/api/agences-api.service';
import { VehiculesApiService } from '../../../core/api/vehicules-api.service';
import { AdminSessionService } from '../../../core/auth/admin-session.service';
import { LanguageService } from '../../../core/i18n/language.service';
import { TrajetResponse } from '../../../shared/models/trajet.model';
import { VoyageurResponse } from '../../../shared/models/voyageur.model';
import { AgenceResponse, VehiculeResponse } from '../../../shared/models/agence-vehicule.model';
import { extractApiErrorMessage } from '../../../shared/utils/api-error.util';

@Component({
  selector: 'app-admin-home-page',
  standalone: true,
  imports: [CommonModule, RouterLink, MatCardModule, MatButtonModule, MatProgressSpinnerModule],
  templateUrl: './admin-home.page.html',
  styleUrl: './admin-home.page.scss',
})
export class AdminHomePage {
  private readonly trajetsApi = inject(TrajetsApiService);
  private readonly voyageursApi = inject(VoyageursApiService);
  private readonly reservationsApi = inject(ReservationsApiService);
  private readonly agencesApi = inject(AgencesApiService);
  private readonly vehiculesApi = inject(VehiculesApiService);
  readonly adminSession = inject(AdminSessionService);
  readonly language = inject(LanguageService);

  readonly loading = signal(false);
  readonly errorMessage = signal('');
  readonly trajets = signal<TrajetResponse[]>([]);
  readonly voyageurs = signal<VoyageurResponse[]>([]);
  readonly statistiques = signal({ total: 0, enAttente: 0, recettes: 0 });
  readonly agences = signal<AgenceResponse[]>([]);
  readonly vehicules = signal<VehiculeResponse[]>([]);

  readonly completeTrajetsCount = computed(
    () => this.trajets().filter((trajet) => trajet.statut === 'COMPLET').length,
  );
  readonly occupancyByAgence = computed(() => {
    const map = new Map<string, number>();
    this.trajets().forEach((trajet) =>
      map.set(trajet.agenceNom, (map.get(trajet.agenceNom) ?? 0) + 1),
    );
    return Array.from(map.entries()).map(([agence, count]) => ({ agence, count }));
  });

  constructor() {
    this.loadDashboard();
  }

  // Charge les indicateurs du tableau de bord selon le périmètre autorisé.
  loadDashboard(): void {
    this.loading.set(true);
    this.errorMessage.set('');

    forkJoin({
      statistiques: this.reservationsApi.statistiques(),
      trajets: this.trajetsApi.getAll(),
      voyageurs: this.voyageursApi.getAll(),
      agences: this.agencesApi.getAll(),
      vehicules: this.vehiculesApi.getAll(),
    }).subscribe({
      next: ({ statistiques, trajets, voyageurs, agences, vehicules }) => {
        const filteredAgences = this.filterAgences(agences);
        const filteredVehicules = this.filterVehicules(vehicules);
        const filteredVoyageurs = this.filterVoyageurs(voyageurs);
        const filteredTrajets = this.filterTrajets(trajets, filteredAgences);

        this.agences.set(filteredAgences);
        this.vehicules.set(filteredVehicules);
        this.voyageurs.set(filteredVoyageurs);
        this.trajets.set(filteredTrajets);

        this.statistiques.set(statistiques);
        this.loading.set(false);
      },
      error: (error) => {
        this.loading.set(false);
        this.errorMessage.set(
          extractApiErrorMessage(error, this.language.t('admin.home.dashboardLoadError'), (key) =>
            this.language.t(key),
          ),
        );
      },
    });
  }

  private filterAgences(agences: AgenceResponse[]): AgenceResponse[] {
    const agenceId = this.adminSession.agenceId();
    if (this.adminSession.isGlobalAdmin() || !agenceId) {
      return agences;
    }
    return agences.filter((agence) => agence.id === agenceId);
  }

  private filterVehicules(vehicules: VehiculeResponse[]): VehiculeResponse[] {
    const agenceId = this.adminSession.agenceId();
    if (this.adminSession.isGlobalAdmin() || !agenceId) {
      return vehicules;
    }
    return vehicules.filter((vehicule) => vehicule.agenceId === agenceId);
  }

  private filterVoyageurs(voyageurs: VoyageurResponse[]): VoyageurResponse[] {
    const agenceId = this.adminSession.agenceId();
    if (this.adminSession.isGlobalAdmin() || !agenceId) {
      return voyageurs;
    }
    return voyageurs.filter(
      (voyageur) => voyageur.agenceId === agenceId || voyageur.agenceId === null,
    );
  }

  private filterTrajets(trajets: TrajetResponse[], agences: AgenceResponse[]): TrajetResponse[] {
    if (this.adminSession.isGlobalAdmin()) {
      return trajets;
    }

    const agenceIds = new Set(agences.map((agence) => agence.id));
    return trajets.filter((trajet) => trajet.agenceId != null && agenceIds.has(trajet.agenceId));
  }
}
