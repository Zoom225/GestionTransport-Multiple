# Consolidation des fonctions de transport

Un seul clone de GestionTransport-Multiple contient le serveur, Angular, la configuration PostgreSQL et les scripts de validation. Suivre le [démarrage du projet](../README.md). Aucun sous-module Git supplémentaire ne doit être initialisé.

## Tableau de bord

La page /admin appelle GET /api/admin/statistiques une fois par chargement. Le serveur lit le compte authentifié. Aucun identifiant d’agence fourni par le navigateur ne détermine le périmètre.

| Indicateur | Calcul |
| --- | --- |
| total | Toutes les réservations, y compris les annulations et expirations |
| enAttente | Réservations au statut EN_ATTENTE |
| recettes | Somme en XOF des paiements PAYE, hors remboursements |

Pour un administrateur global, tous les trajets comptent. Pour un administrateur local, le véhicule du trajet doit appartenir à son agence. Sans rattachement, les trois valeurs locales valent zéro. La réponse ne contient ni nom de voyageur ni détail de paiement.

## Vérification fonctionnelle

1. Créer une réservation en attente dans une agence A. Le total et le nombre en attente augmentent de un.
2. Effectuer un paiement simulé. Le total reste constant, le nombre en attente diminue et les recettes augmentent du montant payé.
3. Vérifier que les compteurs d’une agence B restent inchangés.
4. Après remboursement, vérifier que les recettes ne comptent plus ce paiement.
5. Contrôler dans le navigateur que la page ne charge aucune liste de réservations par trajet.

## Correspondance des parcours

| Besoin | Couverture observée | Écart à traiter |
| --- | --- | --- |
| Sites de transport | Agences, véhicules et indisponibilités | Comparer les règles de désactivation avant toute reprise de données |
| Réservation privée | Invitations de participants par matricule | Distinguer ces invitations de l’activation d’un compte |
| Comptes | Connexions voyageur et administrateur, profil voyageur | Création administrative par invitation, activation et récupération du mot de passe |
| Zones | Catalogue de lieux et périmètre des agences | [Démontrer les droits VIP par agence](demo/zones-vip-et-dettes.md) |
| Dettes | Sanctions et paiement par trajet | Le solde positif bloque après 168 h. Vérifier les soldes historiques avant import. |
| Pilotage | Compteurs et recettes par périmètre | Historique temporel et taux de remplissage |

Seules les données liées au transport entrent dans le périmètre de la migration. Aucun ancien schéma de base de données ne doit être appliqué directement à la base de production.
