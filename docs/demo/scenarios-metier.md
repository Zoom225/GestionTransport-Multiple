# Scénarios métier de la démonstration

Le [guide de défense](guide-defense-4-voyageurs.md) décrit les profils et les manipulations. `./demo.ps1 Test -Parcours` exerce les API avec les identifiants locaux et modifie uniquement le jeu TFE sélectionné.

| Parcours | Résultat attendu et contrôle |
| --- | --- |
| Six connexions | HTTP 200, JWT et catégorie ; mauvais mot de passe HTTP 401 ; rôle interdit HTTP 403 |
| Recherche Yopougon → Plateau | Trajet public du lendemain, tarif de 2 500 FCFA par passager |
| Réservation | Demande en attente ; fenêtres GLOBAL J+21, AGENCE J+14 et LIBRE J+5 respectées |
| Paiement simulé | Montant de 2 500 FCFA, réservation confirmée et second paiement refusé |
| Historique | Réservations confirmées, annulées et expirées ; paiement remboursé |
| Annulation avant départ | Réservation annulée et paiement simulé remboursé |
| Création | G1001 organise son trajet. L’agence affecte un chauffeur distinct et G1001 paie sa place dans Mes réservations. |
| Trajet complet | Quatre places clients et refus d’une place supplémentaire vérifiés en test PostgreSQL |
| Complément privé | Deux places confirmées au départ donnent 5 000 FCFA à régler sous 24 h dans le profil, même après conversion. Seul un retard entraîne sept jours de suspension. |
| Suspension historique | Motif, montant de 10 000 FCFA, début et fin visibles. Réservation et création refusées. |
| Régularisation | Dette réglée, suspension de 168 h conservée jusqu'à son échéance et historique conservé |
| Administrateur GLOBAL | Consultation des ressources des cinq agences |
| Administrateur AGENCE | Liste filtrée ; accès explicite à l'autre agence refusé par le contrôle métier HTTP 400 |
| Expiration | Paiement de la demande créée il y a 45 minutes refusé, même sans planificateur |
| Déconnexion | Jeton local supprimé, route protégée redirigée vers la connexion ; reconnexion possible |
| Concurrence | Tests PostgreSQL de dernière place, paiements et sanctions concurrents dans `PostgresBaselineTest` |

L'expiration normale est vérifiée dans `ReservationServiceImpl` lors du paiement et par le traitement des demandes en attente. L’écran affiche l’échéance du paiement et distingue le temps restant avant le départ. La réservation temporaire du jeu expire 30 minutes après sa création. Reset la régénère sans modifier cette règle.

Les refus testés concernent les règles métier : expiration, suspension, capacité, périmètre et doublon. Aucun prestataire bancaire n'est intégré ; un refus bancaire externe n'est pas simulé. Les paiements et remboursements présentés sont explicitement des simulations.
