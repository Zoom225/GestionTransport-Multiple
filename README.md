# GestionTransport-Multiple — Le covoiturage en Côte d’Ivoire

**Voyagez autrement, partout en Côte d’Ivoire.**

La refonte photographique et ses validations sont documentées dans
[le guide UI/UX](docs/ui-ux-premium-cote-ivoire.md).

Les modes District d’Abidjan / Interurbain, les points de rendez-vous, leur
confidentialité et la migration isolée sont décrits dans
[le guide géographique](docs/geographie-et-points-rendez-vous.md).

![Accueil Côte d’Ivoire, interface photographique](docs/images/premium/apres-1440.png)

Projet académique de TFE : rechercher, proposer et réserver des trajets entre villes
et communes ivoiriennes, avec une gestion multi-agences des voyageurs et véhicules.
Paiements et remboursements simulés ; aucun service commercial réel n’est annoncé.

Java 21 · Spring Boot 3.5.16 · Angular 21 · PostgreSQL 15.
Architecture Controller → Service → Repository → PostgreSQL, DTO et mappers conservés.

## État de la localisation

Issue [#116](https://github.com/Zoom225/GestionTransport-Multiple/issues/116),
PR [#117](https://github.com/Zoom225/GestionTransport-Multiple/pull/117).
Le [journal](docs/refactoring-cote-ivoire.md) distingue les preuves et limites.
La release stable `v1.0.0-tfe` décrit l’ancienne version et reste intacte.

## Démarrage quotidien

Prérequis Windows : Docker Desktop en mode Linux, Java 21 (JAVA_HOME) et Node.js 24.
Maven est fourni par le Wrapper. Dans IntelliJ, ouvrir le projet depuis pom.xml
et utiliser le SDK 21.

Depuis la racine, copier .env.example en .env si le fichier n’existe pas.
Renseigner DB_PASSWORD avec le mot de passe PostgreSQL du poste et JWT_SECRET
avec une clé Base64 encodant au moins 32 octets aléatoires. En conserver une copie
dans le gestionnaire de mots de passe. Compose lit .env et Spring Boot l’importe
explicitement au format Properties. Utiliser des lignes CLE=valeur sans guillemets.
Les variables de processus et DB_URL permettent de choisir une autre connexion.

```powershell
docker compose up -d
docker compose ps
.\mvnw.cmd spring-boot:run
```

PostgreSQL écoute sur 127.0.0.1:5545, avec l’utilisateur transport_demo et
la base gestiontransport_ci. Une installation neuve doit préparer cette base
une fois selon le [guide PostgreSQL et Hibernate](docs/configuration-postgresql-hibernate.md).
IntelliJ peut lancer GestionTransportApplication.java depuis la flèche verte.
Le répertoire de travail est la racine, pour que Spring Boot trouve .env.

Dans un deuxième terminal :

```powershell
cd frontend
npm ci
npm start
```

Exécuter npm ci à la première installation ou lorsque le verrou change.
L’application est accessible sur [localhost:4200](http://localhost:4200) et Swagger
sur [localhost:8080/swagger-ui/index.html](http://localhost:8080/swagger-ui/index.html).

Le [guide de défense en 18 minutes](docs/demo/guide-defense-4-voyageurs.md) indique
les six comptes de référence et les manipulations à présenter. Pour une copie
préparée avec le lanceur, `.\demo.ps1 Open -Identifiants` affiche les mots de
passe locaux de démonstration. Les paiements et remboursements sont simulés.

Arrêter Angular et Maven avec Ctrl+C dans leurs terminaux, ou arrêter le backend
dans IntelliJ, puis exécuter docker compose stop depuis la racine pour arrêter PostgreSQL.

## Démonstration et sauvegardes

demo.ps1 reste disponible pour préparer ou restaurer une copie isolée
transport_demo_ci_<suffixe>, sauvegarder avec pg_dump, et exécuter les parcours guidés.
Prepare et Reset installent le schéma PostgreSQL, puis le profil demo-fixture
initialise quatre voyageurs et deux administrateurs via JPA et BCrypt dans la
nouvelle copie. Les identifiants générés restent dans
.local-validation/ci-demo. Pour la démo guidée, les ports HTTP doivent être libres.

```powershell
.\demo.ps1 Prepare
.\demo.ps1 Start
.\demo.ps1 Test -Parcours
.\demo.ps1 Status
```

Le Compose belge est [archivé](docs/archives/compose.historique-belgique.yml) pour la
restauration de cet environnement avec son volume externe et ses propres identifiants.
Les migrations historiques restent dans scripts/migrations.

## Compilation et tests

La [configuration PostgreSQL et Hibernate](docs/configuration-postgresql-hibernate.md)
décrit le lancement direct IntelliJ, les variables de connexion et le profil
`dev-schema` pour expérimenter la génération JPA sur une base isolée.

Compilation générale séquentielle (adaptée au poste de 8 Go de RAM) :

```powershell
.\compile-all.ps1
.\compile-all.ps1 -Start -TestParcours
.\compile-all.ps1 -Resume -Start
```

Le script vérifie les prérequis, construit ou réutilise l’image correspondant aux
sources, exécute la validation backend PostgreSQL isolée, puis les tests et la
compilation Angular. Les dépendances npm compatibles avec le verrou sont réutilisées.
`-Start` réutilise ensuite le lanceur ; `-TestParcours` implique `-Start` et consomme
le scénario fictif de réservation/paiement. Un échec conserve un code de sortie non nul
et bloque les étapes dépendantes, sans empêcher les compilations indépendantes.
`-Resume` reprend les compilations déjà validées uniquement si les sources,
versions, paramètres et artefacts correspondent à la preuve locale conservée.
Le bilan identifie explicitement les validations réutilisées ; démarrage et parcours
sont toujours exécutés à nouveau. Une modification invalide la reprise.

Sans Docker : `.\compile-all.ps1 -SkipDocker` compile et teste Java/Angular seulement ;
les tests PostgreSQL opt-in ne sont alors pas validés. Cette option ne se combine pas
avec `-Start` ou `-TestParcours`. Les journaux filtrés et le bilan JSON restent dans
`.local-validation/compile-all/`, ignoré par Git. Aucun volume ni aucune base n’est supprimé.

Backend à la racine, avec Java 21 :

```powershell
.\mvnw.cmd clean verify
.\scripts\test-all.ps1 -NoIdeConfig
```

La seconde commande prépare des bases PostgreSQL de test isolées. Les tests PostgreSQL
sont opt-in : une réussite Maven sans ces bases ne signifie pas qu’ils ont été exécutés.

Frontend, avec les dépendances installées :

```powershell
npm.cmd --prefix frontend test
npm.cmd --prefix frontend run build
```

Les configurations principale, production et test sont détaillées dans le guide PostgreSQL.

## Image Docker

Ouvrir Docker Desktop et attendre que son moteur fonctionne :

```powershell
docker info
docker build --tag gestiontransport:local .
```

Le point final `.` est obligatoire : il indique le dossier du `Dockerfile`.
PostgreSQL n’a pas besoin d’être démarré pour construire cette image Java 21.
Le frontend se compile séparément. La construction ne démarre pas le serveur.

| Erreur | Action |
| --- | --- |
| `Docker Desktop is unable to start` ou HTTP 500 | Résoudre le démarrage du moteur ; relever `wsl --status` et `wsl --version` si WSL 2 est utilisé. Vérifier `docker info` avant de reconstruire. |
| `docker buildx build requires 1 argument` | Conserver le point final dans `docker build --tag gestiontransport:local .`. |
| Port occupé | Identifier le service existant et préserver ses données. |
| Validation Hibernate | Vérifier la base sélectionnée ; `ddl-auto=validate` est conservé. |

Ne pas réinitialiser Docker, supprimer ses volumes ou utiliser `docker compose down -v`
pour contourner un échec de démarrage. La CI valide PostgreSQL et l’image lorsque
Docker Desktop est indisponible sur le poste.

## Localisation et règles métier

- 40 destinations avec codes stables et libellés accentués, exposées par
  `/api/trajets/villes`. Les sélecteurs distinguent Abidjan et communes des autres destinations.
- 117 lieux publics sourcés, exposés par `/api/trajets/lieux`. Les lieux affectés
  à un trajet restent accessibles via le rendez-vous protégé. [Catalogue et sources](docs/catalogue-lieux-reels-cote-ivoire.md).
- Monnaie technique **XOF**, affichage **FCFA**, sans décimales inutiles.
  Tarif fictif : **2 500 FCFA par passager**, **10 000 FCFA pour quatre places**.
  Ces paramètres académiques ne constituent pas des tarifs commerciaux vérifiés.
- Fuseau **Africa/Abidjan**. Les `LocalDateTime` métier représentent l’heure ivoirienne ;
  les instants de suspension gardent leur durée réelle. Angular interprète ces dates
  explicitement, même depuis un navigateur en Belgique.
- Quatre passagers maximum, chauffeur distinct, trajets publics/privés, invitations,
  consentement de publication, fenêtres GLOBAL/AGENCE/LIBRE, restrictions d’agence,
  disponibilité des véhicules, horaires et prévention des chevauchements conservés.
- Expiration après **30 minutes**, confirmation après paiement, annulation et remboursement
  simulé, suspension de **168 heures** et dette bloquante conservés. Les sanctions
  facultatives restent désactivées par défaut et configurables.
- Les **90 minutes** sont un créneau de gestion simulé par agence, avec une pause de
  **15 minutes**. Elles ne constituent pas une estimation du temps de conduite interurbain.
  Une gestion réelle des durées par itinéraire exige une évolution métier distincte.

Aucun trajet historique transformé en déplacement ivoirien, aucun montant EUR rebaptisé
XOF et aucun timestamp historique réinterprété. Toute migration métier multidevise
nécessiterait une stratégie séparée et une autorisation explicite.

## Sécurité et documentation

JWT, BCrypt, Spring Security, CORS, guards Angular, autorisations inter-agences,
transactions et verrouillages pessimistes sont conservés.
Swagger : `http://localhost:8080/swagger-ui/index.html` ; OpenAPI : `http://localhost:8080/v3/api-docs`.

- [Guide de démonstration](docs/demo/guide-demonstration-tfe.md)
- [Modèle de données](docs/covoiturage/modele-donnees.md)
- [Diagrammes et cas d’utilisation](docs/validation/diagrammes-transport.md)
- [PostgreSQL](docs/finalisation/validation-postgresql.md)
- [Matrice de traçabilité](docs/finalisation/matrice-tracabilite.md)
- [Illustrations et licences](frontend/public/images/LICENCES.md)
- [Décisions, migration, preuves et éléments pour les PDF](docs/refactoring-cote-ivoire.md)

Les captures de la nouvelle validation sont publiées comme artefact CI
`preuves-navigateur-ivoire`. Un job non exécuté ou échoué ne prouve aucune validation.
Les anciens audits et captures sont historiques : [ancien README](docs/historique/README-belgique.md)
et [audit du candidat corrigé #115](docs/audit-final-tfe.md).
