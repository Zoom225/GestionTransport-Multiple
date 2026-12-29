# Architecture de GestionTransport-Multiple

Pour retrouver une méthode dans IntelliJ, utiliser **Ctrl + Maj + N** avec le nom du fichier puis **Ctrl + F** avec le nom de la méthode. Le guide PDF reste lié à la révision historique indiquée sur ses pages.

## Suivre un trajet

1. Dans Angular, `voyageur-create-trajet-page.component.ts` prépare la demande avec `submit()`. La couche `core/api` se charge des appels HTTP.
2. Dans Spring, `TrajetController.createTrajet()` reçoit le DTO. `TrajetServiceImpl` orchestre la création, vérifie les droits du voyageur et affecte un chauffeur disponible de l’agence.
3. [PlanningVehicule.verifierCreneau](../src/main/java/com/transport/gestiontransport/service/PlanningVehicule.java) calcule la fin à partir de la durée définie par l’agence. Il contrôle les fermetures, les heures d’ouverture et les conflits du véhicule en incluant la pause. La création passe un identifiant nul. La modification exclut seulement le trajet qu’elle modifie.
4. `TrajetRepository.findOverlappingTrajets()` interroge PostgreSQL. Les transactions et verrous restent dans le parcours métier appelant. La vérification du créneau ne réserve pas à elle seule une place.
5. La réservation et le paiement en attente de l’organisateur sont créés dans la transaction du trajet. Le mapper distingue les places confirmées des places encore accessibles. Une invitation privée en attente immobilise une place. Une demande publique ordinaire ne la bloque pas avant son paiement. Les exceptions métier suivent le traitement centralisé de l’API.

## Où modifier le projet

| Besoin | Point d’entrée |
| --- | --- |
| Comportement d’une page | `frontend/src/app/features` puis le domaine et la page |
| Libellés de statut communs | [StatutsTransport](../frontend/src/app/shared/utils/statuts-transport.service.ts) pour les réservations, paiements et types de trajet |
| Texte français ou anglais | [fr.ts](../frontend/src/app/core/i18n/fr.ts) et [en.ts](../frontend/src/app/core/i18n/en.ts) |
| Nouvelle clé de traduction | [translation.types.ts](../frontend/src/app/core/i18n/translation.types.ts), puis ajouter les deux textes. Les imports existants passent par `translations.ts`. |
| Autorisations | `AdminAuthorizationService`, `VoyageurCourantService` et `VoyageurEligibilityService` selon le parcours |
| Réservation et paiement | `ReservationServiceImpl` et `PaiementServiceImpl` |
| Mapping et données | `mapper`, `entity` et `repository` sous `src/main/java/com/transport/gestiontransport` |

## Vérifications ciblées

Depuis la racine dans PowerShell, lancer les tests de planning puis ceux des statuts.

```powershell
.\mvnw.cmd "-Dtest=PlanningVehiculeTest,TrajetServiceTest,PenaliteOrganisateurTest" test
Set-Location frontend
npm.cmd test -- statuts-transport
```

Le test du planning distingue deux voyages du même véhicule. Celui des badges conserve le gris pour un paiement annulé côté administration et le rouge dans les réservations du voyageur. Les badges propres à la page d’historique des paiements restent locaux.

## Organisation des écrans

Dans `frontend/src/app/features`, les dossiers `pages` regroupent les fichiers par nom de page. Le TypeScript gère les données et les actions, le HTML gère le rendu et le SCSS regroupe les styles propres à la page. Les écrans qui utilisent uniquement les styles partagés ne nécessitent pas de feuille SCSS vide.

Pour suivre une réservation, commencer par [le bouton de paiement](../frontend/src/app/features/voyageur/pages/voyageur-reservations-page.component.html) puis chercher `pay()` dans [la classe associée](../frontend/src/app/features/voyageur/pages/voyageur-reservations-page.component.ts). Les tests chargent les modèles HTML réels via `frontend/src/test-setup.ts`. Le build Angular compile les styles.

