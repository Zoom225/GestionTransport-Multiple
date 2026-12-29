# Transition sûre vers « conducteur = chauffeur d'agence »

## Décision métier (issue #177)
Pour **toute nouvelle création**, un voyageur est organisateur et éventuellement passager payant parmi les quatre places ; il n'est **jamais** conducteur. Le serveur affecte automatiquement un `ChauffeurAgence` actif, de la même agence que le véhicule, et sans chevauchement de créneau. Si aucun n'est disponible, le trajet n'est pas créé.

La PR #173 a instauré cette règle dans `TrajetServiceImpl.creerTrajet`, confirmé par ses tests. La PR #178 la renforce : même si `ChauffeurAgenceRepository.verrouillerEquipe` renvoie un personnel inactif ou étranger à l'agence, le service le refuse.

## Pourquoi l'ancienne relation existe encore

`trajets.chauffeur_id` référence historiquement `voyageurs.id` ; les trajets actuels utilisent `trajets.chauffeur_agence_code` référençant `chauffeurs_agence.code`. Le `CHECK ck_trajet_chauffeur_unique` exige une et une seule de ces références. Les codes Java du domaine, les DTO et certains tests peuvent encore lire les trajets historiques via `getChauffeur()`. Les supprimer mécaniquement effacerait des informations ou rendrait les anciens trajets illisibles.

Les données des réservations, paiements, sanctions et comptes sont **intangibles** pendant cette transition. Un compte voyageur ne doit pas être converti automatiquement en employé d'agence : il n'existe pas de correspondance historique prouvée.

## Diagnostic obligatoire, lecture seule

1. Arrêter toute ancienne application utilisant `ddl-auto=update` sur la base de travail et inventorier les instances.
2. Effectuer un `pg_dump` vérifié, puis un `pg_restore` dans une **nouvelle copie PostgreSQL isolée**.
3. Exécuter `scripts/diagnostics/audit-conducteur-historique.sql` avec un compte en lecture seule sur cette copie ; conserver le résultat hors Git s'il contient des données de personnes.
4. Si `conducteurs_voyageurs_historiques > 0`, **interdire le DROP** de `chauffeur_id`, de sa FK et du code historique. Conserver les liens actuels, sans réécriture automatique.
5. Pour chaque trajet historique à migrer, obtenir une affectation explicitement validée d'un `ChauffeurAgence` **réel et déjà enregistré**, de l'agence du véhicule ; vérifier absence de collision horaire, effets sur les accès et les responsabilités. Les trajets passés et les trajets ayant réservations, paiements ou sanctions doivent être traités explicitement dans le plan métier.
6. Préparer, sur une **autre branche/PR**, une migration transactionnelle avec préconditions, empreintes avant/après, conservation des identifiants, paiements, réservations, compteurs, sanctions et associations VIP. Répéter en copie ; comparer le nombre de lignes et les FK.
7. Supprimer la compatibilité Java et la colonne physique **uniquement lorsque la copie et le protocole de migration prouvent zéro référence historique et que le propriétaire de la base a autorisé l'intervention**. Ne jamais faire de nettoyage destructif de la base métier par défaut.

## Tests de non-régression attendus

- Nouveau trajet : `chauffeur_id IS NULL`, `chauffeur_agence_code IS NOT NULL` ; organisateur conservé et réservation EN_ATTENTE.
- Chauffeur inactif, hors agence ou occupé : refus ; aucune écriture de trajet/réservation/paiement.
- Changement de véhicule ou d'horaire : réaffectation sûre, verrouillage et absence de chevauchement.
- Organisateur : paiement individuel de 2 500 FCFA et place 1/4 ; chauffeur ne prend pas de place.
- Historique : trajets anciens, réservations, paiements, remboursements et sanctions consultables sans régression.
- Schéma : toutes FK, index et CHECK conservés ; aucune migration de production déclenchée depuis la CI.

## Référence pour le jury

« Un voyageur n'est jamais conducteur d'un **nouveau** trajet. Il l'organise et réserve sa place. L'application contrôle l'agence et le véhicule, puis affecte automatiquement un chauffeur actif disponible. L'ancien lien vers un voyageur-conducteur demeure uniquement pour préserver les dossiers historiques : il ne constitue plus une possibilité de création. »

Documentation actualisée : `docs/covoiturage/analyse-metier.md` et `docs/validation/diagrammes-transport.md`.
