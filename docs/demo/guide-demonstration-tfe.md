# Démonstration GestionTransport-Multiple — Côte d’Ivoire

Projet académique avec paiements simulés. Le scénario belge précédent est archivé
dans [le guide historique](../historique/guide-demonstration-belgique.md).

## Préparation

Depuis PowerShell à la racine, avec Docker Desktop opérationnel, Java 21 et Node.js 24 :

```powershell
.\demo.ps1 Prepare
.\demo.ps1 Start
.\demo.ps1 Test -Parcours
.\demo.ps1 Open -Identifiants
```

`Prepare` crée une nouvelle base `transport_demo_ci_<suffixe>`, sur le port 5545,
dans le projet Compose `gestiontransport-ci`. Les anciens volumes et bases restent
intacts. Ne pas restaurer une sauvegarde belge dans cette application XOF.
Les données de connexion sont générées et conservées localement ; ne pas les filmer.
Le parcours de test consomme le jeu. Pour une soutenance neuve : `demo.ps1 Stop`,
`demo.ps1 Reset`, puis `demo.ps1 Start`. Le nouveau jeu conserve l’ancienne base ;
`Prepare` seul réutilise la base active et ne remet pas les réservations à zéro.

## Profils et scénarios du jury

| Profil fictif | Scénario |
| --- | --- |
| G1001, GLOBAL | Proposer un trajet urbain ; montrer le chauffeur distinct des quatre places. |
| S10001, AGENCE | Présenter la fenêtre et le périmètre d’agence ; refus hors périmètre. |
| L10001, LIBRE | Rechercher Yopougon → Plateau, payer la réservation en attente puis consulter l’historique. |
| F10002, LIBRE suspendu | Montrer la dette de 10 000 FCFA et la suspension de 168 h ; un règlement anticipé ne lève pas la suspension. |
| Administrateur GLOBAL | Consulter toutes les agences et les ressources autorisées. |
| Administrateur AGENCE | Montrer uniquement son périmètre et le refus d’un accès inter-agences. |

Les emails des deux administrateurs sont affichés par le lanceur. Certains identifiants
techniques antérieurs sont conservés pour préserver les tests et les relations ; ils
ne désignent pas l’implantation géographique des nouvelles agences fictives.

1. Présenter l’accueil, les illustrations originales et les langues FR/EN.
2. Rechercher Yopougon → Plateau ; montrer les groupes de destinations et le refus
   d’un départ identique à l’arrivée.
3. Créer un trajet urbain à une date future compatible avec la catégorie et les horaires.
4. Réserver une place, payer **2 500 FCFA**, vérifier confirmation et nombre de places.
5. Refuser une deuxième réservation active, annuler puis vérifier le remboursement simulé.
6. Montrer trajet complet, trajet privé et invitations, paiement expiré, historique,
   véhicule indisponible et date de fermeture d’agence.
7. Montrer le profil suspendu et les refus métier ; distinguer dette et durée de suspension.
8. Démontrer les autorisations administratives et terminer par Swagger/OpenAPI.

Les agences fictives sont Mobilité Abidjan, Bouaké, Yamoussoukro, San-Pédro et Korhogo.
Leurs adresses sont explicitement fictives. Les trajets urbains sont privilégiés pour
la présentation ; Bouaké → Korhogo et Yamoussoukro → Bouaké illustrent le catalogue.
Les **90 minutes** sont un créneau simulé de gestion, jamais une estimation de conduite.
La pause demeure de 15 minutes ; expiration et suspension restent de 30 minutes et 168 heures.

## Vérification et limites

Swagger : http://localhost:8080/swagger-ui/index.html ; OpenAPI : http://localhost:8080/v3/api-docs.
Le proxy Angular sert `/api` depuis localhost:4200. Le fuseau métier est Africa/Abidjan,
y compris avec un navigateur configuré en Europe/Brussels.

Les [preuves réellement obtenues et limites](../refactoring-cote-ivoire.md) font foi.
Les captures CI portent le nom d’artefact `preuves-navigateur-ivoire`. Les tests locaux
avec API simulées ne remplacent pas les parcours de la nouvelle base PostgreSQL.
Si Docker Desktop ne démarre pas, conserver ses volumes et utiliser les validations CI ;
ne pas annoncer une répétition locale réussie.