## Participation et sécurité

[ReglesParticipation](../src/main/java/com/transport/gestiontransport/service/impl/ReglesParticipation.java) regroupe les vérifications sans écriture. La recherche appelle `visibleAuCatalogue`, la proposition appelle `verifierAgenceOrganisateur` et les réservations appellent `verifierConditionsTrajet`. Le service de réservation fournit une heure de référence unique pour le contrôle du départ et la fenêtre en jours à Abidjan. Les transactions, le verrouillage, les vérifications de session et les sanctions restent dans leurs services respectifs.

Dans [SecurityConfig](../src/main/java/com/transport/gestiontransport/config/SecurityConfig.java), seule la requête POST de connexion est publique sous `/api/auth`. Le parcours voyageur conserve sa route distincte. [CompteHttpTest](../src/test/java/com/transport/gestiontransport/CompteHttpTest.java) couvre les refus d’accès, les rôles et les sessions révoquées.

## Vue de travail

Sur le poste de développement, choisir **Transport - Code et tests** dans le sélecteur de la fenêtre Projet d’IntelliJ. Revenir à **Project** pour retrouver la vue complète. Cette préférence locale ne fait pas partie du dépôt. Les dossiers de compilation et les sauvegardes peuvent être affichés dans l’Explorateur Windows via les éléments masqués.

Le fichier `.env.example` est le modèle de configuration. Garder les secrets et sauvegardes hors de Git. Masquer un dossier dans une vue ne limite pas les accès à son contenu.

## Authentifier un compte

1. Les deux parcours de connexion construisent une [IdentiteJwt](../src/main/java/com/transport/gestiontransport/config/IdentiteJwt.java) à partir du compte authentifié. Le serveur fixe le type ADMIN ou VOYAGEUR. Le rôle GLOBAL ou AGENCE peut exister dans les deux catégories.
2. [JwtConfig](../src/main/java/com/transport/gestiontransport/config/JwtConfig.java) signe le type, le sujet, le rôle, l’identifiant et la version de session. À la lecture, la signature et l’expiration sont vérifiées. Un type absent, invalide ou inconnu entraîne le refus du jeton.
3. [JwtAuthenticationFilter.authenticate](../src/main/java/com/transport/gestiontransport/config/JwtAuthenticationFilter.java) sélectionne le référentiel d’après le type signé. Seul un compte actif dont l’identité complète correspond au jeton reçoit les autorités Spring Security. Un voyageur GLOBAL reste un voyageur.

Après la mise à jour, les anciens jetons sans typeCompte nécessitent une nouvelle connexion. Les mots de passe et les tables restent inchangés.

## Initialisation des données

[InitialisationDonnees.run](../src/main/java/com/transport/gestiontransport/InitialisationDonnees.java#L81) est le point d’entrée unique. Le contrôle `baseNonVide()` porte sur les neuf entités gérées par les repositories. La table de liaison VIP dépend des agences et des voyageurs.

- Le profil `demo-fixture` reste compatible avec les scripts de soutenance. Il contrôle la base PostgreSQL et ne crée le réseau de cinq agences, les seize véhicules, les comptes et les trajets que sur une base autorisée et vide.
- Le profil `dev` nécessite aussi `app.demo-data.enabled=true`. Il conserve le scénario réduit de validation et ses opérations de maintenance explicitement activées sur une base de validation.
- Le démarrage ordinaire, la production, la préparation du schéma et la combinaison des deux modes ne chargent pas cet initialiseur.

Les tests [InitialisationDonneesTest](../src/test/java/com/transport/gestiontransport/InitialisationDonneesTest.java) et [InitialisationIsoleeTest](../src/test/java/com/transport/gestiontransport/InitialisationIsoleeTest.java) couvrent les profils et les protections du démarrage.
