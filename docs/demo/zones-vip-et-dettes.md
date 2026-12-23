# Démontrer les zones VIP et la dette

## 1. Qui attribue les zones ?

Utiliser une base de démonstration et un compte administrateur global. Dans **Administration → Voyageurs**, choisir un voyageur GLOBAL de test, ouvrir **Zones VIP** et noter son réglage initial. Cocher la limitation, sélectionner une agence A et enregistrer. Rouvrir la fenêtre pour montrer que le serveur a mémorisé le choix.

Une zone correspond ici à l’agence du véhicule. Le profil VIP limite les droits d’un compte GLOBAL. Les comptes existants gardent leur fonctionnement jusqu’à l’activation explicite. Le profil AGENCE conserve sa propre règle.

| Action à montrer | Fichier et méthode à ouvrir |
| --- | --- |
| Ouvrir puis enregistrer | [AdminVoyageursPage](../../frontend/src/app/features/admin/pages/admin-voyageurs-page.component.ts) → ouvrirZones, sauverZones |
| Observer GET puis PUT dans Réseau | [VoyageursApiService](../../frontend/src/app/core/api/voyageurs-api.service.ts) → consulterZonesVip, attribuerZonesVip |
| Lire la requête HTTP | [ZonesVipController](../../src/main/java/com/transport/gestiontransport/controller/ZonesVipController.java) → consulter, attribuer |
| Autoriser la modification | [ZonesVipService](../../src/main/java/com/transport/gestiontransport/service/impl/ZonesVipService.java) → attribuer appelle requireGlobalAdmin, verrouille le compte et valide les identifiants avant de remplacer les zones |
| Vérifier le stockage | [Migration](../../scripts/migrations/zones-vip.sql) → voyageurs.vip et voyageur_zones_vip |

## 2. Que peut faire le voyageur ?

Se connecter avec le compte testé. Chercher deux trajets publics futurs disponibles, l’un en A, l’autre en B. Seul A doit apparaître dans cette recherche authentifiée. La liste publique anonyme reste publique.

- [Voyageur](../../src/main/java/com/transport/gestiontransport/entity/Voyageur.java) centralise la décision dans peutAccederZoneVip. verifierZoneVip refuse l’action si la décision est négative.
- [TrajetServiceImpl](../../src/main/java/com/transport/gestiontransport/service/impl/TrajetServiceImpl.java) filtre la recherche avec searchPublicTrajets, contrôle la fiche avec checkReadAccess et la proposition avec [ReglesParticipation.verifierAgenceOrganisateur](../../src/main/java/com/transport/gestiontransport/service/impl/ReglesParticipation.java).
- [ReservationServiceImpl](../../src/main/java/com/transport/gestiontransport/service/impl/ReservationServiceImpl.java) appelle ReglesParticipation.verifierConditionsTrajet lors de la réservation et du paiement.

Revenir en administrateur. Retirer A en laissant la case cochée signifie **aucune zone autorisée**. Décocher la limitation redonne les droits GLOBAL. Rétablir le réglage initial à la fin.

## 3. Pourquoi le paiement seul ne suffit-il pas ?

Dans [VoyageurEligibilityService](../../src/main/java/com/transport/gestiontransport/service/impl/VoyageurEligibilityService.java), ouvrir verifier puis evaluer. La méthode vérifie la suspension et lit le solde courant. Si la suspension est terminée mais que le solde reste positif, elle renvoie SANCTION_IMPAYEE.

| Démonstration avec horloge de test | Résultat |
| --- | --- |
| T08, paiement avant 168 h | Suspension maintenue |
| T09, exactement 168 h et dette positive | Participation refusée |
| T10, exactement 168 h et dette réglée | Réservation en attente si les autres conditions sont réunies |

Dans [SuspensionParticipationTest](../../src/test/java/com/transport/gestiontransport/SuspensionParticipationTest.java), placer un point d’arrêt sur clock.instant dans T09 et T10. Avancer pas à pas. L’horloge de test évite d’attendre sept jours.

## Reproduire les tests depuis la racine sous PowerShell

    .\mvnw.cmd "-Dtest=ReservationRepositoryTest,SuspensionParticipationTest" test
    npm.cmd --prefix frontend test -- admin-voyageurs-page.component.spec.ts

Le test vipAutoriseUniquementLesZonesAttribuees couvre la sélection, le refus hors zone et le retrait de la dernière zone. Le test Angular vérifie que le retrait envoie encore vip=true.

## Installation

Le schéma neuf inclut les droits VIP. Pour une base ivoirienne antérieure, appliquer scripts/migrations/zones-vip.sql sur une copie sauvegardée avant de lancer cette version. Le script est réexécutable. Les tests isolés ne mettent pas à jour la base de travail.
