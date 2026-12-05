# GestionTransport-Multiple — Plateforme web de gestion du covoiturage

GestionTransport-Multiple est un projet de TFE qui organise des trajets entre villes belges. Il relie les voyageurs qui proposent ou réservent un trajet aux administrateurs qui supervisent les agences, les véhicules et le service. Le projet couvre le parcours de réservation, le paiement simulé et la gestion des restrictions.

## Fonctionnalités et règles métier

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

## Architecture et technologies

```text
Navigateur Angular → /api via le proxy local → Spring MVC et Spring Security
                    Controller → Service → Repository JPA → PostgreSQL
```

| Couche | Technologies déclarées |
| --- | --- |
| Frontend | Angular 21.2, Angular Material 21.2, TypeScript 5.9, RxJS 7.8, Vitest 4 |
| Backend | Java 21, Spring Boot 3.5.16, Spring Security, Spring Data JPA, Hibernate |
| Authentification et API | JWT avec JJWT, BCrypt, Springdoc OpenAPI 2.8.8 |
| Persistance et environnement | PostgreSQL 15, Docker Compose, Maven Wrapper, npm |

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

## Modèle de données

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

Consulter le [modèle de données détaillé](docs/covoiturage/modele-donnees.md) pour les colonnes et contraintes. Les migrations historiques sont conservées dans [scripts/migrations](scripts/migrations). Vérifier toute évolution du schéma sur une copie isolée avant une intervention sur une base existante.

Le candidat conserve les montants en `BigDecimal` côté Java et en `numeric(19,2)` côté PostgreSQL. Les cinq colonnes concernées sont `paiements.montant`, `trajets.prix_total`, `trajets.prix_par_passager`, `vehicules.prix` et `voyageurs.solde`. Les DTO exposent ces montants sous forme de nombres JSON. Java reste responsable du calcul des prix, remboursements et sanctions.

### Valider la migration monétaire sur copie

1. Préparer une sauvegarde au format personnalisé PostgreSQL, hors du dépôt. Restaurer sur PostgreSQL 15 dans un conteneur de validation sans réseau ni port publié. La base et le conteneur de validation doivent être distincts de `transportService` et `gestiontransport-db`.
2. Identifier les cinq colonnes et contrôler types, valeurs non finies, fractions de centime et valeurs hors capacité. La [migration monétaire existante](scripts/migrations/issue-45-montants-bigdecimal.sql) refuse et annule toute valeur incompatible plutôt que de l’arrondir.
3. Appliquer le SQL exclusivement à la copie. Comparer les montants avant et après par identifiant, ainsi que les lignes des autres tables, le nombre de tables et les clés étrangères. Conserver `ddl-auto=validate` pour tester le démarrage du candidat sur cette structure.

Le 5 décembre 2026, la restauration isolée et la migration ont conservé les **28 valeurs comparées**, les **9 tables** et les **13 clés étrangères**. La fixture de la CI vérifie aussi le refus d'une fraction de centime, le rollback et la réexécution. La base locale d'origine reste en double précision jusqu'à une intervention séparément autorisée.

## Installation locale sous Windows

Prérequis : Git, un JDK 21, Docker Desktop avec Compose, Node.js 24 et npm. IntelliJ IDEA est facultatif. Ouvrir PowerShell à la racine du dépôt.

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
| `JWT_SECRET` | Clé privée de signature. Pour ce projet, fournir une valeur Base64 issue d’au moins 32 octets aléatoires |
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
| Swagger UI | http://localhost:8080/swagger-ui.html |
| OpenAPI JSON | http://localhost:8080/v3/api-docs |

Le [proxy Angular](frontend/proxy.conf.json) achemine `/api` vers `localhost:8080`. Le message « Angular is running in development mode » est attendu lors d’un lancement local.

## Connexion et comptes de démonstration

