import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { LieuReel } from '../../shared/models/lieux-rendez-vous';
import { apiUrl } from './api-url';

@Injectable({ providedIn: 'root' })
export class CatalogueLieuxService {
  private readonly http = inject(HttpClient);
  private readonly donnees = signal<readonly LieuReel[]>([]);
  private readonly etat = signal<'initial' | 'chargement' | 'pret' | 'erreur'>('initial');
  readonly lieux = this.donnees.asReadonly();
  readonly indisponible = computed(() => this.etat() === 'erreur');

  charger(): void {
    if (this.etat() === 'chargement' || this.etat() === 'pret') return;
    this.etat.set('chargement');
    this.http.get<readonly LieuReel[]>(apiUrl('/trajets/lieux')).subscribe({
      next: (lieux) => {
        this.donnees.set(lieux);
        this.etat.set('pret');
      },
      error: () => this.etat.set('erreur'),
    });
  }
}
