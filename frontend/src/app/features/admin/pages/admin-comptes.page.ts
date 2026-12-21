import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ComptesApiService, Compte, Statut } from '../../../core/api/comptes-api.service';
import { LanguageService } from '../../../core/i18n/language.service';

@Component({
  selector: 'app-admin-comptes',
  standalone: true,
  imports: [RouterLink],
  styles: [`
:host { display:block; color:#17362f; }
section { max-width:1100px; margin:auto; padding:clamp(16px,4vw,48px); }
a { color:#13604d; font-weight:600; }
h1 { margin:22px 0 6px; font-size:clamp(2rem,4vw,3rem); }
.filters,.actions { display:flex; flex-wrap:wrap; gap:16px; margin-top:24px; }
label { display:grid; gap:6px; font-weight:600; flex:1; min-width:min(100%,210px); }
input,select,button { min-width:0; border:1px solid #afc8c0; padding:11px 14px; border-radius:10px; font:inherit; background:white; color:inherit; }
article { display:grid; grid-template-columns:2fr 1.4fr 1fr 8rem; align-items:center; gap:14px; background:white; border:1px solid #dfe9e6; border-radius:14px; padding:18px; margin-bottom:10px; overflow-wrap:anywhere; }
small { display:block; color:#48625b; margin-top:4px; }
span { justify-self:start; background:#fff0d9; color:#804509; padding:5px 10px; border-radius:18px; font-weight:600; }
.active { background:#ddf6e8; color:#095538; }
button { cursor:pointer; font-weight:600; }
button:hover,.confirm { color:white; background:#095538; }
button:disabled { opacity:.6; cursor:wait; }
dialog { width:min(420px,80vw); border:none; border-radius:18px; padding:24px; color:inherit; overflow-wrap:anywhere; }
dialog::backdrop { background:#08251d88; }
.actions { justify-content:flex-end; }
[role=alert] { color:#a02617; }
@media(max-width:760px) { article { grid-template-columns:minmax(0,1fr) minmax(0,1fr); } }
@media(max-width:440px) { article { grid-template-columns:1fr; } }
`],
  template: `
    <section>
      <a routerLink="/admin">← {{ lang.t('nav.dashboard') }}</a>
      <h1>{{ lang.t('nav.comptes') }}</h1>
      <p>{{ en() ? 'Manage sign-in access. Travel restrictions remain unchanged.'
                  : 'Gérez les accès à la connexion. Les restrictions de voyage restent inchangées.' }}</p>
      <div class="filters">
        <label>{{ en() ? 'Name, ID or agency' : 'Nom, identifiant ou agence' }}
          <input type="search" #search (input)="recherche.set(search.value)" />
        </label>
        <label>{{ en() ? 'Account status' : 'Statut du compte' }}
          <select #filter (change)="filtre.set(filter.value)">
            <option value="">{{ en() ? 'All' : 'Tous' }}</option>
            @for (statut of statuts; track statut) {
              <option [value]="statut">{{ libelle(statut) }}</option>
            }
          </select>
        </label>
      </div>
      <p role="status">{{ message() }}</p>
      @if (erreur()) { <p role="alert">{{ erreur() }}</p> }
      @if (charge()) {
        @for (c of visibles(); track c.type + c.id) {
          <article>
            <div><strong>{{ c.nom }}</strong><small>{{ c.identifiant }}</small></div>
            <div>{{ c.type === 'voyageurs' ? lang.t('nav.voyageur') : lang.t('nav.admin') }}
              <small>{{ c.agence || (en() ? 'No agency assigned' : 'Sans agence') }}</small>
            </div>
            <span [class.active]="c.statut === 'ACTIF'">{{ libelle(c.statut) }}</span>
            @if (c.modifiable) {
              <button [disabled]="envoi()" (click)="cible.set(c); confirmation.showModal()"
                      [attr.aria-label]="action(c) + ' ' + c.identifiant">{{ action(c) }}</button>
            } @else { <small>{{ en() ? 'Read only' : 'Lecture seule' }}</small> }
          </article>
        } @empty { <p>{{ en() ? 'No matching accounts.' : 'Aucun compte correspondant.' }}</p> }
      }
      <dialog #confirmation aria-labelledby="titre-action">
        @if (cible(); as c) {
          <h2 id="titre-action">{{ action(c) }} · {{ c.identifiant }}</h2>
          <p>{{ c.statut === 'ACTIF'
            ? (en() ? 'All sessions will end. Bookings and payments will be kept.'
                    : 'Toutes les sessions seront révoquées. Les réservations et paiements seront conservés.')
            : (en() ? 'The user must sign in again.' : 'La personne devra se reconnecter.') }}</p>
          <div class="actions">
            <button autofocus (click)="confirmation.close()">{{ en() ? 'Cancel' : 'Annuler' }}</button>
            <button class="confirm" (click)="confirmation.close(); confirmer(c)">{{ action(c) }}</button>
          </div>
        }
      </dialog>
    </section>
  `,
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
