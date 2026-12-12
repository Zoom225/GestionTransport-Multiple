# Refactoring Côte d’Ivoire — Issue #116

État : chantier incomplet, non livrable. Ne pas déployer cette branche ni la connecter à une base historique.

## Références et décisions
Branche feature/localisation-cote-ivoire depuis f6eefc5, candidat corrigé #115 encore ouvert. Dépôt initialement propre ; corrections et tests de #115 préservés. Issue #116 et PR #117 en brouillon. Aucun reset, push forcé, changement de master ou modification de v1.0.0-tfe.

## Réalisation
Renommage VilleBelge vers DestinationIvoirienne dans les entités, DTO, contrôleur, services et tests. Catalogue de 40 destinations avec codes stables, accents, nature et groupe exposés par /api/trajets/villes. Les deux sélecteurs Angular exploitent cette API sans catalogue supplémentaire. Les parcours synthétiques Java utilisent des communes d’Abidjan. Aucun trajet historique converti.

Sources : [DGI, district](https://fiscalitelocale.dgi.gouv.ci/collectivite.php?id=202), [Gouvernement, communes](https://gouv.ci/publications/conseils-des-ministres/3002), [Tourisme, Assinie-Mafia](https://www.tourisme.ci/destinations-touristiques/assinie-mafia/). Anyama, Bingerville et Songon regroupées avec les communes d’Abidjan ; Assinie-Mafia présentée comme localité, sans prétention de classification administrative exhaustive.

## Migration et retour arrière
scripts/migrations/issue-116-destinations-ivoiriennes.sql : transaction, contrôle du nom de base, refus des destinations historiques, remplacement des deux CHECK uniquement. Aucune écriture de données, aucun changement des identifiants, montants, dates, relations ou index. Seconde exécution prévue sans effet sur les données. Préparation intégrée à scripts/test-all.ps1 et à la CI.

Retour arrière sur une base de test vide : recréer une nouvelle base avec scripts/schema-transport.sql et le code stable. Conserver toute base ivoirienne contenant des données ; ne pas lui appliquer les contraintes belges. Aucune migration métier autorisée.

## Preuves et blocages
Tests ciblés Windows : ./mvnw.cmd -Dtest=DestinationIvoirienneTest,TrajetServiceTest,AdminAuthorizationServiceTest test : 33 tests, zéro échec/erreur/ignoré. Compilation Java 21 réussie dans cette exécution. Une correction des accents générés par le terminal exige une nouvelle validation.

PostgreSQL : scripts/test-all.ps1 -NoIdeConfig échoue avant création de base avec HTTP 500 du moteur Docker Desktop, route dockerDesktopLinuxEngine/v1.56/containers/json. Migration non exécutée localement. Aucune preuve PostgreSQL locale revendiquée.

Frontend : vitest et ng initialement absents. npm ci --ignore-scripts a installé les dépendances du verrou existant, sans ajout de paquet. npm signale 18 vulnérabilités ; aucune correction automatique des versions n’a été appliquée. Tests et build relancés après installation, résultats à relever.

./mvnw.cmd clean verify lancé ; résultat à relever. La suite lancée sans environnement PostgreSQL ne peut pas valider les tests opt-in. CI initiale : run 49030248973 ; réussite non encore constatée. Aucun test navigateur ni construction Docker validés.

## Reste obligatoire
XOF et tarifs fictifs 2 500 / 10 000 FCFA non réalisés : les montants EUR restent présents. Africa/Abidjan non réalisé : Clock UTC existante conservée. Aucun montant ou timestamp historique réinterprété.

Nouvelle démonstration isolée, fixtures SQL, agences DataInitializer, scripts de parcours, traductions, liens de recherche, images belges, palette, fr-CI et responsive restent à terminer. demo.ps1 décrit encore l’ancienne démonstration et ne valide pas cette branche. Aucune nouvelle image ni licence revendiquée.

Suites complètes, tests de refus migration et deuxième exécution, sécurité, concurrence, navigateur, OpenAPI et CI verte à obtenir. README, guides, diagrammes, traçabilité et éléments des PDF à actualiser. Aucun PDF modifié.

## Sécurité et Skills
Aucune modification de SecurityConfig, JWT, BCrypt, CORS, guards, transactions ou verrouillages. Aucune opération sur la base métier ni suppression de volume.

Catalogue des Skills consulté : pas de Skill Java/Spring, Angular, PostgreSQL, migration, UI UX Pro Max ou Playwright disponible. ij-debugger disponible mais non utilisé. Aucun Skill installé ou prétendument exécuté.

## Commandes
Validation ciblée avec Java 21 : ./mvnw.cmd -Dtest=DestinationIvoirienneTest,TrajetServiceTest,AdminAuthorizationServiceTest test.
Préparation isolée après réparation de Docker : ./scripts/test-all.ps1 -NoIdeConfig.
Frontend : npm --prefix frontend test ; npm --prefix frontend run build.
Aucune commande de démarrage ivoirienne validée à ce stade.

## Résultats relevés après correction
Commit fonctionnel c0f556a : CI 49030806907 verte (backend, frontend et image Docker). PostgreSQL isolé validé en CI, y compris les deux exécutions de la migration #116. Les contrôles historiques restent exécutés sans réécriture des migrations existantes ; la reconstruction TFE validée reste celle de l’ancienne démonstration belge.

Local : clean verify réussi, 245 tests recensés dont 20 opt-in PostgreSQL ignorés (225 exécutés, aucun échec). Contrôle des accents après correction : 2 tests réussis. Frontend : 16 fichiers, 97 tests réussis ; npm run build et postbuild réussis. Docker Desktop reste indisponible localement (HTTP 500). Aucun parcours navigateur validé.

Ces preuves valident le lot catalogue, pas les phases XOF, Africa/Abidjan, identité visuelle et démonstration ivoirienne qui restent non réalisées. La PR #117 reste volontairement en brouillon. Les anciennes références actives ne sont donc pas encore toutes éliminées.
