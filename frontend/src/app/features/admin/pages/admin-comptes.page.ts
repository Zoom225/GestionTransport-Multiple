import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ComptesApiService, Compte, Statut } from '../../../core/api/comptes-api.service';
import { LanguageService } from '../../../core/i18n/language.service';

@Component({
  selector: 'app-admin-comptes',
  standalone: true,
  imports: [RouterLink],
  styleUrl: './admin-comptes.page.scss',
  templateUrl: './admin-comptes.page.html',
})
export class AdminComptesPage {
  private readonly api = inject(ComptesApiService);
  readonly lang = inject(LanguageService);
  readonly en = computed(() => this.lang.locale() === 'en');
  readonly comptes = signal<Compte[]>([]);
  readonly statuts: Statut[] = ['ACTIF', 'DESACTIVE', 'EN_ATTENTE_ACTIVATION'];
  readonly filtre = signal('');
  readonly recherche = signal('');
  readonly charge = signal(false);
  readonly envoi = signal(false);
  readonly cible = signal<Compte | null>(null);
  readonly message = signal(this.en() ? 'Loading…' : 'Chargement…');
  readonly erreur = signal('');
  readonly visibles = computed(() => {
    const texte = this.recherche().trim().toLowerCase();
    return this.comptes().filter(c => (!this.filtre() || this.filtre() === c.statut)
      && [c.nom, c.identifiant, c.agence].some(v => v?.toLowerCase().includes(texte)));
  });

  constructor() {
    this.api.consulter().subscribe({
      next: comptes => { this.comptes.set(comptes); this.message.set(''); this.charge.set(true); },
      error: () => { this.message.set(''); this.erreur.set(this.en() ? 'Cannot load accounts.' : 'Chargement des comptes impossible.'); },
    });
  }

  libelle(statut: Statut) {
    if (statut === 'ACTIF') return this.en() ? 'Active' : 'Actif';
    if (statut === 'DESACTIVE') return this.en() ? 'Disabled' : 'Désactivé';
    return this.en() ? 'Pending activation' : 'En attente d’activation';
  }

  action(c: Compte) {
    return c.statut === 'ACTIF' ? (this.en() ? 'Disable' : 'Désactiver') : (this.en() ? 'Enable' : 'Réactiver');
  }

  // Applique le changement de statut du compte après confirmation.
  confirmer(c: Compte) {
    if (!c.modifiable || this.envoi() || c.statut === 'EN_ATTENTE_ACTIVATION') return;
    this.envoi.set(true);
    this.erreur.set('');
    this.message.set('');
    this.api.changerStatut(c, c.statut === 'ACTIF' ? 'DESACTIVE' : 'ACTIF').subscribe({
      next: updated => {
        this.comptes.update(list => list.map(row =>
          row.type === updated.type && row.id === updated.id ? updated : row));
        this.message.set(updated.identifiant + ' · ' + this.libelle(updated.statut));
        this.envoi.set(false);
      },
      error: () => {
        this.erreur.set(this.en() ? 'Status change failed.' : 'Impossible de modifier le statut.');
        this.envoi.set(false);
      },
    });
  }
}