Le voyageur envoie son matricule à `POST /api/voyageurs/login`. L’administrateur envoie son adresse e-mail à `POST /api/auth/login`. Le serveur compare le mot de passe à son empreinte BCrypt puis émet un JWT signé. Angular conserve la session et transmet le jeton aux routes protégées. Le backend contrôle les droits, notamment le rattachement à une agence.

| Identifiant validé sur la base de démonstration locale | Profil |
| --- | --- |
| `G1001` | Voyageur GLOBAL |
| `S10001` | Voyageur AGENCE |
| `L10001` | Voyageur LIBRE |
| `admin@transport.com` | Administrateur GLOBAL |
| `admin.lyon@transport.com` | Administrateur AGENCE |

`admin.paris@transport.com` existe comme administrateur AGENCE dans la base locale observée. Il est hors périmètre de la réinitialisation et des cinq connexions testées.

Dans le terminal PowerShell d’IntelliJ, à la racine du projet :

```powershell
.\scripts\reset-and-verify-demo.ps1 -VerifyOnly
```

Retirer `-VerifyOnly` pour restaurer la sauvegarde en environnement isolé, demander masqués les nouveaux mots de passe et réinitialiser les trois voyageurs sur la cible locale. Fournir `-Backup` avec le chemin d’une sauvegarde PostgreSQL au format personnalisé. La commande vérifie ensuite les cinq comptes sur les ports 8080 et 4200. `-ResetAdminDemoAccounts` étend explicitement la réinitialisation aux deux administrateurs du tableau. La configuration IntelliJ `GestionTransportApplication` peut fournir le mot de passe PostgreSQL au processus local.

## Tests et validation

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

## Dépannage

| Symptôme | Vérification |
| --- | --- |
| Docker Compose refuse de démarrer | Vérifier Docker Desktop, le service `postgres`, le nom du volume externe et l’occupation de 5440 |
| Hibernate refuse le schéma | Vérifier la base ciblée et la compatibilité de ses tables et types avec la révision démarrée |
| Démarrage ou signature JWT en erreur | Vérifier la présence de `JWT_SECRET`, son format et la longueur de la clé décodée |
| HTTP 400 à la connexion | Vérifier les champs attendus et les contraintes de validation |
| HTTP 401 à la connexion | Vérifier l’identifiant saisi et le mot de passe, puis utiliser le mode `-VerifyOnly` pour les comptes de démonstration |
| HTTP 403 sur une route protégée | Vérifier le rôle, l’agence et le périmètre de la ressource |
| Erreur de proxy ou de réseau | Confirmer que Spring Boot écoute sur 8080 et qu’Angular est lancé avec `proxy.conf.json` |

## Documentation TFE et contribution

- [Analyse métier](docs/covoiturage/analyse-metier.md), [modèle de données](docs/covoiturage/modele-donnees.md) et [diagrammes](docs/validation/diagrammes-transport.md).
- [API et sécurité](docs/covoiturage/issue-5-api-securite.md), [réservations et paiements](docs/covoiturage/issue-4-reservation-paiement.md) et [traçabilité des validations](docs/finalisation/matrice-tracabilite.md).
- [Audit initial](docs/audit-initial.md) et [validation historique des comptes](docs/covoiturage/issue-7-validation.md). Ces documents conservent le contexte des anciennes étapes. Les commandes du présent README décrivent le démarrage courant.

`master` est la branche par défaut du dépôt et `develop` la branche d’intégration active. Les changements passent par une issue, une branche dédiée et une PR revue. La [CI](.github/workflows/validation.yml) vérifie le backend, le schéma PostgreSQL sur une copie et le frontend.

Le projet vise la démonstration académique. Un déploiement partagé nécessite une gestion dédiée des secrets, des sauvegardes testées, une supervision et une revue des droits. Les paiements restent simulés. Les pistes d’évolution comprennent les notifications de trajet, des indicateurs de service et davantage de scénarios de tests de bout en bout.
