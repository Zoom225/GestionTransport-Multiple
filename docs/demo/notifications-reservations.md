# Démonstration des notifications de réservation

## Préparer deux sessions

Utiliser la base de démonstration isolée et deux profils de navigateur distincts. Ouvrir **Mes réservations** avec le chauffeur ou l’organisateur du trajet. Garder la page ouverte. Dans le second profil, utiliser un passager autorisé pour réserver ce trajet. Ne pas utiliser les comptes de production.

1. Demander une place. La cloche du premier profil indique une nouvelle demande. Ouvrir la liste pour remettre le compteur à zéro.
2. Confirmer le paiement simulé du passager. Le chauffeur reçoit une confirmation et le nombre actuel de places libres est relu pour ses trajets.
3. Annuler une réservation admissible. Vérifier la notification et la libération de la place.
4. Si un troisième profil est disponible, vérifier qu’un voyageur extérieur au trajet ne reçoit aucune de ces alertes.
5. Passer en anglais et vérifier les libellés, puis quitter la page pour fermer la souscription.

## Parcours technique

[ReservationServiceImpl](../../src/main/java/com/transport/gestiontransport/service/impl/ReservationServiceImpl.java) publie les transitions de demande, confirmation, annulation et expiration. [AlertesReservation](../../src/main/java/com/transport/gestiontransport/service/AlertesReservation.java) traite les événements après validation de la transaction. La liste des destinataires réunit le passager, le chauffeur et l’organisateur sans doublon.

[Le contrôleur](../../src/main/java/com/transport/gestiontransport/controller/AlertesReservationController.java) déduit le destinataire du compte authentifié. La requête HTTP reste en attente au maximum 20 secondes puis le client la renouvelle. Le curseur opaque permet de reprendre la lecture entre deux requêtes. Le serveur ne transmet ni nom ni montant. [Angular](../../frontend/src/app/features/voyageur/pages/voyageur-reservations-page.component.ts) relit les réservations et les trajets avec les droits de la session.

## Limites de la démonstration

Le transport utilise le long polling HTTP. Les notifications ne sont pas envoyées au système du téléphone. La page conserve les 20 dernières alertes de sa session. Le serveur garde au maximum 128 événements récents par instance et cinq attentes simultanées par compte. Une perte de curseur déclenche une resynchronisation. Après un redémarrage, il n’existe pas de boîte de réception persistante. Un déploiement sur plusieurs instances demanderait un relais partagé.
