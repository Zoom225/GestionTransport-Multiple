# Architecture de GestionTransport-Multiple

Pour retrouver une méthode dans IntelliJ, utiliser **Ctrl + Maj + N** avec le nom du fichier puis **Ctrl + F** avec le nom de la méthode. Le guide PDF reste lié à la révision historique indiquée sur ses pages.

## Suivre un trajet

1. Dans Angular, `voyageur-create-trajet-page.component.ts` prépare la demande avec `submit()`. La couche `core/api` se charge des appels HTTP.
2. Dans Spring, `TrajetController.createTrajet()` reçoit le DTO. `TrajetServiceImpl` orchestre la création, vérifie les droits et contrôle le chauffeur.
3. [PlanningVehicule.verifierCreneau](../src/main/java/com/transport/gestiontransport/service/PlanningVehicule.java) calcule la fin à partir de la durée définie par l’agence. Il contrôle les fermetures, les heures d’ouverture et les conflits du véhicule en incluant la pause. La création passe un identifiant nul. La modification exclut seulement le trajet qu’elle modifie.
4. `TrajetRepository.findOverlappingTrajets()` interroge PostgreSQL. Les transactions et verrous restent dans le parcours métier appelant. La vérification du créneau ne réserve pas à elle seule une place.
5. Le mapper convertit le résultat en DTO pour la réponse. Les exceptions métier suivent le traitement centralisé de l’API.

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
