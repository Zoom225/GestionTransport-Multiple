# Démonstration GestionTransport-Multiple — Côte d’Ivoire

Projet académique avec paiements simulés. Le scénario belge précédent est archivé
dans [le guide historique](../historique/guide-demonstration-belgique.md).

## Préparation

Depuis PowerShell à la racine, avec Docker Desktop opérationnel, Java 21 et Node.js 24 :

```powershell
.\demo.ps1 Prepare
.\demo.ps1 Start
.\demo.ps1 Test -Parcours
```

`Prepare` crée une base `transport_demo_ci_<suffixe>` si aucun jeu n’est sélectionné.
Le projet Compose `gestiontransport-ci` utilise le port externe indiqué dans le
[tableau PostgreSQL du README](../../README.md#configuration-et-connexion-postgresql).
Les anciens volumes et bases restent
intacts. Ne pas restaurer une sauvegarde belge dans cette application XOF.
Les comptes utilisent les deux mots de passe définis dans `.env` lors de la
préparation. La copie conserve ses propres identifiants chiffrés.
Le parcours de test consomme le jeu. Pour une soutenance neuve : `demo.ps1 Stop`,
`demo.ps1 Reset`, puis `demo.ps1 Start`. Le nouveau jeu conserve l’ancienne base ;
`Prepare` seul réutilise la base active et ne remet pas les réservations à zéro.

## Défense devant le jury

Suivre le [guide des quatre voyageurs et des deux administrateurs](guide-defense-4-voyageurs.md).
Le nouveau jeu isolé contient ces six comptes. Les validations de pleine capacité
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
