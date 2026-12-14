> DOCUMENT HISTORIQUE — contexte belge antérieur à la localisation de l’Issue #116. Les tarifs, destinations et preuves ci-dessous ne décrivent pas la nouvelle démonstration ivoirienne.

# GestionTransport-Multiple

**Plateforme web de gestion du covoiturage multi-agences.**

Application full-stack développée dans le cadre d’un travail de fin d’études en informatique de gestion.

[![GitHub Actions](https://github.com/Zoom225/GestionTransport-Multiple/actions/workflows/validation.yml/badge.svg?branch=master)](https://github.com/Zoom225/GestionTransport-Multiple/actions/workflows/validation.yml)
![Java 21](https://img.shields.io/badge/Java-21-007396)
![Spring Boot 3.5.16](https://img.shields.io/badge/Spring_Boot-3.5.16-6DB33F)
![Angular 21](https://img.shields.io/badge/Angular-21-DD0031)
![PostgreSQL 15](https://img.shields.io/badge/PostgreSQL-15-4169E1)

## Démonstration rapide du projet TFE

Préparer Docker Desktop, Java 21 (via JAVA_HOME), Node.js 24 et npm. Exécuter les commandes dans PowerShell à la racine du dépôt.

~~~powershell
.\demo.ps1 Prepare
.\demo.ps1 Start
.\demo.ps1 Test
.\demo.ps1 Open -Identifiants
~~~

Start peut aussi préparer un volume neuf. Le lanceur utilise PostgreSQL sur 127.0.0.1:5544 avec le volume dédié gestiontransport-tfe_postgres-demo. Les données sont fictives et la base métier transportService reste accessible séparément sur 5440. Les mots de passe générés sont protégés par le compte Windows qui a lancé Prepare.

Le lanceur sert la compilation de production Angular sur 4200 et transmet les appels `/api` au backend sur 8080. Il réutilise les compilations lorsque leurs sources sont inchangées. Aucun serveur Angular supplémentaire n’est nécessaire.

Le premier démarrage peut être long sur un poste chargé. Après compilation, le lanceur attend jusqu’à cinq minutes la disponibilité HTTP du service et prépare OpenAPI avant d’afficher les liens. Préparer l’installation et la compilation avant l’arrivée du jury.

| Écran | Adresse |
| --- | --- |
| Accueil et recherche de trajets | [http://localhost:4200](http://localhost:4200) |
| Espace voyageur | [http://localhost:4200/voyageur](http://localhost:4200/voyageur) |
| Espace administrateur | [http://localhost:4200/admin/login](http://localhost:4200/admin/login) |
| Swagger | [http://localhost:8080/swagger-ui/index.html](http://localhost:8080/swagger-ui/index.html) |

| Action | Commande PowerShell |
| --- | --- |
| Voir les services | `.\demo.ps1 Status` |
| Arrêter les services du lanceur | `.\demo.ps1 Stop` |
| Sauvegarder l’état après l’arrêt | `.\demo.ps1 Backup` |
| Restaurer un état après l’arrêt | `.\demo.ps1 Restore -BackupFile <chemin-du-dump>` |
| Préparer un nouveau jeu après l’arrêt | `.\demo.ps1 Reset` puis confirmer |
| Répéter les parcours avec écritures | `.\demo.ps1 Test -Parcours` sur un jeu fraîchement préparé |

Si un port est occupé, Start indique le PID du serveur concerné. Arrêter ce serveur depuis son lanceur avant de reprendre. Ouvrir Angular sur 4200 pour conserver l’origine CORS prévue.

Prepare initialise les dates en heure de Bruxelles. Reset crée un nouveau jeu et recalcule les dates et le délai des réservations en attente. Restore conserve exactement les dates de la sauvegarde. Le délai de paiement reste de 30 minutes même quand les tâches planifiées sont suspendues. Pour la présentation, préparer le jeu avec Reset, lancer Start, puis exécuter Test sans -Parcours pour conserver le paiement à montrer. Le scénario expiré et le remboursement simulé restent visibles dans les historiques.

Les six comptes, la répétition et les résultats attendus sont décrits dans le [guide de démonstration TFE](docs/demo/guide-demonstration-tfe.md).

L'[audit final des règles métier](docs/audit-final-tfe.md) relie les règles RM01 à RM25 aux méthodes, aux tests et aux preuves de soutenance, en distinguant la release stable du candidat corrigé.

## Commandes directes : Docker, backend et frontend

Exécuter ces commandes dans PowerShell, à la racine du dépôt, avec Java 21, Node.js 24 et Docker Desktop démarré. Configurer d’abord le volume PostgreSQL et les variables `DB_PASSWORD` et `JWT_SECRET` comme indiqué dans [l’installation locale](#5-installation-locale-sous-windows). Chaque terminal possède son propre environnement ; le fichier `.env` de Docker Compose ne fournit pas les variables au backend lancé avec Maven.

### Docker : démarrer PostgreSQL et construire l’image backend

Pour compiler uniquement l’image backend, ouvrir Docker Desktop depuis le menu Démarrer, attendre que le moteur soit disponible, puis exécuter à la racine du dépôt :

```powershell
docker info
docker build --tag gestiontransport:local .
```

Le point final `.` est obligatoire : il indique le dossier contenant le `Dockerfile`. PostgreSQL n’a pas besoin d’être démarré pour construire cette image. Si `docker info` échoue, résoudre le démarrage de Docker Desktop avant de relancer la construction.

Pour démarrer également PostgreSQL, après configuration des variables Compose :

```powershell
docker compose pull postgres
docker compose up -d postgres
docker compose ps postgres
docker build --tag gestiontransport:local .
```

Compose démarre PostgreSQL sur `localhost:5440`. La commande `docker build` compile le backend dans une image Java 21 nommée `gestiontransport:local` ; elle ne démarre pas le serveur. Le frontend se compile séparément avec npm.

### Backend : compiler, créer le JAR et démarrer Spring Boot

Dans un terminal à la racine, avec les variables de connexion et JWT configurées :

```powershell
.\mvnw.cmd clean package
.\mvnw.cmd spring-boot:run
```

`clean package` compile Java, exécute les tests disponibles et produit `target/gestiontransport-multiple-0.0.1-SNAPSHOT.jar`. Pour compiler uniquement : `.\mvnw.cmd clean compile`. Pour exécuter également les 20 tests PostgreSQL conditionnels, utiliser `.\scripts\test-all.ps1` avec Docker démarré.

### Frontend : installer, compiler et démarrer Angular

Dans un autre terminal ouvert à la racine :

```powershell
Set-Location frontend
npm.cmd ci
npm.cmd run build
npm.cmd run start:4200
```

La compilation produit `frontend/dist/frontend/browser`. Le serveur de développement Angular utilise le proxy local vers le backend.

| Accès après démarrage | URL |
| --- | --- |
| Frontend Angular | [http://localhost:4200](http://localhost:4200) |
| Backend Spring Boot | [http://localhost:8080](http://localhost:8080) |
| Swagger UI | [http://localhost:8080/swagger-ui/index.html](http://localhost:8080/swagger-ui/index.html) |
| Description OpenAPI JSON | [http://localhost:8080/v3/api-docs](http://localhost:8080/v3/api-docs) |
| Santé du backend | [http://localhost:8080/actuator/health](http://localhost:8080/actuator/health) |

## Sommaire

- [Démonstration rapide du projet TFE](#démonstration-rapide-du-projet-tfe)
- [Commandes directes : Docker, backend et frontend](#commandes-directes--docker-backend-et-frontend)
- [1. Présentation et objectifs](#1-présentation-et-objectifs)
- [2. Fonctionnalités et règles métier](#2-fonctionnalités-et-règles-métier)
- [3. Architecture et technologies](#3-architecture-et-technologies)
- [4. Modèle de données](#4-modèle-de-données)
- [5. Installation locale sous Windows](#5-installation-locale-sous-windows)
- [6. Connexion et comptes de démonstration](#6-connexion-et-comptes-de-démonstration)
- [7. Tests et validation](#7-tests-et-validation)
- [8. Dépannage](#8-dépannage)
- [9. Documentation TFE et contribution](#9-documentation-tfe-et-contribution)
- [10. Perspectives d’évolution](#10-perspectives-dévolution)
- [11. Guide d’exploitation](#11-guide-dexploitation)

## 1. Présentation et objectifs

GestionTransport-Multiple organise des trajets entre villes belges. Il relie les voyageurs qui proposent ou réservent un trajet aux administrateurs qui supervisent les agences, les véhicules et les disponibilités.

Le projet centralise la réservation entre plusieurs agences tout en respectant le périmètre de chacune. Il contrôle la capacité des trajets et garde une trace des réservations, des paiements simulés et des restrictions. La simulation permet de démontrer ces parcours sans prestataire bancaire.

## 2. Fonctionnalités et règles métier

- L’accueil permet de consulter les trajets publics. Le voyageur connecté peut consulter son profil, ses réservations et ses paiements. La proposition de trajet dépend de ses droits et de son éligibilité.
- Un trajet associe un chauffeur et un maximum de quatre passagers. Le chauffeur ne consomme pas une place réservée aux passagers. La destination doit différer du départ. Le montant de référence est de 25 € par passager, soit 100 € pour quatre places.
- Un trajet privé implique des invitations et des règles d’accès spécifiques. La publication automatique dépend du consentement prévu par le service. L’organisateur et le chauffeur sont des rôles distincts et les droits de modification sont contrôlés par le backend.
- Une réservation crée un paiement en attente. L’application simule sa confirmation, son expiration et les remboursements prévus. La capacité et les états sont contrôlés en transaction. Aucun paiement ne transite par un prestataire bancaire.
- Selon le scénario, une annulation, une absence ou un trajet privé incomplet peut provoquer une restriction ou une sanction. Les conditions sont définies par les services métier et les options de l’environnement.
- L’administration gère les voyageurs, trajets, agences, véhicules et indisponibilités du service dans le périmètre autorisé.

| Espace | Catégorie | Périmètre |
| --- | --- | --- |
| Voyageur | `GLOBAL` | Accès selon les règles de réservation globales |
| Voyageur | `AGENCE` | Accès soumis au rattachement à une agence |
| Voyageur | `LIBRE` | Accès selon les règles de réservation libre |
| Administrateur | `GLOBAL` | Supervision de toutes les agences |
| Administrateur | `AGENCE` | Supervision de son agence |

Les trois catégories voyageurs déterminent notamment les fenêtres et le périmètre de réservation. Une catégorie ne suffit pas à autoriser une action quand une restriction, un état de réservation ou une règle de propriété s’applique.

## 3. Architecture et technologies

```mermaid
flowchart LR
    Browser["Navigateur"] --> UI["Angular · formulaires, sessions et guards"]
    UI -->|"/api en local"| Proxy["Proxy Angular · port 4200"]
    Proxy -->|HTTP| API["Spring Boot · port 8080"]
    API --> Security["Spring Security · contrôle JWT"]
    Security --> Controllers["Contrôleurs REST · DTO"]
    Controllers --> Services["Services · règles métier et transactions"]
    Services --> Repos["Repositories Spring Data JPA"]
    Repos --> DB[("PostgreSQL 15 · transportService")]
```

| Couche | Technologies déclarées |
| --- | --- |
| Frontend | Angular 21.2.26, Angular CLI 21.2.30, Angular Material 21.2.14, Tailwind CSS 3.4.19 |
| Langage et tests frontend | TypeScript 5.9.3, RxJS 7.8.2, Vitest 4.1.12 |
| Backend | Java 21, Spring Boot 3.5.16, Spring Security 6.5.11, Spring Data JPA 3.5.13, Hibernate 6.6.53.Final |
| Authentification et API | JWT avec JJWT 0.12.5, BCrypt, Springdoc OpenAPI 2.8.8 |
| Persistance et outillage | PostgreSQL 15, Docker Compose, Maven Wrapper 3.9.16, Node.js 24 en CI, npm |

Les versions exactes des dépendances sont dans [pom.xml](pom.xml), [package.json](frontend/package.json) et [package-lock.json](frontend/package-lock.json).

| Dossier | Contenu |
| --- | --- |
| `frontend/src/app/` | Routes, composants, services API, sessions, guards et modèles TypeScript |
| `src/main/java/com/transport/gestiontransport/` | API REST, DTO, sécurité, services, entités, dépôts et tâches planifiées |
| `src/main/resources/` | Configuration Spring et ressources serveur |
| `src/test/` | Tests Java et fixtures synthétiques |
| `scripts/` | Validation locale et outils PostgreSQL |
| `docs/` | Analyse, conception, validations et rapports TFE |
| `.github/workflows/` | Automatisation des validations |

## 4. Modèle de données

Le schéma de référence de la base locale validée compte **neuf tables et treize clés étrangères**. La classe [TransportSchemaGuard](src/main/java/com/transport/gestiontransport/config/TransportSchemaGuard.java) et Hibernate vérifient la compatibilité au démarrage.

| Entité | Table | Relations principales |
| --- | --- | --- |
| Administrateur | `administrateurs` | Agence |
| Agence | `agences` | Référencée par les comptes, véhicules et indisponibilités |
| Voyageur | `voyageurs` | Agence |
| Vehicule | `vehicules` | Agence |
| Trajet | `trajets` | Chauffeur, organisateur, véhicule |
| Reservation | `reservations` | Voyageur, trajet, administrateur ayant constaté une absence |
| Paiement | `paiements` | Réservation |
| Restriction | `restrictions` | Voyageur, trajet d’origine |
| IndisponibiliteService | `indisponibilites_service` | Agence |

```mermaid
erDiagram
    AGENCE o|--o{ ADMINISTRATEUR : rattache
    AGENCE o|--o{ VOYAGEUR : rattache
    AGENCE ||--o{ VEHICULE : "possède"
    AGENCE o|--o{ INDISPONIBILITE_SERVICE : "déclare"
    VEHICULE ||--o{ TRAJET : "affecté"
    VOYAGEUR ||--o{ TRAJET : conduit
    VOYAGEUR o|--o{ TRAJET : organise
    TRAJET ||--o{ RESERVATION : comprend
    VOYAGEUR ||--o{ RESERVATION : effectue
    ADMINISTRATEUR o|--o{ RESERVATION : constate_absence
    RESERVATION ||--o| PAIEMENT : "génère"
    VOYAGEUR ||--o{ RESTRICTION : "reçoit"
    TRAJET o|--o| RESTRICTION : origine
```

Consulter le [modèle de données détaillé](docs/covoiturage/modele-donnees.md) pour les colonnes et contraintes. Les migrations historiques sont conservées dans [scripts/migrations](scripts/migrations). Vérifier toute évolution du schéma sur une copie isolée avant une intervention sur une base existante.

Le candidat conserve les montants en `BigDecimal` côté Java et en `numeric(19,2)` côté PostgreSQL. Les cinq colonnes concernées sont `paiements.montant`, `trajets.prix_total`, `trajets.prix_par_passager`, `vehicules.prix` et `voyageurs.solde`. Les DTO exposent ces montants sous forme de nombres JSON. Java reste responsable du calcul des prix, remboursements et sanctions.

### Valider la migration monétaire sur copie

1. Préparer une sauvegarde au format personnalisé PostgreSQL, hors du dépôt. Restaurer sur PostgreSQL 15 dans un conteneur de validation sans réseau ni port publié. La base et le conteneur de validation doivent être distincts de `transportService` et `gestiontransport-db`.
2. Identifier les cinq colonnes et contrôler types, valeurs non finies, fractions de centime et valeurs hors capacité. La [migration monétaire existante](scripts/migrations/issue-45-montants-bigdecimal.sql) refuse et annule toute valeur incompatible plutôt que de l’arrondir.
3. Appliquer le SQL exclusivement à la copie. Comparer les montants avant et après par identifiant, ainsi que les lignes des autres tables, le nombre de tables et les clés étrangères. Conserver `ddl-auto=validate` pour tester le démarrage du candidat sur cette structure.

Le 5 décembre 2026, la restauration isolée et la migration ont conservé les **28 valeurs comparées**, les **9 tables** et les **13 clés étrangères**. La fixture de la CI vérifie aussi le refus d'une fraction de centime, le rollback et la réexécution. La base locale d'origine reste en double précision jusqu'à une intervention séparément autorisée.

## 5. Installation locale sous Windows

Prérequis : Git, un JDK 21, Docker Desktop avec Compose, Node.js 24 et npm. IntelliJ IDEA est facultatif. Ouvrir PowerShell à la racine du dépôt.

Pour une première installation :

```powershell
git clone https://github.com/Zoom225/GestionTransport-Multiple.git
Set-Location GestionTransport-Multiple
```

### 1. Démarrer PostgreSQL

Docker Compose utilise le conteneur `gestiontransport-db`, la base `transportService`, le rôle `transport` et le port hôte `5440`. La configuration référence un volume Docker externe existant. Sélectionner le volume qui contient le schéma validé. Pour une base vide de validation, utiliser le [DDL de référence sans données](scripts/schema-transport.sql). Hibernate est en mode `validate`.

```powershell
docker volume ls
$env:TRANSPORT_DB_VOLUME = Read-Host 'Nom du volume PostgreSQL du projet'
$env:DB_PASSWORD = (New-Object System.Net.NetworkCredential('', (Read-Host 'Mot de passe PostgreSQL' -AsSecureString))).Password
docker compose config --quiet
docker compose up -d postgres
docker compose ps postgres
```

### 2. Configurer et démarrer Spring Boot

| Variable | Rôle |
| --- | --- |
| `TRANSPORT_DB_VOLUME` | Nom du volume Docker externe |
| `DB_URL` | URL JDBC. Configuration locale : `jdbc:postgresql://localhost:5440/transportService` |
| `DB_USER` | Rôle PostgreSQL local : `transport` |
| `DB_PASSWORD` | Mot de passe local PostgreSQL fourni par l’environnement |
| `JWT_SECRET` | Secret HMAC utilisé comme texte UTF-8. Exige au moins 32 octets et 16 caractères distincts. Une valeur aléatoire encodée en Base64 convient |
| `DEMO_DATA_ENABLED` | Activation explicite de l’initialisation de démonstration isolée |
| `DEMO_ADMIN_PASSWORD`, `DEMO_VOYAGEUR_PASSWORD` | Paramètres locaux pour le peuplement initial isolé |
| `APP_SCHEDULING_ENABLED` | Active ou suspend les tâches planifiées de l’application |

Fournir les secrets dans l’environnement de la configuration IntelliJ ou du processus PowerShell. Le fichier `.env` de Compose ne configure pas automatiquement une JVM lancée à part.

```powershell
$env:DB_URL = 'jdbc:postgresql://localhost:5440/transportService'
$env:DB_USER = 'transport'
$env:DB_PASSWORD = (New-Object System.Net.NetworkCredential('', (Read-Host 'Mot de passe PostgreSQL' -AsSecureString))).Password
$jwtBytes = New-Object byte[] 32
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
try { $rng.GetBytes($jwtBytes); $env:JWT_SECRET = [Convert]::ToBase64String($jwtBytes) }
finally { $rng.Dispose(); [Array]::Clear($jwtBytes, 0, $jwtBytes.Length) }
.\mvnw.cmd spring-boot:run
```

Dans IntelliJ, sélectionner Java 21, configurer les mêmes variables pour `GestionTransportApplication`, puis lancer la classe principale [GestionTransportApplication.java](src/main/java/com/transport/gestiontransport/GestionTransportApplication.java). La régénération de la clé JWT invalide les sessions émises avec la clé précédente.

### 3. Démarrer Angular

Dans un second terminal à la racine :

```powershell
Set-Location frontend
npm.cmd ci
npm.cmd run start:4200
```

| Service | Adresse |
| --- | --- |
| Angular | http://localhost:4200 |
| Portail voyageur | http://localhost:4200/voyageur |
| Portail administrateur | http://localhost:4200/admin/login |
| API Spring Boot | http://localhost:8080 |
| Swagger UI | [http://localhost:8080/swagger-ui/index.html](http://localhost:8080/swagger-ui/index.html) |
| OpenAPI JSON | http://localhost:8080/v3/api-docs |

Le [proxy Angular](frontend/proxy.conf.json) achemine `/api` vers `localhost:8080`. Le message « Angular is running in development mode » est attendu lors d’un lancement local.

## 6. Connexion et comptes de démonstration

Le voyageur envoie son matricule à `POST /api/voyageurs/login`. L’administrateur envoie son adresse e-mail à `POST /api/auth/login`. Le serveur compare le mot de passe à son empreinte BCrypt puis émet un JWT signé. Angular conserve la session et transmet le jeton aux routes protégées. Le backend contrôle les droits, notamment le rattachement à une agence.

Consulter les mots de passe fictifs sur le poste de démonstration avec `.\demo.ps1 Open -Identifiants`.

### Les six comptes de la présentation

| Identifiant validé sur la base de démonstration locale | Profil |
| --- | --- |
| `G1001` | Voyageur GLOBAL |
| `S10001` | Voyageur AGENCE |
| `L10001` | Voyageur LIBRE |
| `F10002` | Voyageur LIBRE pénalisé — solde impayé de 100 € |
| `admin@transport.com` | Administrateur GLOBAL |
| `admin.lyon@transport.com` | Administrateur AGENCE |

Ces six comptes constituent le parcours de démonstration. `F10002` est conservé pour présenter le cas d'un voyageur pénalisé : son solde impayé de 100 € et son historique de restriction sont préservés. Une restriction datée peut être expirée ; le solde impayé reste distinct de la période de suspension.

Le lanceur TFE fournit un jeu fictif autonome pour ces six comptes. Les contrôles HTTP sont disponibles avec `.\demo.ps1 Test`.

### Ancienne préparation sur une copie de la base historique

Le jeu de présentation conserve les quatre trajets historiques et leurs huit réservations et paiements. Il ajoute six trajets à venir et un trajet privé historique associé à la pénalité de `F10002`, soit **11 trajets et 15 réservations avec leurs paiements**. Les villes manquantes de l'historique sont renseignées et les véhicules portent des noms de modèles automobiles.

| Voyageur | Scénarios à montrer |
| --- | --- |
| `G1001` | Trajets proposés Mons → Bruxelles, Bruxelles → Anvers et Liège → Namur ; réservation confirmée Bruxelles → Namur |
| `S10001` | Trajets proposés Bruxelles → Namur et Gand → Louvain ; organisation du trajet privé Namur → Liège ; réservation Mons → Bruxelles |
| `L10001` | Réservations confirmées Bruxelles → Namur, Namur → Liège et Liège → Namur ; paiement en attente Mons → Bruxelles |
| `F10002` | Trajet privé historique Mons → Bruxelles incomplet ; impayé de 100 € conservé et historique de restriction |

Les nouveaux trajets commencent entre J+2 et J+6, durent 90 minutes et utilisent les tarifs actuels : 100 € par trajet et 25 € par passager. Les dates et les montants des anciens trajets, réservations et paiements sont conservés. Les tâches planifiées sont suspendues dans le serveur de présentation ; le contrôle des 30 minutes au moment du paiement reste actif. Cette ancienne procédure exige une copie historique locale ; privilégier le lanceur TFE autonome décrit en début de document.

Le script [demo-trajets-presentation.sql](scripts/demo-trajets-presentation.sql) prépare ce jeu sur une **copie fraîche**, nommée `transport_demo_presentation_<horodatage>`, du jeu local historique à quatre trajets. Il refuse toute autre cible et toute réapplication. Avec les variables DB et JWT configurées comme dans la section d'installation, depuis la racine :

```powershell
$demoDatabase = 'transport_demo_presentation_' + (Get-Date -Format 'yyyyMMddHHmmss')
docker exec gestiontransport-db pg_dump -U transport -d transportService -Fc -f /tmp/demo-presentation-source.dump
docker exec gestiontransport-db createdb -U transport $demoDatabase
docker exec gestiontransport-db pg_restore -U transport -d $demoDatabase --no-owner --no-acl --exit-on-error /tmp/demo-presentation-source.dump
docker cp scripts/demo-trajets-presentation.sql gestiontransport-db:/tmp/demo-trajets-presentation.sql
docker exec gestiontransport-db psql -X -U transport -d $demoDatabase -v ON_ERROR_STOP=1 -f /tmp/demo-trajets-presentation.sql
$env:DB_URL = "jdbc:postgresql://localhost:5440/$demoDatabase"
$env:DEMO_DATA_ENABLED = 'false'
$env:APP_SCHEDULING_ENABLED = 'false'
.\mvnw.cmd spring-boot:run
```

Chaque commande Docker doit terminer avec un code de sortie 0 avant de passer à la suivante. Arrêter le serveur backend existant avant de lancer celui de présentation sur le port 8080. Sur le poste préparé, la configuration IntelliJ personnelle **GestionTransport - Demo trajets** pointe vers cette copie. L'interface reste accessible sur `http://localhost:4200`.

Dans le terminal PowerShell d’IntelliJ, à la racine du projet :

```powershell
.\scripts\reset-and-verify-demo.ps1 -VerifyOnly
```

Retirer `-VerifyOnly` pour restaurer la sauvegarde en environnement isolé, demander masqués les nouveaux mots de passe et réinitialiser les trois voyageurs sur la cible locale. Fournir `-Backup` avec le chemin d’une sauvegarde PostgreSQL au format personnalisé. La commande vérifie ensuite les cinq comptes sur les ports 8080 et 4200. `-ResetAdminDemoAccounts` étend explicitement la réinitialisation aux deux administrateurs du tableau. La configuration IntelliJ `GestionTransportApplication` peut fournir le mot de passe PostgreSQL au processus local.

## 7. Tests et validation

```powershell
.\mvnw.cmd -B -ntp clean verify
Push-Location frontend
try {
    npm.cmd ci
    npm.cmd test
    npm.cmd run build
} finally {
    Pop-Location
}
```

`scripts/test-all.ps1` prépare un environnement PostgreSQL de test isolé et exécute les contrôles du schéma. Les scripts `valider-schema-transport.ps1` et `configure-intellij-validation.ps1` complètent la validation du schéma et l’exécution depuis IntelliJ. Voir le [rapport des tests](docs/finalisation/rapport-tests-final.md) et le [guide PostgreSQL](docs/finalisation/validation-postgresql.md) pour le contexte de chaque mesure.

**Validation locale du 5 décembre 2026.** Les cinq comptes du tableau ont obtenu HTTP 200 directement sur le port 8080 et via le proxy 4200. Les contrôles BCrypt, JWT, mauvaise saisie (401) et route interdite (403) ont réussi. Chrome a validé la redirection, la déconnexion, le blocage de l’accès direct après déconnexion et la reconnexion. Ces résultats portent sur la version locale testée avant l’intégration des branches.

Sur le candidat d’intégration du 5 décembre 2026, la compilation Java 21, la compilation Angular et les 97 tests Angular ont réussi. Maven a exécuté 238 tests, dont 20 tests sur PostgreSQL isolé. Après alignement des attentes HTTP et JWT et correction du retour 403 sur Tomcat, les 39 tests backend ciblés ont réussi. Les checks de la PR exécutent à nouveau la validation intégrée.

Le backend assemblé a démarré sur la copie migrée avec `ddl-auto=validate`. Swagger et OpenAPI ont répondu HTTP 200. Les cinq comptes de validation ont obtenu HTTP 200 à la connexion et sur leur route autorisée, HTTP 401 avec un mauvais mot de passe et HTTP 403 sur une route interdite avec un JWT valide.

## 8. Dépannage

| Symptôme | Vérification |
| --- | --- |
| Docker Compose refuse de démarrer | Vérifier Docker Desktop, le service `postgres`, le nom du volume externe et l’occupation de 5440 |
| Hibernate refuse le schéma | Vérifier la base ciblée et la compatibilité de ses tables et types avec la révision démarrée |
| Démarrage ou signature JWT en erreur | Vérifier la présence de `JWT_SECRET`, ses 32 octets UTF-8 minimum et ses 16 caractères distincts |
| HTTP 400 à la connexion | Vérifier les champs attendus et les contraintes de validation |
| HTTP 401 à la connexion | Vérifier l’identifiant saisi et le mot de passe, puis utiliser le mode `-VerifyOnly` pour les comptes de démonstration |
| HTTP 403 sur une route protégée | Vérifier le rôle, l’agence et le périmètre de la ressource |
| Erreur de proxy ou de réseau | Confirmer que Spring Boot écoute sur 8080 et qu’Angular est lancé avec `proxy.conf.json` |

## 9. Documentation TFE et contribution

- [Analyse métier](docs/covoiturage/analyse-metier.md), [modèle de données](docs/covoiturage/modele-donnees.md) et [diagrammes](docs/validation/diagrammes-transport.md).
- [API et sécurité](docs/covoiturage/issue-5-api-securite.md), [réservations et paiements](docs/covoiturage/issue-4-reservation-paiement.md) et [traçabilité des validations](docs/finalisation/matrice-tracabilite.md).
- [Audit initial](docs/audit-initial.md) et [validation historique des comptes](docs/covoiturage/issue-7-validation.md). Ces documents conservent le contexte des anciennes étapes. Les commandes du présent README décrivent le démarrage courant.

`master` est la branche par défaut du dépôt et `develop` la branche d’intégration active. Les changements passent par une issue, une branche dédiée et une PR revue. La [CI](.github/workflows/validation.yml) vérifie le backend, PostgreSQL sur une copie, Angular et la construction de l’image Docker. Elle s’exécute pour les PR et après les mises à jour de `develop` et de `master`.

## 10. Perspectives d’évolution

Les prochaines pistes sont les notifications de trajet, les indicateurs de service et l’extension des tests de bout en bout. Un déploiement partagé nécessite une gestion dédiée des secrets, des sauvegardes testées, une supervision et une revue des droits. Les paiements restent simulés.

## 11. Guide d’exploitation

### Configuration et connexion PostgreSQL

| Paramètre | Valeur |
| --- | --- |
| SGBD | PostgreSQL 15 (image `postgres:15`, correctif variable) |
| Hôte / IPv4 | `localhost` / `127.0.0.1` |
| Port hôte / conteneur | `5440` / `5432` |
| Base / rôle / schéma | `transportService` / `transport` / `public` |
| Conteneur Compose | `gestiontransport-db` |
| Mot de passe | `DB_PASSWORD` dans l’environnement local |
| URL JDBC | `jdbc:postgresql://localhost:5440/transportService` |
| Pilote | `org.postgresql.Driver` |
| Hibernate | `validate` |
| Montants de la version publiée | `numeric(19,2)` |

Dans Compose, `POSTGRES_DB=transportService`, `POSTGRES_USER` reçoit `DB_USER` (défaut `transport`) et `POSTGRES_PASSWORD` reçoit `DB_PASSWORD`. Les variables POSTGRES initialisent une nouvelle instance. Changer leur valeur ne change pas les identifiants déjà enregistrés dans un volume existant. Le backend utilise les variables DB, pas les variables POSTGRES.

`TRANSPORT_DB_VOLUME` et `DB_PASSWORD` sont nécessaires à Compose. Le backend local exige `DB_PASSWORD` et `JWT_SECRET`, avec des valeurs locales par défaut pour `DB_URL` et `DB_USER`. `SPRING_PROFILES_ACTIVE` est optionnel. Le profil `production` exige aussi `DB_URL`, `DB_USER` et `CORS_ALLOWED_ORIGINS`, utilise `PORT` (8080 par défaut) et expose uniquement Actuator Health. Le profil `dev` et `DEMO_DATA_ENABLED=true` activent l’initialiseur sur une base isolée autorisée. Les bases existantes restent intactes au démarrage normal.

Le fichier `.env` est lu par Compose. Pour une JVM IntelliJ ou Maven lancée séparément, fournir les variables dans sa configuration de lancement. `APP_SCHEDULING_ENABLED=false` suspend les tâches planifiées lors des validations. Les paramètres optionnels de réservation et de sanction sont décrits dans [application.properties](src/main/resources/application.properties).

### Prérequis et versions de l’environnement

Installer un [JDK 21](https://adoptium.net/temurin/releases/?version=21), [Node.js](https://nodejs.org/en/download), [Git](https://git-scm.com/downloads/win), [Docker Desktop](https://docs.docker.com/desktop/setup/install/windows-install/) et, selon l’usage, [IntelliJ IDEA](https://www.jetbrains.com/idea/download/), [pgAdmin](https://www.pgadmin.org/download/) ou [DBeaver](https://dbeaver.io/download/). PostgreSQL 15 est fourni par Docker. Maven est fourni par le Wrapper. npm accompagne Node.js.

```powershell
java -version
node --version
npm.cmd --version
git --version
docker --version
docker compose version
.\mvnw.cmd --version
```

Java 21 et Node.js 24 sont les versions majeures de référence. Les correctifs de npm, Docker et Compose dépendent du poste et ne sont pas figés par le dépôt. Hibernate résolu par Maven est en 6.6.53.Final. Spring Data JPA suit le BOM Spring Boot du projet. BCrypt est fourni par Spring Security Crypto 6.5.11, sans version indépendante dans le dépôt. Les versions frontend exactes proviennent du lockfile. La spécification OpenAPI est accessible dans le JSON servi par Springdoc.

### Installation neuve ou existante

Pour une installation neuve, créer un volume vide explicitement dédié, configurer les secrets localement puis démarrer PostgreSQL. Charger le DDL uniquement dans une base vide :

```powershell
$env:TRANSPORT_DB_VOLUME = Read-Host 'Nom du NOUVEAU volume de validation'
$env:DB_PASSWORD = (New-Object System.Net.NetworkCredential('', (Read-Host 'Mot de passe PostgreSQL' -AsSecureString))).Password
docker volume create $env:TRANSPORT_DB_VOLUME
if ($LASTEXITCODE -ne 0) { throw 'Creation du volume impossible.' }
docker compose up -d postgres
docker exec gestiontransport-db pg_isready -U transport -d transportService
# Attendre que pg_isready confirme la disponibilite.
Get-Content -Raw scripts/schema-transport.sql | docker exec -i gestiontransport-db psql -X -U transport -d transportService -v ON_ERROR_STOP=1 -1
if ($LASTEXITCODE -ne 0) { throw 'Initialisation echouee.' }
```

Ce schéma ne contient aucun compte. La création de données de démonstration relève du profil `dev` sur une base isolée explicitement nommée, avec des mots de passe choisis localement. Sur un poste existant, sélectionner le volume déjà utilisé et vérifier les types avant de démarrer la nouvelle version. Une base en double précision exige la migration monétaire validée sur copie.

### Connexion depuis IntelliJ, pgAdmin et DBeaver

1. Dans IntelliJ IDEA Ultimate, ouvrir **View → Tool Windows → Database**.
2. Choisir **+ → Data Source → PostgreSQL**.
3. Renseigner Host `localhost`, Port `5440`, Database `transportService` et User `transport`.
4. Saisir le mot de passe localement. Télécharger le pilote JDBC si IntelliJ le propose.
5. Cliquer sur **Test Connection**, sélectionner le schéma `public`, puis vérifier les neuf tables.

Dans pgAdmin, enregistrer un serveur et renseigner les mêmes paramètres dans **Connection**. Dans DBeaver, créer une connexion PostgreSQL, saisir les mêmes valeurs, puis tester la connexion. La sauvegarde des mots de passe dépend du coffre local du client.

### Commandes Docker et PostgreSQL

```powershell
docker compose config --quiet
docker compose up -d postgres
docker compose ps
docker ps
docker compose logs -f postgres
docker compose stop postgres
docker compose start postgres
docker compose restart postgres
docker compose down
docker exec -it gestiontransport-db psql -U transport -d transportService
```

`stop` arrête le conteneur. `down` retire les conteneurs et le réseau Compose. Le volume du projet est déclaré externe et reste géré séparément. **`docker compose down -v` peut supprimer les volumes et les données des configurations qui les gèrent. Ne jamais l’utiliser sur une base métier sans sauvegarde et autorisation.** Une suppression manuelle du volume externe détruit également les données.

Dans `psql` :

```sql
SELECT current_database(), current_user;
SELECT table_name FROM information_schema.tables
WHERE table_schema = 'public' AND table_type = 'BASE TABLE'
ORDER BY table_name;
SELECT table_name, column_name, data_type, numeric_precision, numeric_scale
FROM information_schema.columns
WHERE table_schema = 'public'
AND (table_name, column_name) IN (
 ('paiements','montant'), ('trajets','prix_total'),
 ('trajets','prix_par_passager'), ('vehicules','prix'), ('voyageurs','solde'))
ORDER BY table_name, column_name;
```

```text
\dt public.*
\dn
\d voyageurs
\d trajets
\q
```

### Sauvegarde, restauration isolée et retour arrière

Créer les sauvegardes hors de Git et les traiter comme des données privées. Réaliser le dump final pendant une fenêtre de maintenance avec arrêt des écritures.

```powershell
$backupDir = Join-Path $env:LOCALAPPDATA 'GestionTransport\Sauvegardes'
[void][IO.Directory]::CreateDirectory($backupDir)
$stamp = (Get-Date -Format 'yyyyMMdd-HHmmss') + '-' + [guid]::NewGuid().ToString('N').Substring(0,8)
$backup = Join-Path $backupDir "transportService-$stamp.dump"
$remoteDump = "/tmp/transportService-$stamp.dump"
docker exec gestiontransport-db pg_dump -U transport -d transportService -Fc -f $remoteDump
if ($LASTEXITCODE -ne 0) { throw 'Sauvegarde echouee.' }
docker cp "gestiontransport-db:$remoteDump" $backup
if ($LASTEXITCODE -ne 0) { throw 'Copie echouee.' }
Get-FileHash -LiteralPath $backup -Algorithm SHA256
$copy = 'transport-restore-check-' + [guid]::NewGuid().ToString('N').Substring(0,8)
docker run -d --name $copy --network none -e POSTGRES_USER=validation -e POSTGRES_DB=validation -e POSTGRES_HOST_AUTH_METHOD=trust postgres:15
if ($LASTEXITCODE -ne 0) { throw 'Conteneur isole indisponible.' }
$ready = $false
for ($i=0; $i -lt 30; $i++) {
    docker exec $copy pg_isready -U validation -d validation *> $null
    if ($LASTEXITCODE -eq 0) { $ready = $true; break }
    Start-Sleep 1
}
if (!$ready) { throw 'PostgreSQL non disponible.' }
docker cp $backup "${copy}:/tmp/reference.dump"
if ($LASTEXITCODE -ne 0) { throw 'Copie isolee echouee.' }
docker exec $copy pg_restore --exit-on-error --no-owner --no-acl -U validation -d validation /tmp/reference.dump
if ($LASTEXITCODE -ne 0) { throw 'Restauration echouee.' }
```

Le mode trust ci-dessus est limité au conteneur sans réseau. Vérifier les effectifs, contraintes et montants restaurés. Pour répéter la conversion, copier la migration existante dans ce conteneur et l’appliquer uniquement à cette copie, après contrôle des cinq colonnes. Comparer les valeurs par identifiant avant/après, ainsi que les champs non monétaires, les neuf tables et les treize FK. La migration refuse les fractions de centime et les dépassements.

Une erreur avant `COMMIT` provoque le rollback de la transaction de migration. Si un retour arrière est nécessaire après commit, garder la maintenance, restaurer le dump vérifié dans une nouvelle instance ou un nouveau volume et repointer l’ancienne application. Préserver la base migrée pour examen. Si des écritures ont repris, réconcilier ces données avant toute reprise. Le basculement de la base métier exige une autorisation distincte.

### Renommer les libellés hérités des véhicules

Le script [issue-109-libelles-vehicules.sql](scripts/migrations/issue-109-libelles-vehicules.sql) remplace les cinq anciens libellés par Renault Clio, Peugeot 308, Citroën C3, Volkswagen Golf et Toyota Yaris. Il accepte les variantes de casse, d'espacement, de tirets et de traits de soulignement. La transaction contrôle les identifiants, les prix et les rattachements. Une réexécution conserve les noms déjà corrigés.

Après sauvegarde de la base ciblée, depuis la racine du dépôt :

```powershell
docker cp scripts/migrations/issue-109-libelles-vehicules.sql gestiontransport-db:/tmp/issue-109-libelles-vehicules.sql
docker exec gestiontransport-db psql -X -U transport -d transportService -v ON_ERROR_STOP=1 -f /tmp/issue-109-libelles-vehicules.sql
```

Vérifier le code de sortie de chaque commande. Ce script s'applique explicitement à une base existante. Les nouveaux jeux fictifs utilisent déjà les noms automobiles.

### Commandes backend, JAR et IntelliJ

| Commande à la racine | Rôle |
| --- | --- |
| `.\mvnw.cmd clean` | Supprimer les sorties Maven |
| `.\mvnw.cmd clean compile` | Compiler Java 21 |
| `.\mvnw.cmd test` | Exécuter les tests disponibles dans l’environnement |
| `.\mvnw.cmd clean package` | Tester et assembler le JAR |
| `.\mvnw.cmd clean verify` | Exécuter le cycle de validation |
| `.\mvnw.cmd spring-boot:run` | Démarrer Spring Boot sur 8080 |

Les tests PostgreSQL conditionnels nécessitent les bases isolées et variables préparées par `scripts/test-all.ps1`. Une livraison exige ces contrôles et les tests frontend.

Dans IntelliJ, choisir le JDK 21 du projet et de Maven, importer `pom.xml`, puis utiliser **Build Project**. Dans la classe `com.transport.gestiontransport.GestionTransportApplication`, cliquer sur la flèche verte. Configurer les variables DB et JWT dans cette configuration. Le profil local par défaut suffit pour une base existante. Le profil `production` utilise les paramètres du tableau de configuration.

Après assemblage, avec le même environnement :

```powershell
java -jar .\target\gestiontransport-multiple-0.0.1-SNAPSHOT.jar
docker build --tag gestiontransport:local .
```

Le Dockerfile construit uniquement le backend avec Java 21 et copie son JAR vers `/app/gestiontransport.jar`, exécuté par un utilisateur non privilégié. Il désactive les tests dans son étape de construction. La CI valide les tests séparément avant la livraison. Le frontend reste une construction distincte.

### Commandes frontend

Depuis la racine :

```powershell
Set-Location frontend
npm.cmd ci
npm.cmd run build
npm.cmd test
npm.cmd start
```

`ci` installe les versions du lockfile. Le build utilise la configuration production et produit `frontend/dist/frontend/browser`. Le script postbuild configure l’API de production. `test` exécute Vitest et `start` utilise le proxy local. Les scripts `npm.cmd run start:4200`, `npm.cmd run test:watch` et `npm.cmd run watch` existent. Aucun script `lint` n’est déclaré. En cas de dépendance manquante, confirmer Node.js 24 et réexécuter `npm.cmd ci` en conservant le lockfile.

### Tableau central des commandes

| Action | Dossier | Commande |
| --- | --- | --- |
| Démarrer PostgreSQL | Racine | `docker compose up -d postgres` |
| Vérifier Docker | Racine | `docker compose ps` |
| Construire l’image Docker du backend | Racine | `docker build --tag gestiontransport:local .` |
| Compiler le backend | Racine | `.\mvnw.cmd clean compile` |
| Tester le backend | Racine | `.\mvnw.cmd test` |
| Construire le backend | Racine | `.\mvnw.cmd clean package` |
| Démarrer Spring Boot | Racine | `.\mvnw.cmd spring-boot:run` |
| Installer Angular | frontend | `npm.cmd ci` |
| Compiler Angular | frontend | `npm.cmd run build` |
| Tester Angular | frontend | `npm.cmd test` |
| Démarrer Angular | frontend | `npm.cmd start` |

### Démarrage en trois terminaux

Configurer le volume et les secrets avant les lancements, comme décrit dans la section d’installation. Chaque terminal a son propre environnement.

**Terminal 1**, à la racine, avec les variables Compose :

```powershell
docker compose up -d postgres
docker compose ps
```

**Terminal 2**, à la racine, avec DB_PASSWORD, JWT_SECRET et les paramètres DB :

```powershell
.\mvnw.cmd spring-boot:run
```

**Terminal 3**, à la racine :

```powershell
Set-Location frontend
npm.cmd start
```

### Scripts PowerShell publiés

| Script | Usage et paramètres |
| --- | --- |
| `scripts/test-all.ps1` | Tests PostgreSQL isolés puis Maven. `-PrepareOnly` prépare les bases, `-NoIdeConfig` évite la configuration IntelliJ personnelle. Docker et Java 21 requis. |
| `scripts/reset-and-verify-demo.ps1` | Commande de référence. `-VerifyOnly` vérifie sans modifier. `-Backup <chemin>` fournit le dump privé pour une réinitialisation. `-UseIntelliJDatabaseConfig` utilise la configuration locale. `-ResetAdminDemoAccounts` ajoute explicitement les deux administrateurs à la réinitialisation. |
| `scripts/reset-demo-passwords.ps1` | Outil interne de réinitialisation transactionnelle, avec sauvegarde obligatoire, `-VoyageursOnly` et option `-IncludePenalise`. Saisies masquées et cible locale contrôlée. Préférer la commande de référence. |
| `scripts/verify-login.ps1` | Vérification BCrypt et HTTP, `-AllDemoAccounts` parcourt les cinq comptes. Nécessite DB_PASSWORD et les serveurs démarrés. |
| `scripts/valider-schema-transport.ps1` | Validation sur copie, avec `-BackupFile <chemin> -DatabaseUser <role>` ou `-SourceContainer <nom> -SourceDatabase <base> -DatabaseUser <role>`. Docker requis. |
| `scripts/configure-intellij-validation.ps1` | Prépare les paramètres de validation IntelliJ. `-Database transport_schema_copy_<suffixe>` obligatoire, `-Port` (5541 par défaut), `-DatabaseUser` (transport par défaut). |
| `scripts/configure-intellij-jwt.ps1` | Configure localement la clé JWT IntelliJ. Lancer dans un environnement privé et examiner les paramètres du script. |

`start-local.ps1` et `commandes.ps1` ne sont pas présents sur cette version de master. Le démarrage en trois terminaux et la configuration IntelliJ ci-dessus constituent les chemins documentés.

### Accès complémentaires, transactions et démonstration

[Swagger UI](http://localhost:8080/swagger-ui/index.html) et [OpenAPI](http://localhost:8080/v3/api-docs) décrivent les opérations disponibles. [Actuator Health](http://localhost:8080/actuator/health) est public dans la configuration de sécurité. Le profil production expose uniquement cet endpoint de gestion, sans détail de santé.

Les PK sont des identifiants `id`. Les FK, contrôles des catégories, unicités du matricule et de l’e-mail administrateur, paiement unique par réservation et index partiel des demandes actives complètent les contrôles métier. Les services transactionnels et les verrous pessimistes des repositories protègent la capacité, les confirmations et les traitements concurrents.

Une réservation commence en attente. Le paiement simulé peut la confirmer, puis une annulation ou expiration suit les conditions métier. Les états des réservations sont `EN_ATTENTE`, `CONFIRMEE`, `ANNULEE` et `EXPIREE`. Les paiements utilisent `EN_ATTENTE`, `PAYE`, `REMBOURSE` et `ANNULE`. Les transitions sont contrôlées dans les services et ne sont pas des écritures SQL à réaliser manuellement.

Pour une démonstration TFE, utiliser une base dédiée avec les comptes de démonstration, présenter l’accueil et un profil de chaque catégorie, proposer un trajet, réserver et confirmer un paiement simulé, puis montrer les droits de l’administrateur d’agence et la documentation OpenAPI. Préparer les scénarios de sanction dans cet environnement séparé.

Pour une mise à jour locale, créer un nouvel arbre de travail Git depuis la branche publiée et l’ouvrir dans IntelliJ. Préserver le dossier fonctionnel et ses modifications. Valider le schéma et la migration sur copie avant de faire pointer cette nouvelle application vers une base existante.

### Dépannage détaillé

| Problème | Cause probable | Action |
| --- | --- | --- |
| `Docker Desktop is unable to start` | Le moteur Docker Desktop ne démarre pas | Ouvrir Docker Desktop, consulter l’erreur affichée puis utiliser son menu Troubleshoot pour le redémarrer. Vérifier `docker info` avant de reconstruire. Si l’erreur persiste avec le moteur WSL 2, relever `wsl --status` et `wsl --version` pour le diagnostic. Ne pas réinitialiser Docker ni supprimer ses données ou volumes. |
| `docker buildx build requires 1 argument` | Le dossier de construction a été omis | Exécuter `docker build --tag gestiontransport:local .` avec le point final, depuis la racine du dépôt. |
| Docker indisponible | Docker Desktop arrêté | Démarrer Docker Desktop puis vérifier `docker info` |
| Port 5440 occupé | Instance PostgreSQL existante | Identifier le processus ou conteneur, conserver le volume de référence |
| Port 8080 occupé | Backend déjà démarré | Utiliser l’instance active ou un port local distinct |
| Port 4200 occupé | Angular déjà démarré | Réutiliser `http://localhost:4200` ; un second serveur sur un port aléatoire nécessite une origine CORS explicitement autorisée |
| PostgreSQL inaccessible | Conteneur arrêté ou port incorrect | `docker compose ps`, journaux et `pg_isready` |
| Mot de passe PostgreSQL incorrect | Variable différente du volume existant | Retrouver la configuration locale, tester dans le client SQL |
| JWT_SECRET absent | Environnement JVM incomplet | Définir la clé localement avant lancement |
| Schema-validation | Mauvaise base ou types incompatibles | Vérifier les colonnes, utiliser la copie et le plan de migration |
| HTTP 400 | DTO invalide | Vérifier les champs et contraintes |
| HTTP 401 | Identifiants refusés ou JWT invalide | Vérifier la connexion ou renouveler la session |
| HTTP 403 | Rôle ou périmètre insuffisant | Vérifier l’agence et les droits de la ressource |
| HTTP 403 à la connexion avec `Invalid CORS request` | Frontend ouvert sur un autre port, par exemple `56660` | Ouvrir `http://localhost:4200/admin/login` ou `http://localhost:4200/voyageur` ; les origines locales configurées par défaut utilisent le port `4200` |
| HTTP 404 | Route inexistante | Comparer avec OpenAPI et les routes Angular |
| CORS | Origine non autorisée | Utiliser le proxy local ou configurer les origines du profil production |
| Proxy inaccessible | Backend arrêté ou mauvaise cible | Vérifier 8080 et `proxy.conf.json` |
| Swagger inaccessible | Backend non démarré ou démarrage JPA refusé | Contrôler les journaux, puis `/v3/api-docs` |
| Maven échoue | JDK, compilation ou tests | Vérifier Java 21 et la première erreur Maven |
| npm échoue | Node incompatible ou dépendances incomplètes | Vérifier Node.js 24, installer avec `npm.cmd ci` |
| double precision / numeric | Base antérieure au candidat | Répéter la migration sur copie avant intervention autorisée |

Le message **Angular is running in development mode** est une information normale du serveur de développement. Les commandes de suppression de volume et les migrations métier nécessitent une sauvegarde et une autorisation explicite. Aucun paiement bancaire réel n’est implémenté.
