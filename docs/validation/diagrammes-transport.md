# Diagrammes de GestionTransport-Multiple

Côte d’Ivoire · XOF · Africa/Abidjan. Le [modèle relationnel](../covoiturage/modele-donnees.md) détaille les 10 tables et les 15 clés étrangères.

## Cas d’utilisation

```mermaid
flowchart LR
    Voyageur(["Voyageur"]) --> Rechercher["Rechercher un trajet public"]
    Voyageur --> Reserver["Demander une place"]
    Voyageur --> Payer["Payer sa réservation"]
    Voyageur --> Profil["Voir son profil et ses sanctions"]
    Organisateur(["Organisateur"]) --> Proposer["Proposer un trajet avec un chauffeur"]
    Organisateur --> Inviter["Inviter des voyageurs à un trajet privé"]
    Organisateur --> Regler["Régler une pénalité"]
    Admin(["Administrateur"]) --> Gerer["Gérer les ressources et contrôler les trajets"]
    Gerer --> Agence["Périmètre GLOBAL ou AGENCE"]
```

## Activité de réservation et paiement

```mermaid
flowchart TD
    A[Demande du voyageur] --> B{Trajet et voyageur éligibles}
    B -- Non --> C[Refus métier]
    B -- Oui --> D[Réservation en attente et paiement en attente]
    D --> E{Paiement demandé avant échéance}
    E -- Non --> F[Expiration possible par traitement planifié]
    E -- Oui --> G[Verrouiller le trajet et vérifier le titulaire]
    G --> H{Place et paiement encore disponibles}
    H -- Non --> C
    H -- Oui --> I[Valider le paiement et confirmer la réservation]
    I --> J{Quatre places confirmées}
    J -- Oui --> K[Trajet complet]
    J -- Non --> L[Trajet encore disponible]
```

## Séquence de paiement

```mermaid
sequenceDiagram
    actor U as Voyageur
    participant A as Angular
    participant C as PaiementController
    participant P as PaiementServiceImpl
    participant R as ReservationServiceImpl
    participant B as PostgreSQL
    U->>A: Confirmer le paiement
    A->>C: POST /api/paiements/reservation/{id}/pay
    C->>P: pay(id, voyageurId issu de la session)
    P->>R: preparePaiement(id, voyageurId)
    R->>B: Verrouiller le trajet
    R-->>P: Réservation et paiement en attente validés
    P->>B: Enregistrer le paiement
    P->>R: confirm(id)
    R->>B: Attribuer la place et mettre à jour le trajet
    P-->>C: Paiement confirmé
    C-->>A: HTTP 200 et réponse PaiementResponse
    A-->>U: Afficher la confirmation
```

## Classes principales

```mermaid
classDiagram
    Voyageur "0..*" -- "0..*" Agence : zones VIP
    Agence "1" <-- "0..*" Vehicule : rattachement
    Agence "0..1" <-- "0..*" Voyageur : rattachement
    Agence "0..1" <-- "0..*" Administrateur : périmètre
    Agence "0..1" <-- "0..*" IndisponibiliteService : périmètre
    Vehicule "1" <-- "0..*" Trajet : affectation
    Voyageur "1" <-- "0..*" Trajet : chauffeur
    Voyageur "0..1" <-- "0..*" Trajet : organisateur
    Trajet "1" <-- "0..*" Reservation : trajet
    Voyageur "1" <-- "0..*" Reservation : passager
    Reservation "1" <-- "0..1" Paiement : règlement
    Voyageur "1" <-- "0..*" Restriction : voyageur
    Trajet "0..1" <-- "0..1" Restriction : origine de la pénalité
    Administrateur "0..1" <-- "0..*" Reservation : déclarant de l’absence
```

## Modèle conceptuel

Le chauffeur et l’organisateur sont des rôles du voyageur. Les habilitations VIP forment une association plusieurs-à-plusieurs, distincte du rattachement à une agence.

```mermaid
erDiagram
    AGENCE ||--o{ VEHICULE : rattache
    AGENCE o|--o{ VOYAGEUR : rattache
    VEHICULE ||--o{ TRAJET : assure
    VOYAGEUR ||--o{ TRAJET : conduit
    VOYAGEUR o|--o{ TRAJET : organise
    TRAJET ||--o{ RESERVATION : reçoit
    VOYAGEUR ||--o{ RESERVATION : demande
    RESERVATION ||--o| PAIEMENT : déclenche
    VOYAGEUR ||--o{ RESTRICTION : reçoit
    TRAJET o|--o| RESTRICTION : origine
    AGENCE o|--o{ ADMINISTRATEUR : habilite
    AGENCE o|--o{ INDISPONIBILITE_SERVICE : concerne
    ADMINISTRATEUR o|--o{ RESERVATION : signale_absence
    VOYAGEUR }o--o{ AGENCE : zones_vip
```

## Modèle logique relationnel

Chaque lien ci-dessous représente une clé étrangère. Les deux liens identifiants de voyageur_zones_vip composent sa clé primaire.

```mermaid
erDiagram
    agences o|..o{ administrateurs : agence_id
    agences o|..o{ indisponibilites_service : agence_id
    reservations ||..o| paiements : reservation_id
    administrateurs o|..o{ reservations : absence_admin_id
    trajets ||..o{ reservations : trajet_id
    voyageurs ||..o{ reservations : voyageur_id
    trajets o|..o| restrictions : trajet_origine_id
    voyageurs ||..o{ restrictions : voyageur_id
    voyageurs ||..o{ trajets : chauffeur_id
    vehicules ||..o{ trajets : vehicule_id
    voyageurs o|..o{ trajets : voyageur_organisateur_id
    agences ||..o{ vehicules : agence_id
    agences ||--o{ voyageur_zones_vip : agence_id
    voyageurs ||--o{ voyageur_zones_vip : voyageur_id
    agences o|..o{ voyageurs : agence_id
```

## Modèle physique PostgreSQL

Les neuf tables à identifiant simple ont une clé primaire id. [L’association VIP](../../scripts/schema-cote-ivoire.sql#L643) utilise (voyageur_id, agence_id). L’index unique partiel protège les demandes actives. Les références reservation_id et trajet_origine_id sont uniques, la seconde est facultative. Les sommes sont en numeric(19,2), sauf restrictions.montant_sanction en numeric(12,2).

[Clés, cardinalités et normalisation](../covoiturage/modele-donnees.md) · [Schéma SQL](../../scripts/schema-cote-ivoire.sql)
