# Refactoring de GestionTransport-Multiple

> Les résultats historiques ci-dessous concernent les versions indiquées. Pour le schéma de soutenance, consulter le [modèle actuel à 10 tables et 15 clés étrangères](covoiturage/modele-donnees.md).

## Configuration et lancement

| Fichier source | Responsabilité |
| --- | --- |
| `src/main/resources/application.properties` | Configuration principale. PostgreSQL via `DB_URL`, `DB_USER` et `DB_PASSWORD`. Validation Hibernate, paramètres JWT et CORS, expirations, restrictions, sanctions, planificateur, Swagger, fuseau `Africa/Abidjan` et activation des données de démonstration. |
| `src/main/resources/application-production.properties` | CORS explicite, en-têtes du proxy et désactivation de l’initialisation de démonstration. |
| `src/test/resources/application.properties` | Configuration indépendante pour H2 en mémoire, schéma éphémère, clé JWT de test et origines CORS locales. Les tests PostgreSQL opt-in remplacent les paramètres de connexion et le mode de validation nécessaires à leur scénario. |

Quatorze déclarations ont été retirées ou mutualisées, dont les pilotes et dialectes détectés à partir des connexions, les paramètres communs dupliqués en production, l’activation Swagger par défaut, le journal SQL forcé et l’autorisation globale de remplacer des beans. La désactivation de la console H2 reste explicite, car DevTools l’active pendant un lancement Maven. La configuration des tests utilise H2, et les lancements de l’application exigent une connexion PostgreSQL explicite. Les dépendances déclarées et le verrou npm sont conservés. [Configuration Spring Boot](https://docs.spring.io/spring-boot/3.5/reference/features/external-config.html), [configuration des sources de données](https://docs.spring.io/spring-boot/3.5/reference/data/sql.html).

Le lanceur Windows transmet le nom de la base de démonstration sélectionnée au backend. Le lancement IntelliJ depuis la racine charge le fichier local `.env`. GitHub Actions fournit ses paramètres pour des bases éphémères. L’image Docker reçoit sa configuration au démarrage. Le descripteur belge est réservé au profil `historique-belgique`. Les scripts associés et les migrations restent accessibles pour la traçabilité. [Configuration PostgreSQL locale](../README.md#configuration-et-connexion-postgresql)

`compile-all.ps1` appelle le lanceur dans la même session PowerShell. Le script peut ainsi retourner son état dès que les deux serveurs gérés répondent, tandis que la démonstration continue de fonctionner. Le lanceur contrôle un code de retour commun pour Docker, Maven et npm, qui peuvent écrire leur progression sur le flux d’erreur.

## Catalogue et interface

Le backend conserve les codes de destinations dans `DestinationIvoirienne`. Le catalogue de lieux référence ces codes et stocke ses sources dans une unique ressource embarquée. `GET /api/trajets/villes` et `GET /api/trajets/lieux` servent Angular. `demo.ps1` et la CI transmettent la même ressource aux fixtures.

Le contrôleur expose le catalogue public et délègue sa lecture au service. Les rendez-vous d’un trajet restent soumis au contrôle de périmètre et de réservation déjà en place. La persistance des trajets, réservations, paiements et restrictions conserve les DTO, les mappers, les services transactionnels, le verrouillage et les repositories existants. PostgreSQL conserve neuf tables et treize clés étrangères. [Catalogue et sources](catalogue-lieux-reels-cote-ivoire.md), [règles d’accès aux rendez-vous](geographie-et-points-rendez-vous.md).

Le formulaire de création et l’éditeur partagent la conversion du point saisi. Le service Angular met le catalogue en mémoire pour éviter de répéter son chargement. Les composants de sélection et les liens cartographiques utilisent les mêmes filtres par destination, commune secondaire et zone.

## Suppressions vérifiées

- Trois anciennes illustrations vectorielles, `ivoire-lagune.svg`, `ivoire-route.svg` et `ivoire-savane.svg`, ont été retirées après recherche dans les templates, les routes, les styles et les scripts. Les photographies authentiques, les crédits, l’illustration du profil et le secours du carrousel sont conservés.
- L’adaptateur Angular `TrajetsApiService.getByAgence` était sans appel. L’API REST correspondante reste disponible.
- Des imports inutilisés dans les composants voyageur et le service de paiement, une injection Angular sans lecture et des styles de carte sans élément correspondant ont été retirés. Les contrôleurs, DTO et mappers actifs conservent leurs responsabilités.
- Le test de panne des images du carrousel cible désormais les images WebP du carrousel actuel.
- La suggestion Plateau–Marcory affiche Marcory dans les deux langues. Une clé de description d’image sans appel a été retirée.

## Vérification

Les étapes s’exécutent séquentiellement, avec le processus de démonstration géré par le lanceur. La configuration secondaire H2 est exercée par les tests Spring Boot, les vérifications PostgreSQL par `scripts/test-all.ps1 -NoIdeConfig` et les parcours réels par le jeu ivoirien isolé.

Les validations ciblées comptent **31 tests backend** et **39 tests Angular** réussis. La compilation générale Windows valide **297 tests backend**, PostgreSQL isolé compris, et **113 tests Angular**. La CI valide également les six profils, quatre parcours de création géographiques, la modification, les autorisations, le paiement et le remboursement, ainsi que l’image Docker. [Validation du candidat a88bfed](https://github.com/Zoom225/GestionTransport-Multiple/actions/runs/49182075490).

```powershell
.\compile-all.ps1
.\compile-all.ps1 -Resume -Start
.\demo.ps1 Status
.\demo.ps1 Test -Parcours
```

Le workflow GitHub Actions exécute la compilation Java et Angular, vérifie l’image Docker et les migrations sur copies isolées, puis archive les vérifications navigateur. [PR géographique](https://github.com/Zoom225/GestionTransport-Multiple/pull/121), [issue de refactoring](https://github.com/Zoom225/GestionTransport-Multiple/issues/122).
