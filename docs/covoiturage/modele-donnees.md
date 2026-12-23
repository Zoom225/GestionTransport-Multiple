# Du modèle conceptuel au schéma PostgreSQL

Le [schéma initial](../../scripts/schema-cote-ivoire.sql) crée 10 tables, 111 colonnes, 10 clés primaires et 15 clés étrangères. Ces nombres ont été vérifiés en exécutant le script dans une base PostgreSQL 15 isolée. Voir les [diagrammes](../validation/diagrammes-transport.md).

## Passage aux relations

Une entité devient une table. Pour un lien un-à-plusieurs, la clé étrangère se place du côté multiple. La relation voyageurs–agences pour les habilitations VIP devient une table associative. Une réservation porte un statut et conserve l’historique des demandes. Le lien réservation–paiement est borné par une référence unique.

Dans les deux dernières colonnes, lire le nombre de parents pour une ligne enfant, puis le nombre de lignes enfants possibles par parent. La cible est toujours la colonne id du parent.

| Enfant | Clé étrangère | Parent | Parents par enfant | Enfants par parent |
| --- | --- | --- | --- | --- |
| administrateurs | agence_id | agences | 0..1 | 0..* |
| indisponibilites_service | agence_id | agences | 0..1 | 0..* |
| paiements | reservation_id | reservations | 1 | 0..1 |
| reservations | absence_admin_id | administrateurs | 0..1 | 0..* |
| reservations | trajet_id | trajets | 1 | 0..* |
| reservations | voyageur_id | voyageurs | 1 | 0..* |
| restrictions | trajet_origine_id | trajets | 0..1 | 0..1 |
| restrictions | voyageur_id | voyageurs | 1 | 0..* |
| trajets | chauffeur_id | voyageurs | 1 | 0..* |
| trajets | vehicule_id | vehicules | 1 | 0..* |
| trajets | voyageur_organisateur_id | voyageurs | 0..1 | 0..* |
| vehicules | agence_id | agences | 1 | 0..* |
| voyageur_zones_vip | agence_id | agences | 1 | 0..* |
| voyageur_zones_vip | voyageur_id | voyageurs | 1 | 0..* |
| voyageurs | agence_id | agences | 0..1 | 0..* |

Une réservation peut être sans paiement au sens SQL. Le service crée les deux lignes dans une transaction. La colonne annule_par_voyageur_id ne constitue pas une seizième clé étrangère. Un nom terminé par _id ne prouve pas une contrainte.

## Clés et dépendances fonctionnelles

La clé primaire de chaque table est id, sauf pour la table associative. Les autres clés indiquées sont alternatives. L’index partiel des [réservations actives](../../scripts/schema-cote-ivoire.sql#L504) couvre EN_ATTENTE et CONFIRMEE.

| Table | Clés candidates garanties | Attributs et limites |
| --- | --- | --- |
| agences | id | Nom, adresse et paramètres du planning dépendent de l’agence. Aucun nom unique imposé. |
| administrateurs | id, matricule ou email | Chaque clé identifie un compte, son rôle et son rattachement éventuel. Le nom de l’agence reste dans agences. |
| voyageurs | id ou matricule | Le profil, le statut et le solde décrivent le compte. L’adresse électronique facultative ne suffit pas à identifier un voyageur. |
| voyageur_zones_vip | (voyageur_id, agence_id) | La paire identifie une autorisation. Chaque côté peut se répéter. Aucun attribut descriptif ne dépend d’une partie de la paire. |
| vehicules | id | Le nom, le prix éventuel et la disponibilité décrivent un véhicule. Les horaires relèvent de son agence. |
| indisponibilites_service | id | La date, la raison et le périmètre décrivent une fermeture. Plusieurs fermetures peuvent partager une date. |
| trajets | id | Le trajet fixe le créneau, les lieux, les participants responsables et les tarifs. La capacité confirmée est un agrégat à contrôler. |
| reservations | id | Le statut et les informations d’absence dépendent de la demande. Le couple trajet et voyageur peut se répéter dans l’historique. |
| paiements | id ou reservation_id | Le montant, la date et le statut décrivent le règlement. La référence obligatoire et unique est une clé alternative. |
| restrictions | id | Le motif et les bornes décrivent une restriction. Les références uniques facultatives ne constituent pas des clés pour toutes les lignes. |

## 1FN · Une valeur par attribut

Une agence autorisée par ligne dans voyageur_zones_vip évite une liste de zones dans voyageurs. Chaque lieu est décrit par des attributs distincts. Les instructions libres sont traitées comme un texte indivisible.

## 2FN · Toute la clé

Pour les neuf tables à clés candidates simples, aucune dépendance partielle à une composante de clé ne se présente. La seule clé composée, celle des zones VIP, couvre les deux colonnes de la table.

## 3FN · Examiner les dépendances

Pour chaque dépendance non triviale X → A, X doit être une superclé ou A appartenir à une clé candidate. Les horaires de l’agence restent dans agences. Leur copie dans vehicules ferait dépendre ces horaires de agence_id, qui ne détermine pas un véhicule.

## Limites de la démonstration

Les clés indiquées sont celles garanties sur toutes les lignes. La 3FN reste conditionnelle aux règles métier. Vérifier notamment si prix_total est toujours déductible du prix unitaire ou si une date de fin est entièrement imposée par une date de début. Une dépendance déterministe interne à une table doit être justifiée ou éliminée. Le compteur des passagers est un agrégat intertable à réconcilier avec les réservations confirmées.

[Analyse métier](analyse-metier.md) · [Version de conception archivée](https://github.com/Zoom225/GestionTransport-Multiple/blob/52a1c1b2c03556d832a4cf83e3a0aee518e64bf6/docs/covoiturage/modele-donnees.md)
