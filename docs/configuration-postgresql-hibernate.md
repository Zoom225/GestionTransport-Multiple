# PostgreSQL et Hibernate

L’URL locale est `jdbc:postgresql://localhost:5454/transport_multiples`,
avec l’utilisateur `transport` et PostgreSQL 15. Compose publie le port
interne 5432 sur la boucle locale. Il conserve le volume
`gestiontransport-ci_postgres-demo`, dont les bases historiques
`gestiontransport_ci` et `gestiontransport_ci_tfe`. Voir le [guide de migration](../README.md#installation-et-migration).

application.properties définit l’URL, le pilote, le dialecte, la configuration
JWT, le port HTTP 8080 et le fuseau Africa/Abidjan. DB_URL remplace l’URL locale
par défaut lorsqu’elle est définie. Spring Boot importe le
.env local grâce à spring.config.import. Docker Compose lit le même fichier.
Les secrets DB_PASSWORD et JWT_SECRET restent privés. Le profil production
exige une URL, un utilisateur et une origine CORS. Les tests H2 utilisent leurs
propres propriétés. Le backend courant et la production utilisent Hibernate validate.

## Première initialisation

Après installation du schéma, uniquement si les tables sont vides et que les six comptes académiques sont souhaités, exécuter la commande suivante une fois, depuis la racine avec IntelliJ arrêté. Elle utilise la base unique. Aucun lancement quotidien supplémentaire n’est nécessaire.

Renseigner DEMO_ADMIN_PASSWORD et DEMO_VOYAGEUR_PASSWORD dans l’environnement
du terminal, via le gestionnaire de mots de passe. Fournir au moins 12 caractères
et au plus 72 octets UTF-8. Puis lancer l’initialisation une fois.

```powershell
$env:APP_SCHEDULING_ENABLED = 'false'
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=demo-fixture" "-Dspring-boot.run.arguments=--spring.main.web-application-type=none" "-Dspring-boot.run.jvmArguments=-Dspring.devtools.restart.enabled=false"
Remove-Item Env:DEMO_ADMIN_PASSWORD,Env:DEMO_VOYAGEUR_PASSWORD,Env:APP_SCHEDULING_ENABLED
```

Le profil écrit dans une transaction sérialisable, sur une base ivoirienne
autorisée et vide. Il ne réinitialise aucun compte. Les lieux proviennent du
catalogue central et BCrypt encode les mots de passe. Le profil est distinct
des démarrages habituels et exclu en production.

## IntelliJ

Ouvrir pom.xml comme projet Maven et sélectionner le JDK 21. Si IntelliJ
n’actualise pas le classpath, utiliser Reload All Maven Projects. Sélectionner **TransportMultiple** et cliquer sur Run.
Pour la source Database `transport_multiples`, choisir **User & Password**,
utiliser l’URL ci-dessus et enregistrer le mot de passe de `DB_PASSWORD`
dans le stockage sécurisé IntelliJ.

Conserver Hibernate en mode `validate`. Les profils de tests et de validation de schéma restent isolés de la base de travail.

## Création des tables depuis les entités

Un document activé par le profil `dev-schema` est inclus dans
`src/main/resources/application.properties`. Il définit `ddl-auto=update`,
désactive les fixtures et le planificateur et cible par défaut
`gestiontransport_ci_dev`. Il conserve ainsi les trois fichiers de configuration.

```powershell
# La base doit déjà exister. PostgreSQL n’est pas créé par Hibernate.
# DB_PASSWORD et JWT_SECRET doivent être définis dans ce terminal.
# Pour choisir une copie suffixée, définir DEV_SCHEMA_DB_URL.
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
