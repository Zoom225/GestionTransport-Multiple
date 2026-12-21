# Audit fonctionnel du transport

Version examinée [52a4571](https://github.com/Zoom225/GestionTransport-Multiple/commit/52a4571721162cfd287df98cf55e4235af45992f), après les PR [133](https://github.com/Zoom225/GestionTransport-Multiple/pull/133) et [134](https://github.com/Zoom225/GestionTransport-Multiple/pull/134). Son arbre Git est identique à celui de la [validation du code VIP](https://github.com/Zoom225/GestionTransport-Multiple/actions/runs/50864450321).

## Résultat

Les six profils de démonstration peuvent se connecter. Les deux tableaux de bord renvoient les montants attendus sur le jeu local. La gestion du cycle de vie des comptes reste le principal écart fonctionnel. Un refus administratif VIP utilise un code HTTP ambigu.

Les contrôles locaux passent par le proxy Angular du port 4200 et l’API du port 8080. Aucun changement de compte, de trajet ou de paiement n’a été réalisé sur la base de travail. Les opérations d’écriture décrites ci-dessous proviennent des tests automatisés sur bases isolées. Les montants sont simulés.

## Contrôles locaux

| Profil ou service | Action | Résultat observé |
| --- | --- | --- |
| Backend | GET /actuator/health et GET /v3/api-docs | UP, 44 chemins OpenAPI |
| Deux administrateurs | POST /api/auth/login puis GET /api/admin/statistiques | Jeton délivré, HTTP 200 pour les deux |
| G1001, S10001, L10001, F10002 | POST /api/voyageurs/login puis GET /api/voyageurs/me | Jeton délivré et profil accessible pour chacun, y compris le compte suspendu |
| Administrateur global | Lire les zones VIP de G1001 | HTTP 200 |
| Administrateur d’agence | Même lecture | Accès refusé avec HTTP 400. Attendu pour un refus de droits, HTTP 403 |
| Voyageur G1001 | Lire les zones VIP et les statistiques administratives | HTTP 403 dans les deux cas |
| PostgreSQL | Comptage du schéma public | 10 tables et 15 clés étrangères |

### Reproduire la comparaison des recettes

Exécuter dans la console SQL de la base de démonstration et comparer chaque ligne au tableau de bord correspondant. Une ligne avec une agence nulle et un regroupement à 1 représente le réseau entier.

~~~sql
SELECT GROUPING(v.agence_id) AS reseau, v.agence_id,
       COUNT(*) AS total,
       COUNT(*) FILTER (WHERE r.statut = 'EN_ATTENTE') AS en_attente,
       COALESCE(SUM(p.montant) FILTER (WHERE p.statut = 'PAYE'), 0) AS recettes
FROM reservations r
JOIN trajets t ON t.id = r.trajet_id
LEFT JOIN vehicules v ON v.id = t.vehicule_id
LEFT JOIN paiements p ON p.reservation_id = r.id
GROUP BY GROUPING SETS ((v.agence_id), ());
~~~

Sur la base examinée, les neuf réservations appartiennent toutes à l’agence 1. L’API et PostgreSQL donnent 9 réservations, 0 en attente et 12 500 FCFA de recettes pour les deux administrateurs. Cette égalité ne suffit pas à démontrer l’isolation.

Sur une copie PostgreSQL 15 isolée, le véhicule 4 portant une réservation payée a été rattaché à l’agence 2. Une instance Spring Boot dédiée a relu cette copie par JDBC. Après authentification, le global voit toujours 9 réservations et 12 500 FCFA. L’administrateur de l’agence 1 voit 8 réservations et 10 000 FCFA. La différence correspond exactement au paiement de 2 500 FCFA transféré hors de son périmètre. La copie a été supprimée en fin de test.

## Parcours vérifiés par les tests du dépôt

Les classes sont accessibles par leur nom dans IntelliJ avec deux pressions sur Maj. Les tests navigateur sont dans [le parcours de démonstration](../scripts/test-demo-browser.cjs) et [le parcours géographique](../scripts/test-geographie-browser.cjs).

| Domaine | Comportement couvert | Preuve à ouvrir |
| --- | --- | --- |
| Agences et véhicules | Périmètres distincts, y compris deux agences de même nom | AdminAuthorizationServiceTest |
| Indisponibilités | Fermeture globale réservée au global, gestion locale limitée à sa propre agence | IndisponibiliteServiceControllerTest |
| Trajets | Horaires, chevauchements, véhicule indisponible, consentement avant publication | TrajetServiceTest |
| Géographie | District et interurbain, confidentialité des points de rendez-vous | RendezVousServiceTest et test-geographie-browser.cjs |
| Réservation | Dernière place concurrente, refus des doublons et de la cinquième place | PostgresBaselineTest |
| Paiement et annulation | Paiement simulé, libération de place, double annulation et remboursement unique | PostgresBaselineTest et PaiementServiceTest |
| Expiration | Demande impayée expirée et conservation de l’historique | PostgresBaselineTest et TrajetSchedulerConfigurationTest |
| Suspension | Paiement anticipé, fin exacte à 168 h, dette encore bloquante | SuspensionParticipationTest, T08 à T10 |
| Zones VIP | Attribution, refus hors zone et retrait de la dernière agence | ReservationRepositoryTest et admin-voyageurs-page.component.spec.ts |
| Statistiques | Recettes payées, exclusion des remboursements, absence de périmètre | ReservationRepositoryTest |

Pour la soutenance, suivre le [guide des méthodes et points d’arrêt](demo/zones-vip-et-dettes.md). Le profil IntelliJ Swagger local désactive les traitements périodiques. Utiliser TransportMultiple avec la planification active pour observer le délai de paiement de 30 minutes.

## Actions recommandées

1. **Uniformiser les refus VIP.** Dans ZonesVipService, le contrôle requireGlobalAdmin de AdminAuthorizationService lève BusinessException. Ajouter des tests HTTP GET et PUT pour les trois rôles. Attendre 403 pour l’administrateur local et le voyageur, sans modification des droits. Conserver 400 pour une demande invalide.
2. **Compléter les comptes.** La création d’un voyageur demande un mot de passe initial de 12 caractères minimum dans AdminVoyageursPage. Aucune route dédiée à l’activation sur invitation, à la récupération de mot de passe ou à la gestion des comptes administrateurs n’apparaît dans le contrat examiné. Distinguer une invitation de compte d’une invitation à un trajet privé. Tester l’expiration et l’usage unique des invitations ainsi que le refus de connexion après désactivation.
3. **Renforcer la démonstration multi-agences.** Automatiser le scénario à deux agences avec des recettes différentes et vérifier dans le navigateur qu’un retrait VIP bloque la prochaine réservation. Préserver les données de travail en utilisant une copie.
4. **Décider des extensions.** Aucun centre de notifications, export ou rapport mensuel dédié n’a été identifié dans les routes examinées. Ces extensions ne bloquent pas les parcours de réservation actuels.

Le contrôle porte sur l’application locale et les validations du dépôt. Le déploiement public, la délivrance réelle de courriels et la disponibilité en production restent hors du périmètre vérifié.
