# Scénarios métier de la démonstration

Le [guide](guide-demonstration-tfe.md) décrit la répétition dans le navigateur. `./demo.ps1 Test -Parcours` exerce les API réelles avec les identifiants locaux et modifie uniquement le jeu TFE sélectionné.

| Parcours | Résultat attendu et contrôle |
| --- | --- |
| Six connexions | HTTP 200, JWT et catégorie ; mauvais mot de passe HTTP 401 ; rôle interdit HTTP 403 |
| Recherche Mons → Bruxelles | Trajet public de demain, tarif de 25 € par passager |
| Réservation | Demande en attente ; fenêtres GLOBAL J+21, AGENCE J+14 et LIBRE J+5 respectées |
| Paiement simulé | Montant 25 €, réservation confirmée ; second paiement refusé |
| Historique | Réservations confirmées, annulées et expirées ; paiement remboursé |
| Annulation avant départ | Réservation annulée et paiement simulé remboursé |
| Création | G1001 propose un trajet sur un créneau libre avec chauffeur authentifié |
| Trajet complet | Quatre passagers ; réservation supplémentaire refusée |
| F10002 | Motif, montant 100 €, début et fin visibles ; réservation et création refusées |
| Régularisation | Dette réglée, suspension de 168 h conservée jusqu'à son échéance et historique conservé |
| Administrateur GLOBAL | Consultation des deux agences |
| Administrateur AGENCE | Liste filtrée ; accès explicite à l'autre agence refusé par le contrôle métier HTTP 400 |
| Expiration | Paiement de la demande créée il y a 45 minutes refusé, même sans planificateur |
| Déconnexion | Jeton local supprimé, route protégée redirigée vers la connexion ; reconnexion possible |
| Concurrence | Tests PostgreSQL de dernière place, paiements et sanctions concurrents dans `PostgresBaselineTest` |

L'expiration normale est vérifiée dans `ReservationServiceImpl` lors du paiement et par le traitement des demandes en attente. L'interface affiche les statuts ; elle ne fournit pas de compte à rebours. La réservation temporaire du jeu expire 30 minutes après sa création. Reset la régénère sans modifier cette règle.

Les refus testés concernent les règles métier : expiration, suspension, capacité, périmètre et doublon. Aucun prestataire bancaire n'est intégré ; un refus bancaire externe n'est pas simulé. Les paiements et remboursements présentés sont explicitement des simulations.
