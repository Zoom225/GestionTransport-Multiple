# Navigation et recherche de trajets

## Démonstration

1. Sur la page d’accueil, choisir le type de déplacement, le départ, l’arrivée et la date. Sur tablette, la recherche passe sur deux colonnes. Sur téléphone, les champs se suivent verticalement.
2. Ouvrir l’espace voyageur puis les réservations. Le contenu métier commence directement sous la navigation. La recherche reste accessible dans le menu.
3. Avec un administrateur, ouvrir le tableau de bord. À partir de 1 280 px, le menu latéral reste visible pendant le défilement. Le repère orange indique la rubrique active. Les actions Comptes et Créer sont réunies près du titre.
4. À 375 px, ouvrir le menu d’administration, passer au premier lien avec Tab puis appuyer sur Échap. Le focus revient au bouton. Ouvrir ensuite le menu et choisir Agences. Vérifier la fermeture et la rubrique sélectionnée en rouvrant le menu.

## Repères dans le code

Les chemins ci-dessous partent de `frontend/src/app`.

| Fonction | Fichiers et mécanisme |
| --- | --- |
| Navigation selon la session | `app.ts` utilise les services de session pour choisir les liens. Les signaux `menuOuvert` et `adminMenuOpen` pilotent les menus. |
| Rubrique active | `routerLinkActive` et `ariaCurrentWhenActive` dans `app.ts`, styles dans `app.scss`. |
| Recherche | `shared/components/trajet-search.component.ts` adapte la grille aux seuils de 1 160 et 560 px. |
| Actions et chiffres du réseau | `features/admin/pages/admin-home.page.ts` et `admin-home.page.scss` regroupent les actions et adaptent le montant à la largeur de sa carte. |

Les contrôles des rôles et des agences restent assurés par les mécanismes existants.

## Identité visuelle

- Dans `shared/components/car-hero-carousel.component.ts`, `slides` définit les quatre visuels automobiles. `advance()` change la photo toutes les six secondes lorsque `canRotate()` autorise le défilement. Les boutons, le clavier et le balayage permettent aussi de choisir une image via `select()`. Ces illustrations ne décrivent pas la flotte enregistrée en base.
- Dans `features/home/pages/landing.page.ts`, chaque carte illustrée appelle `rechercher` avec la destination choisie. Le zoom respecte la préférence de réduction des animations.
- Dans `shared/components/trajet-card.component.ts`, les repères distinguent départ et arrivée. Le tarif et les places sont regroupés.
- Dans `features/voyageur/pages/voyageur-reservations-page.component.ts`, la classe `booking-ticket` applique le style de billet défini dans `frontend/src/styles.scss`. Les règles de réservation restent inchangées.
- Dans `features/admin/pages/admin-home.page.scss`, les indicateurs ont chacun une couleur et un libellé. Le graphique conserve les données réelles par agence.
