# Évolution de l’architecture

## Le schéma de transport

La migration adapte les tables PostgreSQL au modèle de transport. Ouvrir le script SQL pour suivre les changements de noms et les relations entre les entités. [84520cf](https://github.com/Zoom225/GestionTransport-Multiple/commit/84520cfde98854c1300349a4b99897897c91a023)

## Du navigateur à PostgreSQL

Angular envoie une requête HTTP. Le contrôleur reçoit les données, le service applique les règles et le repository accède à PostgreSQL via JPA. Le parcours de paiement donne un exemple à suivre. [eee3239](https://github.com/Zoom225/GestionTransport-Multiple/commit/eee3239cf34419392772ecb0919ea2ca107291a5)

## Planning des véhicules

PlanningVehicule regroupe les vérifications de disponibilité. Les statuts sont centralisés dans StatutsTransport. Les traductions françaises et anglaises sont séparées. [4e47710](https://github.com/Zoom225/GestionTransport-Multiple/commit/4e477105983810420f655955a374ac4eb048c45e)

## Participation et accès

ReglesParticipation rassemble les contrôles partagés par les services de trajet et de réservation. Dans Angular, les vues HTML et les styles propres aux pages sont séparés de la logique TypeScript. [a576ef6](https://github.com/Zoom225/GestionTransport-Multiple/commit/a576ef6bd9129266166446bc4f024ce75259d618)

[Retour au journal](journal-de-developpement.md)
