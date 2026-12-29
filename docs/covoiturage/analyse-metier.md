# Covoiturage en Côte d’Ivoire

Les agences veulent affecter leurs véhicules sans chevauchement, informer le voyageur du coût et garantir qu’une même place ne soit pas confirmée deux fois. La réservation couvre les déplacements dans le district d’Abidjan et les liaisons interurbaines. Les montants sont en francs CFA (XOF). Les paiements sont simulés. Le suivi GPS et les encaissements bancaires sont hors périmètre.

## Personas et critères d’acceptation

Ces quatre profils fictifs représentent des usages à valider avec le client. Ils ne correspondent ni à des entretiens réalisés ni à des comptes à créer. Un voyageur habilité peut organiser un trajet, mais **ne conduit jamais**. Le serveur affecte automatiquement un chauffeur actif de l'agence du véhicule ; ce chauffeur ne prend aucune des quatre places des voyageurs. Les anciens trajets avec conducteur voyageur restent conservés uniquement pour leur historique. Un administrateur GLOBAL et un voyageur GLOBAL ont des permissions distinctes.

| Persona | Besoin et difficulté | Critère observable |
| --- | --- | --- |
| Awa · passagère LIBRE | Elle cherche une place de Yopougon au Plateau pour la semaine et hésite entre demande et achat. | F01, F05–F06 · Afficher une demande en attente, puis confirmer après paiement simulé. Comparer J+5 et J+6. |
| Yao · voyageur organisateur | Il propose un départ et demande un véhicule ; l'agence dispose d'un chauffeur actif affecté automatiquement. Yao occupe une place payante parmi les quatre. | F03, F09 · Refuser si aucun chauffeur d'agence n'est disponible ; contrôler que Yao n'est pas conducteur et que sa réservation est en attente de paiement. |
| Fatou · administratrice AGENCE | Elle suit les comptes de son agence et doit éviter de modifier ceux d’une autre agence. | F10 · Comparer une opération locale autorisée et la même opération hors périmètre. Vérifier le refus par l’API. |
| Serge · administrateur GLOBAL | Il contrôle les habilitations et doit justifier une décision de gestion des comptes. | F10–F11 · Relire les agences autorisées pour un VIP, puis vérifier qu’une même association ne peut apparaître deux fois. |

## Règle de conduite sans exception pour les nouveaux trajets

La création côté Angular et API ne propose pas de choix de conducteur voyageur. `TrajetServiceImpl.creerTrajet` refuse tout `chauffeurId` transmis, vérifie le véhicule et l'organisateur, puis `affecter` choisit sous verrou un `ChauffeurAgence` actif de la même agence sans conflit horaire. La réservation en attente de l'organisateur est créée dans la même transaction. Sans chauffeur disponible, la création échoue avant écriture du trajet. **L'ancien champ `trajets.chauffeur_id` n'est conservé que pour pouvoir consulter et gérer l'historique déjà enregistré ; sa suppression physique dépendra d'une migration contrôlée et non destructive.**

## Règles à démontrer

Les références F renvoient aux exigences du [cahier des charges](../soutenance/Cahier-des-charges.pdf). Les exemples supposent des comptes actifs et les autres conditions satisfaites.

| Repère | Règle | Contrôle |
| --- | --- | --- |
| R01 · F01/F03 | Deux lieux de départ et d’arrivée identiques sont refusés. Les horaires suivent Africa/Abidjan. | Comparer deux communes distinctes et un départ identique à l’arrivée. |
| R02 · F05 | Pour un départ futur admissible, GLOBAL accepte jusqu’à J+21, AGENCE J+14 et LIBRE J+5 inclus. Les jours sont calendaires. | À profil constant, tester la borne puis le lendemain. Pour AGENCE, garder la même agence. |
| R03 · F05/F11 | Un voyageur AGENCE réserve dans son agence. Pour un VIP, le véhicule doit aussi relever d’une agence autorisée. | Comparer une zone permise et une zone absente. La qualité VIP ne change pas la fenêtre du profil. |
| R04 · F04/F05 | Sur un trajet public, le voyageur demande pour lui-même. Le chauffeur d'agence ne réserve aucune des quatre places ; l'organisateur, qui est voyageur, possède sa propre réservation payante. | Refuser une demande au nom d’un autre client et un doublon actif. Distinguer une invitation privée. |
| R05 · F06 | Une demande en attente ne bloque pas une place. La confirmation suit le paiement simulé. | Avec trois confirmations et deux paiements concurrents, un seul réussit. Le compteur atteint quatre. |
| R06 · F07 | Une demande impayée peut expirer après le délai configuré, 30 minutes par défaut. | Vérifier le traitement planifié. Deux annulations concurrentes ne doivent produire qu’un remboursement admissible. |
| R07 · F08 | Le règlement d’une dette ne raccourcit pas une suspension de 168 heures. | Comparer la fin de suspension avant et après règlement. Contrôler aussi les dettes restantes. |
| R08 · F02/F10 | L’administration respecte le périmètre et la désactivation invalide la session. | Réactiver le compte et vérifier que son ancien jeton reste refusé. |

## Où vérifier les décisions

- R01 et R02 · [Géographie](../geographie-et-points-rendez-vous.md) et [conditions de participation](../../src/main/java/com/transport/gestiontransport/service/impl/ReglesParticipation.java#L28).
- R03 · [Contrôle des zones](../../src/main/java/com/transport/gestiontransport/entity/Voyageur.java#L73). Les autorisations VIP ne remplacent pas le profil.
- R04 à R06 · [Demande](../../src/main/java/com/transport/gestiontransport/service/impl/ReservationServiceImpl.java#L60), [dernière place](../../src/test/java/com/transport/gestiontransport/PostgresBaselineTest.java#L508) et [annulations concurrentes](../../src/test/java/com/transport/gestiontransport/PostgresBaselineTest.java#L372).
- R07 et R08 · [Suspension et paiement](../../src/test/java/com/transport/gestiontransport/PostgresBaselineTest.java#L144) et [tests HTTP des comptes](../../src/test/java/com/transport/gestiontransport/CompteHttpTest.java#L76).

[Modèle relationnel](modele-donnees.md) · [Version de conception archivée](https://github.com/Zoom225/GestionTransport-Multiple/blob/52a1c1b2c03556d832a4cf83e3a0aee518e64bf6/docs/covoiturage/analyse-metier.md)
