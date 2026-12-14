> DOCUMENT HISTORIQUE — contexte belge antérieur à la localisation de l’Issue #116. Les tarifs, destinations et preuves ci-dessous ne décrivent pas la nouvelle démonstration ivoirienne.

# Guide de démonstration TFE

Utiliser PowerShell sous le compte Windows qui a créé le jeu fictif. Le PostgreSQL TFE utilise le port 5544, son propre volume et une base dont le nom commence par `transport_demo_tfe_`. Les sauvegardes et leur manifeste restent dans `.local-validation/tfe-demo`. Conserver le dump et son manifeste JSON ensemble lors d’une restauration.

| Compte fictif | Scénario |
| --- | --- |
| G1001 | Voyageur GLOBAL, crée un trajet, consulte son historique et réserve jusqu’à J+21 |
| S10001 | Voyageur AGENCE, réserve dans son agence jusqu’à J+14 et organise un trajet privé |
| L10001 | Voyageur LIBRE, paie ses 25 € simulés, consulte ses réservations et réserve jusqu’à J+5 |
| F10002 | Voyageur LIBRE, suspension de 168 h liée à un trajet privé incomplet et impayé de 100 € |
| admin@transport.com | Administrateur GLOBAL, consulte les deux agences |
| admin.lyon@transport.com | Administrateur AGENCE, consulte uniquement son agence de démonstration |

La commande `.\demo.ps1 Open -Identifiants` affiche les mots de passe générés dans le terminal. Préférer un terminal hors partage d’écran.

1. Après une répétition, exécuter `.\demo.ps1 Stop`, `.\demo.ps1 Backup`, puis `.\demo.ps1 Reset` et confirmer. Le lancement suivant sélectionne le nouveau jeu. Le précédent reste dans le volume de démonstration.
2. Exécuter `.\demo.ps1 Start` et `.\demo.ps1 Test`. Ouvrir les portails sur le port 4200.
3. Depuis l’accueil, rechercher Mons → Bruxelles. Des exemples à J+1, J+3, J+7 et J+18 illustrent les fenêtres par profil. Le trajet d’aujourd’hui est créé si son créneau de 20 h reste à plus de 30 minutes du lancement.
4. Avec L10001, ouvrir le paiement en attente de Mons → Bruxelles. Montrer les 25 €, la confirmation et la diminution des places, puis l’annulation avant le départ et le remboursement simulé. Le paiement peut être présenté au jury pendant les 30 minutes qui suivent la création de la réservation.
5. Montrer le trajet complet Gand → Louvain et l’historique de réservations, dont un paiement remboursé et une réservation expirée. Avec G1001, créer un trajet sur un créneau libre de l’agence.
6. Avec F10002, afficher le motif, la période et le montant. Essayer de réserver ou de créer un trajet. Si la sanction est réglée, la suspension continue jusqu’à son échéance et l’historique reste visible.
7. Montrer la différence entre les espaces des deux administrateurs, ouvrir Swagger, puis se déconnecter et se reconnecter.

`Test -Parcours` consomme le paiement temporaire, crée un trajet et règle la sanction de démonstration. Après ce test, réinitialiser avant la présentation. Le mode normal respecte le délai de paiement même si le planificateur est suspendu. L’interface montre le statut du paiement et de la réservation. Le délai se mesure à partir de la date de création et le backend vérifie l’échéance lors du paiement.

Les paiements et remboursements sont simulés par l’application. Les jeux fictifs ne dépendent pas de l’ancienne réservation à 15 € et les données de l’ancienne base restent conservées.
