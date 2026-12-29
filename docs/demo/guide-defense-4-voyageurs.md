# Défense TFE en 18 minutes

## 1. Présentation de l’application · 1 min 30

Ouvrir l’accueil à `http://127.0.0.1:4200`, présenter le covoiturage ivoirien, les cinq agences, les 40 destinations et les 119 lieux réels. Montrer les modes District d’Abidjan et Interurbain. Les montants sont en FCFA et le règlement est simulé.

Préparer le jeu isolé le jour de la soutenance avec le guide de lancement. J désigne le jour de création de la copie dans le fuseau d’Abidjan. Compter 30 minutes à partir de la préparation pour montrer la réservation initialement en attente. Ouvrir les formulaires Voyageur `/voyageur` et Administration `/admin/login` à l’adresse affichée par le lanceur. Utiliser les mots de passe locaux définis dans `.env` lors de la préparation. Le jeu contient les six comptes de référence. [Guide de lancement](guide-demonstration-tfe.md)

## 2. Voyageur GLOBAL G1001 · 5 min

1. Se connecter avec **G1001**, ouvrir le tableau de bord puis rechercher Yopougon → Plateau. Dans le formulaire de création, ouvrir le sélecteur d’agences. Résultat attendu, le profil est GLOBAL et le sélecteur présente les cinq agences. Le catalogue public reste consultable par les autres voyageurs. [VoyageurController.login, ligne 297](../../src/main/java/com/transport/gestiontransport/controller/VoyageurController.java#L297) · [AgenceController.getAll, ligne 66](../../src/main/java/com/transport/gestiontransport/controller/AgenceController.java#L66) · [TrajetServiceImpl.searchPublicTrajets, ligne 140](../../src/main/java/com/transport/gestiontransport/service/impl/TrajetServiceImpl.java#L140)
2. Créer un trajet privé urbain à J+2 vers 16 h sur la Citroën C3 à Abidjan, avec un départ et une arrivée distincts et deux lieux du catalogue. Inviter **S10001**. Payer la place de G1001 dans Mes réservations. Dans la gestion des trajets, modifier les instructions de rendez-vous en gardant le trajet privé. Résultat attendu, l’invitation apparaît en attente et les instructions sont enregistrées par l’organisateur. La confirmation d’une place donne accès au rendez-vous exact. Montrer le refus d’un créneau incompatible si le temps le permet. [TrajetServiceImpl.creerTrajet, ligne 86](../../src/main/java/com/transport/gestiontransport/service/impl/TrajetServiceImpl.java#L86) · [ReservationServiceImpl.createForInvites, ligne 97](../../src/main/java/com/transport/gestiontransport/service/impl/ReservationServiceImpl.java#L97) · [TrajetServiceImpl.updateTrajet, ligne 221](../../src/main/java/com/transport/gestiontransport/service/impl/TrajetServiceImpl.java#L221) · [RendezVousService.consulter, ligne 23](../../src/main/java/com/transport/gestiontransport/service/impl/RendezVousService.java#L23)
3. Rechercher **Yamoussoukro → Bouaké** à J+18. Cliquer sur **Rejoindre le voyage**, ouvrir la réservation en attente et payer **2 500 FCFA**. Montrer la confirmation, l’heure limite d’annulation en heure d’Abidjan et le temps restant avant le départ. Annuler puis montrer le remboursement simulé et la place libérée. Le chauffeur dispose de sa propre place et le plafond des clients est de quatre. La fenêtre GLOBAL est de J+21. [Création de la réservation](../../src/main/java/com/transport/gestiontransport/service/impl/ReservationServiceImpl.java#L60) · [Paiement](../../src/main/java/com/transport/gestiontransport/service/impl/PaiementServiceImpl.java#L44) · [Annulation](../../src/main/java/com/transport/gestiontransport/service/impl/ReservationServiceImpl.java#L219)
4. Se déconnecter depuis le profil. Résultat attendu, la session voyageur est effacée et l’accès à une page protégée demande une nouvelle connexion. [VoyageurProfilePage.logout, ligne 165](../../frontend/src/app/features/voyageur/pages/voyageur-profile-page.component.ts#L165)

## 3. Voyageur AGENCE S10001 · 2 min

1. Se connecter avec **S10001** et ouvrir le profil, puis le formulaire de création. Résultat attendu, l’agence Mobilité Abidjan est sélectionnée et le champ d’agence est verrouillé. Montrer un véhicule d’Abidjan sur un créneau libre, par exemple la Peugeot 308 à J+2 à 13 h. [VoyageurController.me, ligne 169](../../src/main/java/com/transport/gestiontransport/controller/VoyageurController.java#L169) · [ReglesParticipation.verifierAgenceOrganisateur, ligne 53](../../src/main/java/com/transport/gestiontransport/service/impl/ReglesParticipation.java#L53)
2. Rechercher **Bouaké → Korhogo** à J+7 et tenter de réserver. Résultat attendu, le trajet public est visible et la réservation hors agence est refusée. Ouvrir ensuite **Mes réservations** pour montrer l’invitation de G1001, la réservation déjà confirmée et l’annulation remboursée du jeu initial. Le même circuit de paiement s’applique dans son périmètre, avec une fenêtre de J+14. [ReglesParticipation.verifierConditionsTrajet, ligne 28](../../src/main/java/com/transport/gestiontransport/service/impl/ReglesParticipation.java#L28) · [ReservationController.getByVoyageurId, ligne 161](../../src/main/java/com/transport/gestiontransport/controller/ReservationController.java#L161)

## 4. Voyageur LIBRE L10001 · 1 min 30

1. Se connecter avec **L10001** et montrer le profil sans agence. Rechercher **Bouaké → Korhogo** à J+7 et tenter de réserver. Résultat attendu, le refus indique la fenêtre de J+5.
2. Ouvrir les réservations pour comparer la demande **Yopougon → Plateau** en attente à J+1 et la demande déjà expirée. Le règlement de la demande en attente se fait dans les 30 minutes et confirme la place. L’annulation et le remboursement suivent le parcours GLOBAL. Rejoindre le voyage sans agence est permis dans la fenêtre et sous les conditions communes. La création dépend de l’autorisation individuelle et de la disponibilité du véhicule et du chauffeur d’agence. [ReglesParticipation.verifierConditionsTrajet, ligne 28](../../src/main/java/com/transport/gestiontransport/service/impl/ReglesParticipation.java#L28) · [ReservationServiceImpl.preparePaiement, ligne 167](../../src/main/java/com/transport/gestiontransport/service/impl/ReservationServiceImpl.java#L167) · [TrajetServiceImpl.creerTrajet, ligne 86](../../src/main/java/com/transport/gestiontransport/service/impl/TrajetServiceImpl.java#L86)

## 5. Voyageur suspendu F10002 · 2 min 30

Le cas F10002 illustre une sanction historique. Pour les nouveaux trajets privés, présenter le calcul de 2 500 FCFA par place restante au départ et le délai de paiement de 24 h. La suspension de 7 jours est réservée au retard de règlement.

1. Se connecter avec **F10002**, ouvrir **Mon espace** puis les sanctions. Montrer le motif **Trajet privé incomplet**, le début, la fin et la dette de **10 000 FCFA**. Résultat attendu, la connexion fonctionne et la participation est suspendue pendant **168 heures** à partir de l’imputation. [VoyageurController.mesSanctions, ligne 175](../../src/main/java/com/transport/gestiontransport/controller/VoyageurController.java#L175) · [VoyageurEligibilityService.historique, ligne 40](../../src/main/java/com/transport/gestiontransport/service/impl/VoyageurEligibilityService.java#L40) · [TrajetServiceImpl.traiterComplementPrive](../../src/main/java/com/transport/gestiontransport/service/impl/TrajetServiceImpl.java#L364)
2. Ouvrir l’action de création ou de réservation et montrer le blocage de participation. Régler la sanction depuis le profil, puis relire l’historique. Résultat attendu, la ligne est marquée payée et la date de fin reste identique. Les droits sont récupérés à l’échéance si la dette est réglée et si les autres conditions de l’action sont remplies. Montrer le test d’échéance avec horloge contrôlée pour illustrer cette dernière étape. [TrajetServiceImpl.payerSanction, ligne 375](../../src/main/java/com/transport/gestiontransport/service/impl/TrajetServiceImpl.java#L375) · [VoyageurEligibilityService.verifier, ligne 71](../../src/main/java/com/transport/gestiontransport/service/impl/VoyageurEligibilityService.java#L71) · [SuspensionParticipationTest, ligne 150](../../src/test/java/com/transport/gestiontransport/SuspensionParticipationTest.java#L150)

## 6. Administrateur GLOBAL · 1 min

Se connecter avec **admin@transport.com**, catégorie **GLOBAL**. Ouvrir les listes des trajets, agences et voyageurs, puis repérer Abidjan et Bouaké. Résultat attendu, le rôle global voit les ressources des deux périmètres et peut consulter le voyageur sans agence. [AuthController.login, ligne 47](../../src/main/java/com/transport/gestiontransport/controller/AuthController.java#L47) · [TrajetServiceImpl.findAllTrajets, ligne 125](../../src/main/java/com/transport/gestiontransport/service/impl/TrajetServiceImpl.java#L125) · [VoyageurController.getAll, ligne 106](../../src/main/java/com/transport/gestiontransport/controller/VoyageurController.java#L106)

## 7. Administrateur AGENCE · 1 min

Se connecter avec **admin.lyon@transport.com**, catégorie **AGENCE**, rattaché à Mobilité Abidjan. Ouvrir les mêmes écrans et comparer la liste des trajets du périmètre. Résultat attendu, les listes administratives sont filtrées. Le contrôle direct des trajets de Bouaké par l’API administrateur renvoie HTTP 400. [TrajetController.getByAgence, ligne 153](../../src/main/java/com/transport/gestiontransport/controller/TrajetController.java#L153) · [AdminAuthorizationService.checkAgenceAccess, ligne 52](../../src/main/java/com/transport/gestiontransport/service/impl/AdminAuthorizationService.java#L52)

## 8. PostgreSQL · 1 min

Montrer l’instance de démonstration isolée en lecture seule. Expliquer les liens voyageur, trajet, réservation et paiement, puis montrer les dix tables, quinze clés étrangères et neuf séquences. L’index partiel garantit l’unicité d’une réservation active pour un couple trajet et voyageur. La base de soutenance est sur `localhost:5454/tranport_multiples`, utilisateur `transport`. [Schéma PostgreSQL, ligne 46](../../scripts/schema-cote-ivoire.sql#L46) · [Index des réservations actives, ligne 504](../../scripts/schema-cote-ivoire.sql#L504)

## 9. Code Spring Boot · 1 min

Suivre une réservation depuis le controller jusqu’au service transactionnel et au repository JPA. Montrer le verrou pessimiste du trajet, puis le profil `demo-fixture` et son contrôle de base vide. Le jeu est construit via JPA avec des dates relatives au jour de préparation et des mots de passe encodés avec BCrypt. [ReservationController.create, ligne 67](../../src/main/java/com/transport/gestiontransport/controller/ReservationController.java#L67) · [TrajetRepository, ligne 39](../../src/main/java/com/transport/gestiontransport/repository/TrajetRepository.java#L39) · [InitialisationDonnees.run, ligne 81](../../src/main/java/com/transport/gestiontransport/InitialisationDonnees.java#L81)

## 10. Tests et sécurité · 1 min 30

Montrer Swagger, la chaîne Spring Security, le filtre JWT et l’encodeur BCrypt. Présenter un refus 401 pour un identifiant incorrect et un 403 pour une ressource réservée à l’autre rôle. Terminer avec les résultats CI et les tests PostgreSQL de dernière place concurrente, puis les tests de paiement de sanction et d’échéance. Le test de capacité complète utilise des voyageurs de test dédiés. [SecurityConfig.filterChain, ligne 38](../../src/main/java/com/transport/gestiontransport/config/SecurityConfig.java#L38) · [JwtAuthenticationFilter.doFilterInternal, ligne 31](../../src/main/java/com/transport/gestiontransport/config/JwtAuthenticationFilter.java#L31) · [SecurityConfig.passwordEncoder, ligne 102](../../src/main/java/com/transport/gestiontransport/config/SecurityConfig.java#L102) · [Tests PostgreSQL](../../src/test/java/com/transport/gestiontransport/PostgresBaselineTest.java) · [SuspensionParticipationTest, ligne 141](../../src/test/java/com/transport/gestiontransport/SuspensionParticipationTest.java#L141)

### Démonstration rapide de l’heure limite

Pour charger cette version si la démonstration tourne déjà, relancer le lanceur
avec `Stop` puis `Start` en conservant la base active. Pour présenter la limite
sur une réservation existante, ouvrir **Mes réservations**
et montrer l’heure d’Abidjan et le temps restant. Le compte à rebours se met à
jour pendant que la page reste ouverte. À l’heure du départ, Angular désactive
**Annuler** et **Confirmer** et explique le refus. Spring Boot décide à partir
de l’heure lue après acquisition du verrou et rechargement de la réservation.
Dans le tableau, H désigne l’heure de départ.

| Instant de la demande | Résultat pour une réservation confirmée et payée |
| --- | --- |
| H − 24 h, H − 1 h, H − 1 min ou H − 1 s | HTTP 204, `ANNULEE` et `REMBOURSE`, une place libérée |
| H, H + 1 s ou après la fin du trajet | HTTP 400, `CONFIRMEE` et `PAYE`, place conservée |

Pour montrer la bascule en quelques secondes avec le jeu du jury intact,
exécuter le test Angular ciblé depuis la racine du dépôt. Son horloge simulée
avance de H − 2 s jusqu’à H et vérifie l’interface et l’absence d’appel tardif.

```powershell
npm.cmd --prefix frontend test -- voyageur-reservations-page.component.spec.ts -t "actualise le décompte"
```

`.\scripts\test-all.ps1 -NoIdeConfig` rejoue les sept cas HTTP de
`PostgresBaselineTest.delaiAnnulationAbidjan`. Les demandes utilisent une heure
JVM contrôlée et une base PostgreSQL de test isolée. `date_debut` représente une
heure locale d’Abidjan et PostgreSQL la stocke en `timestamp without time zone`.
Angular interprète cette heure dans `Africa/Abidjan` même depuis un poste
configuré dans un autre fuseau.

La sanction d’annulation tardive est désactivée par défaut. Si elle est activée,
elle s’applique au titulaire d’une réservation confirmée lorsqu’il annule dans
le seuil configuré, borne incluse, strictement avant le départ. Les tests
vérifient également le refus au départ et l’absence de sanction par défaut.

La validation locale a réussi avec **314 tests Maven, dont 30 PostgreSQL**,
**119 tests Angular** et la compilation de production. Sur Chrome à 375 px en
fuseau Europe/Brussels, une horloge contrôlée et une API simulée ont permis de
vérifier le compte à rebours à H − 1 s et la désactivation à H. Les réponses
HTTP et les états persistés ont été vérifiés séparément sur PostgreSQL.

## Parc et départ

Le jeu de démonstration comprend 16 véhicules. Abidjan en possède quatre. Bouaké, Yamoussoukro, San-Pédro et Korhogo en possèdent trois chacune. Le Nissan Qashqai YAK-01 est indisponible pour entretien. Les codes internes permettent de distinguer des modèles identiques entre agences.

Pour la démonstration, choisir un départ à Yamoussoukro avec G1001. Vérifier la suggestion de l’agence locale et les deux voitures disponibles. Passer à Cocody puis vérifier le retour à Abidjan. Les profils AGENCE gardent leur rattachement. Pour une ville sans correspondance, le formulaire conserve le choix courant. Le rattachement désigne le gestionnaire du véhicule, pas sa position GPS. Le planning et les habilitations restent vérifiés par le serveur.

Les bases de démonstration anciennes peuvent être complétées après sauvegarde par le [script du parc](../../scripts/migrations/issue-167-parc-demo.sql). Il conserve les affectations existantes. Les nouvelles bases reçoivent directement les véhicules lors de leur initialisation.
