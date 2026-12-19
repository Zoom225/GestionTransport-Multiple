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

## Table des matières

- [État de la localisation](#état-de-la-localisation)
- [Configuration et connexion PostgreSQL](#configuration-et-connexion-postgresql)
  - [Installation et migration](#installation-et-migration)
  - [Comptes de démonstration](#comptes-de-démonstration)
- [Compilation et tests](#compilation-et-tests)
- [Image Docker](#image-docker)
- [Localisation et règles métier](#localisation-et-règles-métier)
- [Sécurité et documentation](#sécurité-et-documentation)

## État de la localisation

Issue [#116](https://github.com/Zoom225/GestionTransport-Multiple/issues/116),
PR [#117](https://github.com/Zoom225/GestionTransport-Multiple/pull/117).
Le [journal](docs/refactoring-cote-ivoire.md) distingue les preuves et limites.
La release `v1.1.0-ci-tfe` constitue la référence stable de la version ivoirienne.

## Configuration et connexion PostgreSQL

Ces références correspondent à l’instance locale de soutenance.

| Paramètre | Valeur |
| --- | --- |
| SGBD | PostgreSQL |
| Version | 15.20 |
| Host | `localhost` |
| Adresse IP | `127.0.0.1` |
| Port externe | `5454` |
| Port interne Docker | `5432` |
| Database | `transport_multiples` |
| Username | `transport` |
| Password | Variable `DB_PASSWORD` dans le fichier local `.env` |
| Authentication | User & Password |
| Driver | `org.postgresql.Driver` |
| URL JDBC | `jdbc:postgresql://localhost:5454/transport_multiples` |
| Schéma | `public` |
| ORM | Hibernate |
| Persistance | Spring Data JPA |
| Hibernate `ddl-auto` | `validate` |
| Nombre de tables | 9 |
| Nombre de clés étrangères | 13 |
| Nombre de séquences | 9 |
Sous Windows, utiliser Docker Desktop en mode Linux, Java 21 avec `JAVA_HOME`
et Node.js 24. Depuis la racine, copier `.env.example` en `.env` si le fichier
n’existe pas. Renseigner `DB_PASSWORD` et définir `JWT_SECRET` avec une clé Base64
encodant au moins 32 octets aléatoires. Compose et Spring Boot lisent le fichier
local avec des lignes `CLE=valeur` sans guillemets. Une variable d’environnement
`DB_URL` a priorité sur la valeur locale.

### Installation et migration

1. Arrêter les anciens serveurs et déconnecter les consoles SQL IntelliJ. Garder le volume Docker existant, y compris si son nom contient `postgres-demo`.
2. Dans `.env`, conserver les secrets existants. Mettre `DB_NAME=transport_multiples` et `DB_URL=jdbc:postgresql://localhost:5454/transport_multiples`. Retirer les anciennes surcharges de connexion dans IntelliJ et le terminal.
3. Depuis la racine, avec Docker Desktop actif, préparer le poste une fois.

```powershell
docker compose up -d --wait postgres
npm --prefix frontend ci
node scripts/base-unique.mjs
```

La dernière commande affiche uniquement un inventaire. Sur un volume neuf, Compose installe les neuf tables. Sur un ancien volume, relire les noms et compteurs puis exécuter hors utilisation de la base

```powershell
node scripts/base-unique.mjs --appliquer
```

Le script sauvegarde les bases concernées dans `.local-validation/sauvegardes/` (SQL privé à protéger et conserver hors du dépôt). Il renomme `tranport_multiples` ou l'unique copie `transport_demo_ci_…` si la cible manque. Il supprime uniquement les copies de démonstration dont les exports PostgreSQL correspondent à celui de la base retenue. En cas de divergence ou de coexistence des deux orthographes, il s’arrête. Conserver les sauvegardes et rapprocher les données avant toute suppression. Ne jamais utiliser `docker compose down -v`.

### Lancement IntelliJ

Ouvrir le projet Maven avec JDK 21, Node.js 24 et le support npm activé. PostgreSQL doit être disponible. Sélectionner **TransportMultiple** puis **Run** pour démarrer Spring Boot et Angular ensemble. Attendre [UP](http://localhost:8080/actuator/health) puis ouvrir [Voyageur](http://localhost:4200/voyageur) ou [Administration](http://localhost:4200/admin/login). Les comptes et réservations persistent entre les lancements.

### Comptes de démonstration

Saisir le matricule dans le formulaire Voyageur et l’adresse email dans le
formulaire Administration. Les profils et les périmètres sont attribués au compte.

| Matricule | Catégorie | Présentation devant le jury |
| --- | --- | --- |
| `G1001` | GLOBAL | Parcours principal, agences, trajets publics et privés, invitations, réservation jusqu’à J+21, paiement, confirmation, annulation et remboursement |
| `S10001` | AGENCE | Agence Mobilité Abidjan, réservation jusqu’à J+14, actions autorisées dans son agence et refus hors périmètre |
| `L10001` | LIBRE | Voyageur sans agence, recherche, réservation jusqu’à J+5, paiement et historique |
| `F10002` | LIBRE suspendu | Sanction de 10 000 FCFA, motif, début et fin, historique, règlement et maintien de la suspension jusqu’à son échéance |

| Matricule | Identifiant de connexion | Catégorie | Périmètre |
| --- | --- | --- | --- |
| `AD1001` | `admin@transport.com` | GLOBAL | Ressources du réseau |
| `AD1002` | `admin.lyon@transport.com` | AGENCE | Agence Mobilité Abidjan |

Ces six identifiants concernent le jeu académique. Une migration conserve les mots de passe existants. Pour une base **vide uniquement**, suivre la [première initialisation](docs/configuration-postgresql-hibernate.md#première-initialisation). Aucun compte n’est recréé au démarrage.

### Repères pour la soutenance

Le jeu de soutenance comprend douze trajets datés relativement au jour de
préparation. Le [guide de défense en 18 minutes](docs/demo/guide-defense-4-voyageurs.md)
précise l’ordre des manipulations et les références du code.

Le [guide du remboursement simulé](docs/demo/guide-remboursement-tfe.md) décrit
le parcours G1001, les statuts et les vérifications dans Swagger et PostgreSQL.

Le tarif est de **2 500 FCFA par passager**. Le paiement simulé confirme la
réservation et l’annulation avant départ permet le remboursement selon les
contrôles métier. Une réservation en attente doit être payée dans les
**30 minutes**. La suspension de **168 heures** reste active jusqu’à son
échéance, même si la sanction est réglée. La reprise de participation exige
également le règlement de la dette.

## Compilation et tests

La [configuration PostgreSQL et Hibernate](docs/configuration-postgresql-hibernate.md)
décrit le lancement direct IntelliJ, les variables de connexion et le profil
`dev-schema` pour expérimenter la génération JPA sur une base isolée.

La commande `.\compile-all.ps1` compile et teste sans démarrer l'application. Options disponibles : `-Resume` et `-SkipDocker`. Les contrôles PostgreSQL utilisent des bases isolées.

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
