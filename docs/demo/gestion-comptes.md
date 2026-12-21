# Démonstration du cycle de vie des comptes

Le premier lot couvre les comptes existants. Un changement de statut ne crée aucun utilisateur, ne supprime aucune réservation et ne règle aucune dette. Le statut EN_ATTENTE_ACTIVATION est réservé au futur parcours d’invitation. Cette page ne permet pas de le forcer.

## Préparer une démonstration

Utiliser une copie PostgreSQL du jeu de démonstration et deux fenêtres de navigation indépendantes pour éviter de partager les sessions. Garder la première fenêtre connectée en administrateur global. Dans la seconde, ouvrir une session voyageur et conserver la page du profil. Ne jamais projeter de mot de passe, de jeton ou de fichier .env.

| Étape | Action et résultat attendu | Où placer le point d’arrêt |
| --- | --- | --- |
| 1 | Dans Administration → Comptes, rechercher le matricule du voyageur. Vérifier que le compte de l’administrateur connecté est en lecture seule. | [CompteService.consulter](../../src/main/java/com/transport/gestiontransport/service/impl/CompteService.java) |
| 2 | Choisir Désactiver et confirmer. La liste affiche Désactivé. | [AdminComptesPage.confirmer](../../frontend/src/app/features/admin/pages/admin-comptes.page.ts) puis [ComptesApiService.changerStatut](../../frontend/src/app/core/api/comptes-api.service.ts) |
| 3 | Observer PATCH /api/admin/comptes/voyageurs/{id}. Le corps contient le statut DESACTIVE. | [CompteController.changerVoyageur](../../src/main/java/com/transport/gestiontransport/controller/CompteController.java) puis CompteService.changerVoyageur |
| 4 | Vérifier le changement en base. La version de session augmente uniquement lors d’une transition effective. | [Compte.changerStatut](../../src/main/java/com/transport/gestiontransport/entity/Compte.java) |
| 5 | Depuis la seconde fenêtre, demander de nouveau le profil. Le serveur refuse le jeton et le navigateur efface la session à la première réponse 401. | [JwtAuthenticationFilter.sessionValide](../../src/main/java/com/transport/gestiontransport/config/JwtAuthenticationFilter.java) et [authTokenInterceptor](../../frontend/src/app/core/interceptors/auth-token.interceptor.ts) |
| 6 | Essayer de se reconnecter. Les identifiants sont refusés sans révéler le motif au visiteur. | [VoyageurServiceImpl.authenticate](../../src/main/java/com/transport/gestiontransport/service/impl/VoyageurServiceImpl.java) ou [AuthServiceImpl.login](../../src/main/java/com/transport/gestiontransport/service/impl/AuthServiceImpl.java) |
| 7 | Réactiver et se reconnecter avec le mot de passe initial. Les anciens jetons restent invalides. | [JwtConfig.generateToken](../../src/main/java/com/transport/gestiontransport/config/JwtConfig.java) |

## Qui peut agir ?

- Le global voit les deux catégories de comptes et peut gérer les autres administrateurs. La route correspondante utilise le segment administrateurs à la place de voyageurs. Un identifiant numérique peut exister dans les deux tables.
- L’administrateur d’agence voit et modifie uniquement les voyageurs rattachés à son agence. Le serveur vérifie cette règle indépendamment des boutons visibles.
- Un voyageur ne peut pas appeler les routes de gestion. Un voyageur suspendu garde accès à son compte actif pour consulter sa dette. La réactivation ne lève pas la suspension métier.
- Un refus de droits 403 conserve la session. Une session révoquée entraîne un refus 401 sur les ressources protégées. Une page déjà affichée ne se ferme pas spontanément.

## Contrôle SQL avant et après

~~~sql
SELECT matricule, statut_compte, version_session FROM voyageurs ORDER BY matricule;
SELECT matricule, statut_compte, version_session FROM administrateurs ORDER BY matricule;
SELECT (SELECT count(*) FROM reservations) AS reservations,
       (SELECT count(*) FROM paiements) AS paiements;
~~~

## Tests reproductibles depuis la racine

~~~powershell
.\mvnw.cmd "-Dtest=CompteHttpTest,SuspensionParticipationTest" test
npm.cmd --prefix frontend test -- admin-comptes.page.spec.ts auth-token.interceptor.spec.ts
~~~

[CompteHttpTest](../../src/test/java/com/transport/gestiontransport/CompteHttpTest.java) couvre le refus à la connexion, la réactivation, les anciens jetons, les demandes répétées, le périmètre d’agence et la protection du compte courant. Les comptes des tests sont isolés des données de travail.
