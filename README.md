# GestionTransport-Multiple — Le covoiturage en Côte d’Ivoire

**Voyagez autrement, partout en Côte d’Ivoire.**

[Journal de développement](docs/suivi-projet/journal-de-developpement.md) · [Chronologie Git](docs/suivi-projet/chronologie-du-projet.md) · [Annexe de soutenance (PDF)](docs/soutenance/Journal-Transport.pdf)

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

[Parcours du code, responsabilités et tests ciblés](docs/architecture-application.md)

[Guide de démonstration et cahier des charges actualisés](docs/soutenance/README.md)

## Table des matières

- [Tarifs d’inscription sur l’accueil](#tarifs-dinscription-sur-laccueil)
  - [Comparaison des catégories GLOBAL, AGENCE et LIBRE](#comparaison-des-catégories-global-agence-et-libre)
- [Gestion des comptes](#gestion-des-comptes)
- [Statistiques et zones VIP](#statistiques-et-zones-vip)
- [État de la localisation](#état-de-la-localisation)
- [Configuration et connexion PostgreSQL](#configuration-et-connexion-postgresql)
  - [Démarrage PostgreSQL](#démarrage-postgresql)
  - [Démarrage du backend](#démarrage-du-backend)
  - [Démarrage du frontend](#démarrage-du-frontend)
  - [Connexion IntelliJ Database](#connexion-intellij-database)
  - [Vérification PostgreSQL](#vérification-postgresql)
  - [Comptes de démonstration](#comptes-de-démonstration)
  - [Repères pour la soutenance](#repères-pour-la-soutenance)
- [Démonstration et sauvegardes](#démonstration-et-sauvegardes)
- [Compilation et tests](#compilation-et-tests)
- [Image Docker](#image-docker)
- [Localisation et règles métier](#localisation-et-règles-métier)
- [Sécurité et documentation](#sécurité-et-documentation)

## Tarifs d’inscription sur l’accueil

La section « Devenir voyageur » présente les trois catégories et leurs frais d’inscription annuels, affichés pour une durée de 12 mois. Le tableau ci-dessous précise les tarifs, les agences accessibles et les délais de chaque catégorie. Les accès restent soumis aux périmètres contrôlés par le serveur.

L’inscription et son règlement sont effectués auprès du responsable. Le bloc est informatif, en français et en anglais. Aucun achat en ligne, changement de catégorie ou contrôle automatique d’expiration d’adhésion n’est ajouté. Le tarif d’une place reste distinct et utilise le montant partagé de l’application.

### Comparaison des catégories GLOBAL, AGENCE et LIBRE

Dans le code actuel, les catégories se distinguent par le **périmètre des agences accessibles** et le **délai d’anticipation pour créer ou réserver un trajet**.

| Catégorie | Agences accessibles | Anticipation maximale | Inscription annuelle affichée |
| :--- | :--- | ---: | ---: |
| **GLOBAL** | Toutes les agences autorisées du réseau | **21 jours** | **10 000 FCFA** |
| **AGENCE** | Uniquement son agence de rattachement | **14 jours** | **5 000 FCFA** |
| **LIBRE** | Toutes les agences autorisées du réseau | **5 jours** | **1 000 FCFA** |

**Lecture du tableau** — L’anticipation maximale s’applique à la création et à la réservation d’un trajet. Les autorisations d’accès aux agences restent applicables dans les trois cas.

**Prix commun aux trois catégories** — Une place coûte **2 500 FCFA**, à régler séparément de l’inscription annuelle. Le chauffeur est fourni par l’agence du véhicule.

**Exemple** — Pour un départ dans 15 jours, GLOBAL peut déjà organiser ou réserver le trajet. AGENCE doit attendre que le départ soit dans 14 jours maximum et choisir son agence de rattachement. LIBRE doit attendre que le départ soit dans 5 jours maximum.

Pour S10001, de catégorie **AGENCE**, les trajets doivent donc utiliser un véhicule de l’Agence Mobilité Abidjan. Cette règle s’applique à la création comme à la réservation. Le chauffeur est fourni par cette agence.

Les trois catégories restent soumises aux mêmes règles de disponibilité, de paiement et de suspension. La création exige aussi l’autorisation d’organiser des trajets attribuée par le responsable.

**Entre GLOBAL et LIBRE, la distinction fonctionnelle reste limitée à une anticipation plus grande pour GLOBAL.** Le tarif supérieur affiché ne correspond pas à d’autres avantages fonctionnels implémentés. AGENCE bénéficie d’un délai intermédiaire et conserve un périmètre limité à son agence de rattachement.

Les fenêtres et les périmètres sont contrôlés dans [ReglesParticipation.java](src/main/java/com/transport/gestiontransport/service/impl/ReglesParticipation.java), par les méthodes **verifierConditionsTrajet** et **verifierAgenceOrganisateur**. Les tarifs informatifs sont définis dans [MembershipPlansComponent](frontend/src/app/features/home/components/membership-plans.component.ts).

## Gestion des comptes

Dans **Administration → Comptes**, rechercher par nom, identifiant ou agence et filtrer par statut. Un administrateur global gère les voyageurs et les autres administrateurs. Un administrateur local gère les voyageurs de son agence. La désactivation révoque les sessions sans effacer l’historique. Une réactivation exige une nouvelle connexion.

**Base existante** — Sauvegarder puis vérifier la restauration sur une copie. Après la migration VIP si nécessaire, exécuter la [migration des statuts](scripts/migrations/statuts-comptes.sql) dans une transaction sur la base concernée avant le démarrage. Le schéma neuf inclut ces colonnes. Les comptes existants restent actifs. Les jetons émis avant cette version nécessitent une nouvelle connexion. Les invitations et la récupération du mot de passe restent à développer.

Voir le [guide des comptes](docs/demo/gestion-comptes.md) pour les méthodes, les tests et les contrôles SQL.

## Statistiques et zones VIP

Consulter [l’audit fonctionnel](docs/audit-fonctionnel-transport.md) pour reproduire les contrôles d’accès et comparer les recettes affichées avec PostgreSQL.

| Action | Qui peut la réaliser ? | API |
| --- | --- | --- |
| Consulter les réservations, les demandes en attente et les recettes sur le tableau de bord | Administrateur global pour le réseau ou administrateur local pour son agence | `GET /api/admin/statistiques` |
| Consulter ou modifier les zones VIP dans **Administration → Voyageurs → Zones VIP** | Administrateur global | `GET` et `PUT /api/admin/voyageurs/{id}/zones-vip` |

### Organiser un trajet et payer sa place

Seul un voyageur autorisé peut créer un trajet public ou privé. L’agence du véhicule fournit un chauffeur disponible. Ce chauffeur appartient à son équipe et ne possède aucun compte client. Les quatre places sont destinées aux voyageurs, dont l’organisateur. L’administrateur gère les ressources et consulte les trajets.

1. Connectez-vous avec G1001, créez un trajet public à J+2 sur un créneau libre et ouvrez **Mes réservations**.
2. Payez la place de l’organisateur (2 500 FCFA). Le compteur indique 1/4. Le chauffeur reste hors compteur.
3. Avec L10001, rejoignez le même trajet et payez. Le compteur passe à 2/4. Pour un trajet privé, invitez jusqu’à trois autres voyageurs par matricule.
4. Si l’organisateur se désiste, il annule tout le trajet dans son profil. Si son paiement expire, le traitement automatique annule le trajet et rembourse les autres paiements simulés.

### Consentement financier à la création

Pour un trajet privé, le voyageur doit cocher l’engagement financier. La publication à H−24 reste facultative et indépendante. L’API POST /api/trajets exige le booléen JSON `"consentementFinancier": true` pour PRIVE. Un trajet public ne reçoit aucun horodatage financier.

Sur une base existante, sauvegarder puis exécuter [la migration additive](scripts/migrations/consentement-financier.sql) avant de démarrer la nouvelle API. La colonne `trajets.consentement_financier_le` conserve l’instant serveur de la création acceptée (timestamptz), associé à l’organisateur. L’heure de clic du navigateur ne fait pas foi. Une conversion ultérieure conserve la date. Les anciennes lignes restent NULL, sans nouveau complément automatique en l’absence de consentement. Les règlements et dettes déjà émis suivent leur cycle normal.

### Complément de l’organisateur privé

Le trajet public dès sa création ne donne lieu à aucun complément. Pour un trajet privé avec chauffeur d’agence, l’accord financier est obligatoire à la création. Une seconde case facultative autorise la publication des places libres dans les 24 h précédant le départ. Cette publication conserve l’engagement financier accepté.

Au départ, si la place de l’organisateur est confirmée, le traitement automatique fige le montant des places restantes. Un trajet annulé ou complet ne donne lieu à aucun règlement supplémentaire.

| Places confirmées | Complément |
| --- | ---: |
| 1 | 7 500 FCFA |
| 2 | 5 000 FCFA |
| 3 | 2 500 FCFA |
| 4 | 0 FCFA |

Dans **Mon profil**, le bouton **Payer le complément** enregistre un règlement simulé. Le délai de 24 h commence à l’émission effective du complément. La date limite est affichée en heure d’Abidjan. Avant cette limite, la participation reste autorisée sauf autre restriction. Dès l’échéance, le non-paiement entraîne une suspension de 168 h et un solde en retard. Le règlement tardif solde uniquement le complément concerné et ne raccourcit pas la suspension. Après sept jours le montant impayé reste bloquant.

Le traitement nécessite la planification active de GestionTransportApplication. Le profil Swagger-local la désactive. Les anciennes sanctions restent consultables et réglables à leur montant historique.

**Base existante** — sauvegarder la base puis appliquer [la migration des chauffeurs](scripts/migrations/chauffeurs-agence.sql) dans une transaction avant de démarrer la nouvelle version. Les anciens trajets gardent leur conducteur, leurs paiements et leurs réservations. Pour chaque agence, enregistrer ses chauffeurs dans la table chauffeurs_agence avec un code unique, le nom, l’identifiant de l’agence et le statut actif. La base de soutenance neuve initialise deux chauffeurs par agence. Sans chauffeur disponible, la création est refusée.

### Supprimer un trajet créé par erreur

Dans **Administration → Trajets**, choisir **Supprimer** puis vérifier le numéro, le parcours et le départ avant de confirmer. La suppression est définitive. La liste se met à jour après la réponse HTTP 204.

`DELETE /api/trajets/{id}` est réservé aux administrateurs dans leur périmètre. Le service verrouille le trajet et vérifie que le départ est futur en heure ivoirienne, que le statut est PLANIFIE et que le trajet ne comporte aucun passager, aucune réservation même annulée, aucune sanction ni restriction liée. Une ancienne réservation peut donc entraîner un refus même si le compteur affiche zéro passager. L’annulation conserve l’historique et reste une opération distincte.

Le serveur calcule les recettes en FCFA à partir des paiements au statut `PAYE`. Un remboursement retire le montant des recettes. Les indicateurs ne nécessitent qu’une requête de statistiques, quel que soit le nombre de trajets.

Pour limiter un voyageur `GLOBAL`, activer le profil VIP et choisir les agences autorisées. La zone d’un trajet correspond à l’agence de son véhicule. **Retirer toutes les agences en gardant la limitation active bloque toutes les zones.** Désactiver la limitation rétablit le périmètre GLOBAL.

Les [étapes de démonstration](docs/demo/zones-vip-et-dettes.md) relient chaque action aux méthodes Java et Angular, puis aux tests de suspension et de dette. Le [guide de consolidation](docs/consolidation-transport.md) détaille les indicateurs du tableau de bord.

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
| Database | `tranport_multiples` |
| Username | `transport` |
| Password | Variable `DB_PASSWORD` dans le fichier local `.env` |
| Authentication | User & Password |
| Driver | `org.postgresql.Driver` |
| URL JDBC | `jdbc:postgresql://localhost:5454/tranport_multiples` |
| Schéma | `public` |
| ORM | Hibernate |
| Persistance | Spring Data JPA |
| Hibernate `ddl-auto` | `validate` |
| Nombre de tables | 11 |
| Nombre de clés étrangères | 17 |
| Nombre de séquences | 9 |
| Nombre de voyageurs | 4 |
| Nombre d’administrateurs | 2 |
| Nombre d’agences | 5 |

Sous Windows, utiliser Docker Desktop en mode Linux, Java 21 avec `JAVA_HOME`
et Node.js 24. Depuis la racine, copier `.env.example` en `.env` si le fichier
n’existe pas. Renseigner `DB_PASSWORD` et définir `JWT_SECRET` avec une clé Base64
encodant au moins 32 octets aléatoires. Compose et Spring Boot lisent le fichier
local avec des lignes `CLE=valeur` sans guillemets. Une variable d’environnement
`DB_URL` a priorité sur la valeur locale.

### Démarrage PostgreSQL

Depuis la racine du projet, démarrer PostgreSQL et vérifier que le service est `healthy`.

```powershell
docker compose up -d
docker compose ps
```

Sur un volume neuf, suivre la première préparation de la base décrite dans le
[guide PostgreSQL et Hibernate](docs/configuration-postgresql-hibernate.md).

Pour une base ivoirienne créée avant les zones VIP, sauvegarder la base et vérifier la restauration sur une copie. Appliquer ensuite la [migration VIP](scripts/migrations/zones-vip.sql) à la base concernée avant le démarrage. Elle ajoute la colonne `voyageurs.vip` et la table `voyageur_zones_vip`. Les comptes existants conservent leurs droits par défaut. Le [schéma neuf](scripts/schema-cote-ivoire.sql) inclut déjà ces changements.

### Démarrage du backend

Depuis la racine, utiliser le Maven Wrapper fourni avec le projet.

```powershell
.\mvnw.cmd spring-boot:run
```

Dans IntelliJ, ouvrir la racine du dépôt comme projet Maven avec le SDK 21. Choisir **une seule** configuration puis cliquer sur **Run**.

| Configuration | Usage |
| --- | --- |
| [TransportMultiple](.run/GestionTransport-Multiple.run.xml) | Démarrage habituel avec les paramètres du projet |
| [Swagger local (8080)](.run/Swagger-local.run.xml) | Démonstration sur `127.0.0.1` avec les traitements planifiés désactivés |

Les deux configurations utilisent la racine du dépôt pour charger `.env`. Pour tester les expirations automatiques, utiliser **TransportMultiple** avec la planification active. Arrêter la première instance avant de changer de configuration.

Attendre le message `Started GestionTransportApplication`, puis ouvrir [Swagger UI](http://localhost:8080/swagger-ui/index.html). Si la page reste inaccessible, vérifier [la santé du serveur](http://localhost:8080/actuator/health) et [le document OpenAPI](http://localhost:8080/v3/api-docs). Si le serveur ne répond pas, consulter la console IntelliJ et vérifier PostgreSQL, la migration VIP et la disponibilité du port 8080.

### Démarrage du frontend

Ouvrir un autre terminal depuis la racine du projet.

```powershell
cd frontend
npm ci
npm start
```

Exécuter `npm ci` uniquement lors de la première installation ou quand
`frontend/package-lock.json` change. Utiliser ensuite `npm start` pour les
démarrages habituels.

Arrêter Angular et Maven avec Ctrl+C dans leurs terminaux, ou arrêter le backend
dans IntelliJ, puis exécuter docker compose stop depuis la racine pour arrêter PostgreSQL.

| Service | Adresse ou paramètre |
| --- | --- |
| Accueil | [localhost:4200](http://localhost:4200) |
| Connexion voyageur | [localhost:4200/voyageur](http://localhost:4200/voyageur) |
| Connexion administrateur | [localhost:4200/admin/login](http://localhost:4200/admin/login) |
| API Spring Boot | `http://localhost:8080/api` |
| Documentation Swagger | [Swagger UI](http://localhost:8080/swagger-ui/index.html) |
| Santé du backend | [Actuator Health](http://localhost:8080/actuator/health) |

### Connexion IntelliJ Database

Dans la fenêtre **Database**, créer une source via **New → Data Source → PostgreSQL**.
Dans l’onglet **General**, sélectionner **User & Password**, renseigner les champs du
tableau et copier la valeur locale de `DB_PASSWORD` dans **Password**. Cliquer sur
**Test Connection**, puis sur **Apply**. Sélectionner le schéma `public` dans l’onglet
**Schemas**.

### Vérification PostgreSQL

Exécuter ces requêtes dans la console SQL de la source IntelliJ.

```sql
SELECT current_database(), current_user;

SELECT COUNT(*) FROM voyageurs;

SELECT id, matricule FROM voyageurs ORDER BY id;
```

La première requête doit renvoyer `tranport_multiples` et `transport`. Les autres
doivent confirmer les quatre matricules du tableau ci-dessous.

### Comptes de démonstration

Saisir le matricule dans le formulaire Voyageur et l’adresse email dans le
formulaire Administration. Les profils et les périmètres sont attribués au compte.

Le jeu local consulté comprend les **quatre voyageurs** suivants. Ce tableau décrit le rattachement et le périmètre de leur catégorie, sous réserve de l’état du compte.

| Voyageur | Catégorie | Agence de rattachement | Périmètre des trajets |
| :--- | :--- | :--- | :--- |
| **G1001** · Alex Démo | GLOBAL | Agence Mobilité Abidjan | Réseau autorisé |
| **S10001** · Sam Démo | AGENCE | Agence Mobilité Abidjan | Son agence d’Abidjan uniquement |
| **L10001** · Lou Démo | LIBRE | Aucune | Réseau autorisé |
| **F10002** · Charlie Démo | LIBRE | Agence Mobilité Abidjan | Réseau autorisé |

**Réseau autorisé** désigne l’ensemble des agences accessibles au compte selon ses autorisations.

**Le rattachement à Abidjan limite uniquement le voyageur de catégorie AGENCE.** Pour GLOBAL et LIBRE, ce rattachement ne limite pas à lui seul les agences utilisables. Une limitation d’agences supplémentaire, configurée dans les zones VIP, reste applicable si elle est activée.

La création exige l’autorisation **« Autoriser ce voyageur à organiser des trajets »**, attribuée par le responsable. Ces possibilités restent soumises aux restrictions du compte, aux paiements et aux disponibilités du véhicule et du chauffeur fourni par l’agence.

Pour la soutenance, G1001 sert au parcours principal de création publique ou privée, invitations, paiement, confirmation, annulation et remboursement. S10001 illustre les droits de son agence et les refus hors périmètre. L10001 illustre le profil sans agence et sa fenêtre de 5 jours. F10002 sert au scénario de restriction historique, avec une ancienne sanction forfaitaire de 10 000 FCFA, son motif, son historique et sa suspension. Sa catégorie reste **LIBRE**, même lorsque sa participation est suspendue.

| Matricule | Identifiant de connexion | Catégorie | Périmètre |
| --- | --- | --- | --- |
| `AD1001` | `admin@transport.com` | GLOBAL | Ressources du réseau |
| `AD1002` | `admin.lyon@transport.com` | AGENCE | Agence Mobilité Abidjan |

Renseigner `DEMO_ADMIN_PASSWORD` et `DEMO_VOYAGEUR_PASSWORD` dans le fichier
local `.env`. Les deux mots de passe configurés servent directement à la
connexion des comptes de la nouvelle copie. Si un jeu est déjà sélectionné,
arrêter le lanceur puis exécuter `.\demo.ps1 Reset` pour préparer et sélectionner
une copie avec ces identifiants. `Prepare` réutilise la copie active si elle existe.

Le lanceur vérifie les six empreintes BCrypt sur la nouvelle copie locale avant
de l’activer et conserve ses identifiants chiffrés par base dans
`.local-validation/ci-demo/`. Les anciennes copies gardent leurs identifiants.
Conserver le manifeste et son fichier d’identifiants chiffré, lorsqu’il existe,
avec la sauvegarde. Ce fichier est lié au compte Windows qui l’a créé.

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

## Démonstration et sauvegardes

demo.ps1 reste disponible pour préparer ou restaurer une copie isolée
transport_demo_ci_<suffixe>, sauvegarder avec pg_dump, et exécuter les parcours guidés.
Prepare et Reset installent le schéma PostgreSQL, puis le profil demo-fixture
initialise quatre voyageurs et deux administrateurs via JPA et BCrypt dans la
nouvelle copie. Pour la démo guidée, les ports HTTP doivent être libres sur
`127.0.0.1`.

```powershell
.\demo.ps1 Prepare
.\demo.ps1 Start
.\demo.ps1 Test -Parcours
.\demo.ps1 Status
```

Le lanceur affiche l’adresse locale `http://127.0.0.1:4200` pour Angular et
`http://127.0.0.1:8080/swagger-ui/index.html` pour Swagger.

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
- 119 lieux publics sourcés, exposés par `/api/trajets/lieux`. Les lieux affectés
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

- [Démonstration des zones VIP et des dettes](docs/demo/zones-vip-et-dettes.md) — Pour une base ivoirienne antérieure, appliquer la [migration VIP](scripts/migrations/zones-vip.sql) sur une copie sauvegardée avant le démarrage.
- [Guide de démonstration](docs/demo/guide-demonstration-tfe.md)
- [Analyse métier, personas et règles](docs/covoiturage/analyse-metier.md)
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

## Dossier de soutenance

- [Guide de démonstration et index de 82 méthodes](docs/soutenance/Guide-demonstration.pdf)
- [Cahier des charges, diagrammes et dictionnaire PostgreSQL](docs/soutenance/Cahier-des-charges.pdf)

Les liens de code pointent vers la révision annotée `3c8c28a`. Le modèle physique décrit dix tables et quinze clés étrangères, y compris les zones VIP.
