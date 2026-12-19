# Démonstration GestionTransport-Multiple — Côte d’Ivoire

Projet académique avec paiements simulés. Le scénario belge précédent est archivé
dans [le guide historique](../historique/guide-demonstration-belgique.md).

## Préparation

Suivre le [lancement IntelliJ](../../README.md#lancement-intellij). Les réservations et paiements persistent. Adapter les dates et choisir un trajet futur disponible.

## Défense devant le jury

Suivre le [guide des quatre voyageurs et des deux administrateurs](guide-defense-4-voyageurs.md).
Le jeu initial contient ces six comptes. Les validations de pleine capacité
utilisent des voyageurs supplémentaires dans la suite PostgreSQL.

Les agences fictives sont Mobilité Abidjan, Bouaké, Yamoussoukro, San-Pédro et Korhogo.
Leurs adresses sont explicitement fictives. Les trajets urbains sont privilégiés pour
la présentation ; Bouaké → Korhogo et Yamoussoukro → Bouaké illustrent le catalogue.
Les **90 minutes** sont un créneau simulé de gestion, jamais une estimation de conduite.
La pause demeure de 15 minutes ; expiration et suspension restent de 30 minutes et 168 heures.

## Vérification et limites

Swagger est disponible sur `http://127.0.0.1:8080/swagger-ui/index.html` et
OpenAPI sur `http://127.0.0.1:8080/v3/api-docs`.
Le proxy Angular sert `/api` depuis `127.0.0.1:4200`. Le fuseau métier est Africa/Abidjan,
y compris avec un navigateur configuré en Europe/Brussels.

Les [preuves réellement obtenues et limites](../refactoring-cote-ivoire.md) font foi.
Les captures CI portent le nom d’artefact `preuves-navigateur-ivoire`. Les tests locaux
avec API simulées ne remplacent pas les parcours de la nouvelle base PostgreSQL.
Si Docker Desktop ne démarre pas, conserver ses volumes et utiliser les validations CI ;
ne pas annoncer une répétition locale réussie.
