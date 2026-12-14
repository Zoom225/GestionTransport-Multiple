# PostgreSQL et Hibernate

## Connexion locale vérifiée

Le 14 décembre 2026, la démonstration active utilise la base
`transport_demo_ci_8c3a983ed440`, l’utilisateur `transport_demo` et le port
`127.0.0.1:5545`, publié vers PostgreSQL 5432 dans le conteneur dédié.
`demo.ps1 Status` indique le nom sélectionné par le lanceur.

`application.properties` rend visibles l’URL, le nom de la base, le port,
l’utilisateur, le pilote `org.postgresql.Driver`, le dialecte
`org.hibernate.dialect.PostgreSQLDialect` et les paramètres Hibernate.
`DB_URL` prend priorité sur l’URL locale. À défaut, `DB_HOST`, `DB_PORT`
et `DB_NAME` permettent de changer ses composantes. `DB_PASSWORD` et
`JWT_SECRET` sont obligatoires et restent hors du dépôt.

Le profil `production` exige une URL et un utilisateur explicites, conserve
`ddl-auto=validate` et exige l’origine CORS. Les tests utilisent leur configuration
H2 indépendante, avec leur pilote et dialecte. Le test du profil de production
crée son schéma exclusivement dans H2 en mémoire.

## IntelliJ

Le lanceur **GestionTransport CI - Backend Java 21 JAR (8080)** du poste utilise
le JAR Spring Boot autonome, qui embarque les dépendances nécessaires. Le module
Java personnel actuellement importé dans l’IDE ne fournit pas le classpath Maven
complet. La configuration Spring Boot **GestionTransportApplication** a également
été alignée sur la base ivoirienne active et nécessite un import Maven complet
pour lancer directement les classes.

Les paramètres et secrets personnels restent ignorés par Git. Compiler avec
`.\mvnw.cmd package` après une modification, sélectionner le lanceur JAR puis
cliquer sur la flèche verte. Le serveur PostgreSQL doit être démarré et le port
HTTP libre. Le lanceur Maven partagé constitue aussi une entrée directe depuis l’IDE.

Sur un autre poste, définir `DB_PASSWORD` et `JWT_SECRET` dans les variables
d’environnement de la configuration IntelliJ. Renseigner `DB_URL` si la base
sélectionnée diffère de la valeur locale documentée. Le lancement Maven partagé
`TransportMultiple` utilise également ces variables.

```powershell
# Depuis un terminal dont DB_PASSWORD et JWT_SECRET sont déjà définis
.\mvnw.cmd spring-boot:run
```

Le nom dynamique de la démonstration permet de conserver chaque copie lors
d’un Reset. Un nom fixe de présentation `gestiontransport_ci` peut être utilisé
via `DB_NAME` après création et préparation explicites de cette base.
La base de développement fixe créée pour cette vérification est
`gestiontransport_ci_dev`, distincte du jeu de présentation.

## Création des tables depuis les entités

Un document activé par le profil `dev-schema` est inclus dans
`src/main/resources/application.properties`. Il définit `ddl-auto=update`,
désactive les fixtures et le planificateur et cible par défaut
`gestiontransport_ci_dev`. Il conserve ainsi les trois fichiers de configuration.

```powershell
# La base doit déjà exister. PostgreSQL n’est pas créé par Hibernate.
# DB_PASSWORD et JWT_SECRET doivent être définis dans ce terminal.
# Retirer une ancienne DB_URL du terminal pour employer la base par défaut du profil.
Remove-Item Env:DB_URL -ErrorAction SilentlyContinue
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev-schema"
```

La garde de démarrage réserve ce profil aux bases PostgreSQL nommées
`gestiontransport_ci_dev` ou `gestiontransport_ci_dev_<suffixe>`.
Elle refuse une base de démonstration existante, la base historique et
la combinaison avec le profil de production. Les contrôles de schéma historique
et de montants existants restent exécutés avant Hibernate.

Le mode habituel reste `validate` pour la démonstration, les bases existantes
et la production. Hibernate vérifie les mappings au démarrage. Le profil de
développement applique les évolutions de mappings sur sa base dédiée.
[Initialisation Spring Boot](https://docs.spring.io/spring-boot/3.5/how-to/data-initialization.html),
[priorité des paramètres](https://docs.spring.io/spring-boot/3.5/reference/features/external-config.html).

## Schéma observé sur la nouvelle base isolée

| Élément | Génération Hibernate update | Schéma SQL de démonstration |
| --- | --- | --- |
| Tables | 9 | 9 |
| Clés étrangères | 13 | 13 |
| Séquences d’identité | 9 | 9 |
| Index, clés primaires et unicités comprises | 18 | 21 |
| Contraintes CHECK | 11 | 12 |

Une insertion d’agence a produit un identifiant par la séquence PostgreSQL.
La transaction de vérification a été annulée et la table est restée vide.
La génération couvre les trois index de recherche et de créneaux déclarés
sur `Trajet`, les unicités déclarées et les contrôles d’énumérations Hibernate.

Les éléments SQL supplémentaires à préserver sont les suivants.

- `ck_trajets_covoiturage` contrôle notamment les destinations distinctes et
  l’ordre des dates.
- `ck_suspension_168h` contrôle la durée de suspension.
- `ck_voyageurs_type` contrôle les valeurs du convertisseur de rôle.
- `ck_trajets_geographie_120` relie mode, destinations, communes et lieux.
- `ux_reservations_actives` garantit l’unicité conditionnelle des réservations.
- `idx_restrictions_suspension` et `idx_trajets_organisateur` complètent les index JPA.

Le total des CHECK diffère aussi parce que Hibernate génère des contrôles
d’énumérations sur les communes secondaires et le mode de déplacement.
L’unicité de la restriction par trajet est créée par JPA sous un nom différent
de l’index SQL `uq_restrictions_trajet_origine`.

Pour préparer le schéma métier complet sur une **base ivoirienne neuve**,
utiliser `scripts/schema-cote-ivoire.sql` avec le lanceur existant.
Les scripts de migration, notamment `issue-120-points-rendez-vous.sql`,
servent aux copies compatibles et possèdent leurs propres gardes.
La base expérimentale `gestiontransport_ci_dev` sert à montrer la génération
JPA. Les parcours de réservation et paiement sont validés sur le schéma SQL
complet de la démonstration.

## Commandes existantes

```powershell
.\compile-all.ps1
.\demo.ps1 Status
.\demo.ps1 Start
.\demo.ps1 Test -Parcours
```

Le lanceur fournit toujours une URL dynamique, ce qui prend priorité sur les
valeurs locales. Docker et GitHub Actions continuent de fournir leurs variables
de connexion pour leurs environnements dédiés.
