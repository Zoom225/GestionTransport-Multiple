# Checklist avant la présentation

- Docker Desktop est disponible, Java 21 et Node.js 24 sont installés.
- Vérifier que Compose publie PostgreSQL sur `localhost:5454`. [Configuration PostgreSQL](../../README.md#configuration-et-connexion-postgresql)
- Exécuter `./demo.ps1 Stop`, puis `./demo.ps1 Backup` pour conserver la répétition précédente.
- Exécuter `./demo.ps1 Reset` et confirmer la préparation d'un nouveau jeu fictif.
- Exécuter `./demo.ps1 Start`, puis `./demo.ps1 Test`.
- Consulter les identifiants avec `./demo.ps1 Open -Identifiants` hors partage d'écran.
- Montrer le paiement de L10001 dans les 30 minutes suivant Reset.
- Vérifier Swagger sur http://localhost:8080/swagger-ui/index.html.
- Utiliser http://localhost:4200 ; aucun serveur sur un port aléatoire n'est nécessaire.
- Après une répétition avec `Test -Parcours`, recommencer Reset pour retrouver le paiement en attente et la dette de F10002.
- Conserver les sauvegardes et leurs manifestes JSON localement ; ne pas les publier.

Le premier démarrage compile le backend et le frontend. Préparer cette compilation avant l'arrivée du jury. Les démarrages suivants réutilisent les artefacts si leurs sources n'ont pas changé.
