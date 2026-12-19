# Exécution Transport

Java 21 et versions du socle conservées. Package Java :
`com.transport.gestiontransport`, entrée `GestionTransportApplication`.

Cette étape adapte les noms du code et des API ; les concepts transport complets
(conducteurs, itinéraires, capacités, tarifs) restent à modéliser et valider.

## Backend et données

Depuis la racine du projet, exécuter `docker compose up -d`, `docker compose ps`
puis `.\mvnw.cmd spring-boot:run`. Spring Boot charge le fichier local `.env`.
La connexion utilise `jdbc:postgresql://localhost:5454/transport_multiples`
avec l’utilisateur `transport`. Renseigner `DB_PASSWORD` et une clé
`JWT_SECRET` aléatoire d’au moins 32 octets avant encodage en Base64.
Conserver `DEMO_DATA_ENABLED=false` sur une base métier.
[Configuration PostgreSQL et Hibernate](configuration-postgresql-hibernate.md)

Le démarrage normal et la production utilisent `ddl-auto=validate`. Le
profil `dev-schema` réserve `ddl-auto=update` à une base de développement
isolée. Les tables, colonnes et valeurs SQL historiques sont
explicitement conservées dans les mappings de compatibilité. La valeur Java/JSON
AGENCE correspond encore à la valeur SQL historique SITE, via des convertisseurs.

Maven empaquette le backend sous `target/gestiontransport-multiple-0.0.1-SNAPSHOT.jar`.
Le renommage du schéma préserve les données préexistantes. La qualification métier
des données reste une étape distincte.

## Contrats actuels

Swagger : `/swagger-ui.html`. OpenAPI : `/v3/api-docs`.

- `/api/agences`, `/api/vehicules`, `/api/trajets`, `/api/voyageurs`.
- `/api/reservations`, `/api/paiements`, `/api/indisponibilites-service`.
- Connexion administrateur : `/api/auth/login`.
- Connexion voyageur : `/api/voyageurs/login`.

Exemples de propriétés JSON : vehiculeId, agenceId, trajetId, voyageurId,
typeTrajet, typeVoyageur, nbPassagersActuels, prixParPassager.
Le rôle Spring de voyageur est VOYAGEUR, le type de gestionnaire est AGENCE.

Déployer ensemble backend/frontend. Les anciennes routes, anciens contrats et
anciennes sessions du navigateur ne sont pas repris : se reconnecter après
mise à jour. Une nouvelle clé JWT invalide aussi les anciens jetons.

## Frontend et vérification

Depuis frontend : `npm ci`, `npm start`. Le proxy REST vise le backend sur 8080.
L'espace voyageur est `/voyageur` ; l'administration expose `/admin/voyageurs`,
`/admin/trajets`, `/admin/agences`, `/admin/vehicules`, `/admin/indisponibilites`.

Backend : `mvn -B test`. Les tests standards utilisent H2 ; les tests PostgreSQL
sont activés avec POSTGRES_BASELINE_URL ciblant exclusivement une base isolée
nommée issue1_validation_<suffixe>, et DB_USER/DB_PASSWORD définis.

Frontend : `npm run build`, puis `npm test`.
Voir aussi [protocole de baseline](baseline-execution.md).
