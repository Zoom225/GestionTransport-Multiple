# Refactoring Côte d’Ivoire — Issue #116 / PR #117

> Les résultats historiques ci-dessous concernent les versions indiquées. Pour le schéma de soutenance, consulter le [modèle actuel à 10 tables et 15 clés étrangères](covoiturage/modele-donnees.md).

## État et base conservée

Branche `feature/localisation-cote-ivoire`, construite sur `f6eefc5`, candidat corrigé
de la PR #115. Ses corrections d’horaires complets et d’autorisations inter-agences
ainsi que ses tests sont préservés. Aucun reset, push forcé, changement de master,
fusion ou modification de la release `v1.0.0-tfe`.

Les bases métier et les anciennes démonstrations n’ont reçu aucune commande de
modification. Aucune conversion monétaire ni réinterprétation de timestamps historiques.
Le choix utilisateur est de conserver uniquement l’isolation de la démonstration ;
le garde de démarrage supplémentaire XOF refusé par le contrôle automatique n’est pas appliqué.

## Décisions et fichiers structurants

| Phase | Réalisation |
| --- | --- |
| Catalogue | `DestinationIvoirienne`, 40 codes, accents, nature et groupes API ; sélecteurs FR/EN. Libellés des cartes et réservations dérivés du même enum dans les DTO, sans deuxième catalogue frontend. |
| Monnaie | `TransportLocalisation.PRIX_PASSAGER` : 2 500 XOF ; total calculé pour quatre places : 10 000 XOF. BigDecimal et numeric conservés. Paiements, remboursements, soldes et sanctions utilisent ces paramètres. Angular : affichage FCFA sans décimales, paramètres d’affichage dans `transport-localisation.ts`. Fixture SQL : variables `prix_place` et `prix_total`. |
| Temps | Clock Africa/Abidjan, DateTimeProvider JPA sur la même horloge, comparaisons métier explicites, Hibernate/Jackson configurés. `IvoireDatePipe` et `instantIvoirien` interprètent les heures API sans dépendre du navigateur. Les dates de formulaire utilisent le jour UTC+0. Expiration 30 minutes, suspension 168 h, horaires et pauses conservés. |
| Démonstration | Projet Compose `gestiontransport-ci`, volume distinct, port 5545, état `.local-validation/ci-demo`, bases neuves `transport_demo_ci_<suffixe>`. Cinq agences fictives Mobilité Abidjan, Bouaké, Yamoussoukro, San-Pédro et Korhogo. Catégories, identifiants et relations conservés. Véhicule indisponible et agence fermée ajoutés comme scénarios fictifs. |
| UI | Palette bleu nuit, orange et vert avec contrastes contrôlés ; identité GestionTransport-Multiple, accueil, navigation, espaces privés, prix, traductions FR/EN et historique adaptés sans nouvelle architecture. |
| Images | Quatre SVG originaux : Plateau stylisé, lagune et pont, route, savane. Aucun composant photographique externe ; légendes « illustrations originales ». Anciennes ressources belges déplacées vers `docs/historique/assets`. Sources et licences : `frontend/public/images/LICENCES.md`. |
| Documentation | README et guide de démonstration actualisés, modèle/diagrammes et traçabilité adaptés. Ancien README, guide, audit et preuves distingués comme historiques. |

Sources géographiques conservées de l’inventaire initial :
[DGI, district](https://fiscalitelocale.dgi.gouv.ci/collectivite.php?id=202),
[Gouvernement, communes](https://gouv.ci/publications/conseils-des-ministres/3002),
[Tourisme, Assinie-Mafia](https://www.tourisme.ci/destinations-touristiques/assinie-mafia/).
Anyama, Bingerville et Songon regroupées avec les communes d’Abidjan ; Assinie-Mafia
présentée comme localité, sans prétention de classification administrative exhaustive.

## PostgreSQL, migration et retour arrière

`scripts/schema-cote-ivoire.sql` est destiné à une nouvelle base vide uniquement et
refuse les autres noms ou les tables préexistantes. Il conserve neuf tables, treize
clés étrangères et les index. Le commentaire de base identifie XOF/Africa/Abidjan.
La fixture SQL historique `scripts/historique/demo-fixture-cote-ivoire.sql` construisait les scénarios avec des dates
relatives ivoiriennes et de mots de passe temporaires transmis sur stdin.

Le schéma historique `scripts/schema-transport.sql`, les migrations appliquées et la
fixture belge archivée dans `scripts/historique/` sont conservés sans conversion.
Le script de présentation historique est explicitement identifié comme tel.

La migration dédiée `scripts/migrations/issue-116-destinations-ivoiriennes.sql` est
transactionnelle, limitée aux bases de démonstration/tests nommées et refuse les
destinations historiques. Elle change les deux CHECK de destinations uniquement ;
elle ne convertit aucun trajet et sa seconde exécution est contrôlée en CI.

Retour arrière : arrêter le nouveau lanceur, conserver sa base et revenir au code
stable avec sa configuration historique séparée. Ne jamais restaurer une base EUR
dans l’application XOF ni réappliquer les contraintes belges sur des trajets ivoiriens.
Pour une base de test vide, recréer une nouvelle base depuis le DDL approprié.
Une migration métier future exige un dossier et une autorisation séparés : devise
explicite pour chaque historique, règles de conversion datées, rapprochement, sauvegarde
et retour arrière. Aucun SQL métier de conversion n’est livré ici.

## Preuves de validation

- Lot catalogue initial : CI verte sur `c0f556a`, 245 backend et 97 frontend.
- Suite locale après XOF/temps : `./mvnw.cmd clean verify` réussi, 247 tests recensés,
  227 exécutés sans échec, 20 PostgreSQL opt-in ignorés faute de Docker local.
- Frontend local : 98 tests réussis, build et postbuild réussis. Après ajout des libellés
  DTO : 5 tests backend ciblés et 7 tests cartes ciblés réussis, build frontend réussi.
  Dernière harmonisation des dates d’historique : 8 tests ciblés réussis et build réussi.
  Les dates API sans heure sont explicitement normalisées à minuit ivoirien ; le test
  du pipe et le parcours navigateur vérifient que le jour ne change pas en heure belge.
- CI du commit `50ea449` : [run 49034861391](https://github.com/Zoom225/GestionTransport-Multiple/actions/runs/49034861391),
  tous les jobs réussis. Backend PostgreSQL complet, reconstruction de la démonstration
  ivoirienne, migration répétée, frontend et image Docker contrôlés.
- `scripts/test-demo.ps1 -Parcours` exécuté en CI sur la base ivoirienne isolée : six
  profils, HTTP 200/401/403, JWT, CORS, Swagger/OpenAPI, proxy, création de trajet,
  paiement de 2 500 FCFA, confirmation, doublon refusé, annulation/remboursement,
  expiration, restrictions et refus inter-agences réussis.
- Navigateur CI réel : Chromium, timezone Europe/Brussels, six connexions/reconnexions,
  18 vues authentifiées à 375/768/1440 px et accueil aux trois largeurs ; pas d’erreur
  JS ou HTTP 5xx observée. Captures/rapport : artefact `preuves-navigateur-ivoire`.
  Le scénario livré ajoute la création, réservation, paiement, confirmation et annulation
  depuis les boutons Angular réels ; les indicateurs du rapport JSON doivent être
  contrôlés avant de revendiquer leur réussite sur la tête finale.
- Navigateur local avec API explicitement simulées : 57 vues à 375/768/1440 px,
  zéro débordement, zéro erreur JS inattendue, aucune violation axe sur les pages
  analysées ; FR/EN, clavier, états et parcours réservation/paiement simulé vérifiés.
  Deux captures d’exemple sont versionnées sous `docs/images/cote-ivoire/` ; elles
  portent `api-simulees` dans leur nom et ne constituent pas une preuve PostgreSQL.
- Recherche finale des anciennes destinations et euros dans les sources actives :
  aucun contenu belge affiché détecté ; les tests de rejet, tests de timezone étrangère,
  crédits de licence et documents historiques restent légitimement présents.

Les commits suivants peuvent ne modifier que la documentation ou les libellés ;
la conclusion de livraison doit aussi vérifier la CI de la tête finale de PR.

Validation de clôture du code `5013564` : [CI 49035833173 verte](https://github.com/Zoom225/GestionTransport-Multiple/actions/runs/49035833173),
247 tests backend sans échec, erreur ni ignoré, 98 frontend, image Docker et parcours
réels réussis. La création du trajet, la réservation, le paiement de 2 500 FCFA,
la confirmation puis l’annulation/remboursement ont été effectués par les boutons
Angular. L’heure de suspension ivoirienne affichée depuis Europe/Brussels est
comparée à l’instant retourné par l’API. Les erreurs console sont aussi contrôlées.
Captures réelles et rapport : [artefact 16643341720](https://github.com/Zoom225/GestionTransport-Multiple/actions/runs/49035833173/artifacts/16643341720),
conservation CI de 14 jours. La vérification locale complète du lanceur reste liée
à la réparation de Docker Desktop ; aucune intervention destructive n’a été tentée.

## Intégrité et sécurité

JWT, BCrypt, SecurityConfig, filtre JWT, CORS, guards et contrôles d’agence restent
préservés. Les annotations transactionnelles et verrouillages pessimistes ne sont
pas retirés. Aucun test désactivé pour ce chantier ; les tests opt-in locaux sont
exécutés dans la CI PostgreSQL. Aucun secret ajouté au dépôt ; les secrets de CI
sont temporaires et masqués. Les archives de captures ne contiennent pas de JWT.

## Limites et diagnostic local

Docker client 29.9.3 installé ; le moteur Desktop ne démarre pas. WSL 2 présent,
WSL 3.0.5.0, noyau 6.18.58.1. Aucune réinitialisation, suppression de volume ou
intervention Windows sensible effectuée. Le lancement complet de `demo.ps1` reste
à répéter localement après réparation du moteur ; les parcours équivalents tournent
en CI. La syntaxe PowerShell est contrôlée en CI.

Le runner navigateur est fixé à Ubuntu 24.04 : l’ancien outillage Playwright 1.56.1
ne prend pas en charge Ubuntu 26.04 désormais associé à ubuntu-latest. Aucun paquet
produit ajouté ; l’outil navigateur est installé uniquement dans un dossier temporaire CI.
Les dépendances locales existantes ont été réutilisées.

Les 90 minutes sont un créneau académique de gestion, pas une durée réelle Abidjan–Korhogo.
La prise en compte de durées routières par itinéraire exige une évolution métier séparée.
Les images sont schématiques, pas des photographies ni une carte exacte.

## Démarrage et documents de défense

Depuis PowerShell à la racine, Java 21/Node 24 et Docker opérationnel :
`./demo.ps1 Prepare`, `./demo.ps1 Start`, `./demo.ps1 Test -Parcours`,
`./demo.ps1 Open -Identifiants`. Frontend : localhost:4200 ; API : localhost:8080.
Construction : `docker build --tag gestiontransport:local .` (point final obligatoire).

Pour le cahier des charges et le guide de défense PDF : reprendre les 40 destinations
et leur nature, la devise XOF, les tarifs fictifs, Africa/Abidjan, le diagramme neuf
tables/treize FK inchangé, la séparation des bases, la limite des créneaux simulés,
les illustrations originales et les nouvelles preuves CI. Aucun PDF n’a été modifié.

Skills : le catalogue disponible a été identifié précédemment ; aucun Skill Java,
Angular, PostgreSQL, UI UX Pro Max ou Playwright n’y était disponible. Les pratiques
ont été appliquées directement, sans prétendre utiliser ces Skills ni en installer.

## Réparation et validation locale Windows — 13 décembre 2026

Cette validation remplace le constat de blocage Docker local ci-dessus. Branche
`feature/localisation-cote-ivoire`, base de départ `be4708f`, Issue #116 / PR #117
conservées. Aucun changement de code métier Java/Angular, de dépendance, de règle,
de migration historique ou de configuration de sécurité pour réparer le poste.

### Diagnostic et réparation

- Windows 11 Pro 21H2, build 22000.2538 ; environ 8 Go de RAM, 516 Mo disponibles
  au diagnostic initial ; environ 14,8 Go libres sur C:. Compilations séquentielles.
- Java 21.0.9 et `JAVA_HOME` corrects ; Node 24.19.0, npm 11.17.0 ; dépendances
  existantes réutilisées. SDK IntelliJ `ms-21` disponible.
- WSL 3.0.5.0, noyau 6.18.58.1 ; seule distribution enregistrée : `docker-desktop`.
  Hyperviseur présent ; fonctionnalités WSL et VirtualMachinePlatform activées.
- Le journal Desktop identifiait un délai dépassé lors du démarrage de la VM :
  `Wsl/Service/CreateInstance/CreateVm/ERROR_TIMEOUT`, pendant la remise en place
  du socket forwarder / vpnkit-bridge. La pression mémoire est constatée ; elle
  n’est pas démontrée comme cause unique de cet incident.
- Réparation effective : `docker desktop stop --timeout 30`, `wsl --shutdown`,
  `docker desktop start --timeout 45`. Aucun reset, désenregistrement, nettoyage,
  effacement de volume, de conteneur métier ou de base. Aucune mise à jour WSL ni
  modification des fonctionnalités Windows n’a été nécessaire.
- Moteur Docker 29.9.3 et Compose 5.7.1 ensuite opérationnels, contexte
  `desktop-linux`. Image `gestiontransport:local` construite avec succès :
  `sha256:223d51a7ea58c055885ca52375249e3a108d6acd9a3180a6982f92e3ebf963b0`.
  La construction ne démarre pas le backend ; le lanceur utilise le JAR local.

Le poste reste sur une version Windows antérieure aux prérequis actuellement
publiés pour Docker Desktop (Windows 11 23H2 / build 22631 minimum). Le moteur
fonctionne après réparation ; une mise à niveau Windows reste un chantier système
distinct : [prérequis officiels](https://docs.docker.com/desktop/setup/install/windows-install/).

### Outillage corrigé

- `demo.ps1` distingue la progression Docker écrite sur stderr d’un véritable
  code de sortie en échec sous PowerShell 5.1. La détection Java analyse la ligne
  de version même lorsque `JAVA_TOOL_OPTIONS` la précède.
- `scripts/verifier-dependances-frontend.cjs` compare les dépendances directes
  installées au verrou npm ; Node lit correctement sa clé JSON vide, contrairement
  à `ConvertFrom-Json` de Windows PowerShell 5.1. Le lanceur et le compilateur
  partagent ce contrôle avant de décider si `npm ci` est nécessaire.
- `compile-all.ps1` contrôle les prérequis, construit/réutilise l’image, lance
  `scripts/test-all.ps1 -NoIdeConfig` (qui comprend déjà `mvnw.cmd clean verify`),
  puis les tests et la compilation Angular. Exécution séquentielle, mémoire
  plafonnée par défaut, codes de sortie contrôlés, erreurs conservées, étapes
  dépendantes bloquées après échec ; aucun effacement de données.
- `-Start` réutilise `demo.ps1 Prepare/Start/Status` ; `-TestParcours` ajoute le
  parcours fonctionnel réel. `-SkipDocker` exclut explicitement Docker/PostgreSQL
  et ne prétend pas valider les tests PostgreSQL opt-in ; incompatible avec Start.
- `-Resume` réutilise seulement les compilations dont sources, versions,
  paramètres et artefacts correspondent aux empreintes d’une validation locale
  réussie. Le bilan conserve leur provenance. Le démarrage et le parcours ne sont
  jamais mis en cache. Mode normal complet et reprise avec démarrage : codes 0.
- README et guide de démonstration corrigés : `Prepare` réutilise une base valide ;
  `Reset` crée un nouveau jeu isolé après arrêt et conserve les anciennes bases.

### Résultats effectivement obtenus sur ce poste

- Validation complète : `.local-validation/compile-all/20261213-005433-327/`.
  Backend : **247 tests, zéro échec, zéro erreur, zéro ignoré**, compilation Maven
  réussie. PostgreSQL testé dans deux bases temporaires isolées du conteneur de
  test sur 5542 ; aucune écriture métier historique.
- Frontend : **98 tests réussis / 17 fichiers**, build Angular et postbuild réussis.
- Reprise vérifiée : `.local-validation/compile-all/20261213-010137-096/` ; trois
  étapes de compilation explicitement réutilisées, contrôles et démarrage exécutés.
- Démonstration : projet `gestiontransport-ci`, PostgreSQL 15 sain sur
  `127.0.0.1:5545`, base **`transport_demo_ci_5522af1491a2`**, neuf tables,
  treize clés étrangères, cinq agences, fuseau SQL `Africa/Abidjan`.
  API des destinations : **40 entrées**. Prix fictif : **2 500 FCFA / XOF**.
- `demo.ps1 Start`, `Status`, `Test -Parcours` et `Open -Identifiants` exécutés.
  Six profils connectés, contrôles JWT/401/403, CORS/proxy, agences, restrictions,
  création, réservation, refus de doublon, paiement, confirmation, annulation et
  remboursement validés ; journal `.local-validation/parcours-local.log`.
- HTTP **200** sur Angular 4200, santé backend 8080, Swagger et OpenAPI.
  L’instance Angular existante a été identifiée par son chemin et son proxy puis
  adoptée dans l’état local du lanceur ; aucune seconde instance démarrée.
- Navigateur Chrome/Playwright réel, API réelle : **six connexions/reconnexions**,
  **18 vues authentifiées**, accueil à 375/768/1440 px, aucun débordement horizontal,
  **zéro erreur JavaScript/console inattendue**. Création via Angular, paiement de
  2 500 FCFA, confirmation, annulation/remboursement et affichage de l’heure
  ivoirienne depuis un navigateur `Europe/Brussels` réellement vérifiés.
- **23 captures** et rapport conservés hors `target` dans
  `.local-validation/ci-demo/browser-proof/`. Le runner local reprend le scénario
  versionné avec le créneau libre 19:45 au lieu de 18:00 pour éviter le trajet créé
  par sa première exécution ; aucune règle de planification modifiée.
- Configurations IntelliJ locales ajoutées : backend Java 21, frontend/proxy et
  source PostgreSQL CI sur 5545 avec le nom exact ci-dessus. Anciennes configurations
  conservées et identifiées comme historiques. Connexion SQL validée par le client
  PostgreSQL ; le mot de passe du panneau Database IntelliJ n’est pas enregistré
  dans son PasswordSafe par ce chantier.

Tous les journaux, captures, identifiants chiffrés et configurations `.idea` restent
ignorés par Git. Aucun secret affiché dans les preuves publiables. Base historique
sur 5440 non connectée et non modifiée ; anciens volumes/bases et release
`v1.0.0-tfe` préservés. Ces résultats sont locaux ; ils ne constituent pas une
nouvelle exécution de GitHub Actions pour les changements d’outillage.

### Reprise locale

Application laissée démarrée : http://localhost:4200 ;
http://localhost:8080/swagger-ui/index.html ; http://localhost:8080/v3/api-docs.
Contrôle : `.\demo.ps1 Status`. Compilation complète : `.\compile-all.ps1`.
Reprise vérifiée sans refaire les compilations identiques :
`.\compile-all.ps1 -Resume -Start`. Sans moteur : `.\compile-all.ps1 -SkipDocker`.
Les identifiants fictifs peuvent être consultés par l’utilisateur dans son terminal
avec `.\demo.ps1 Open -Identifiants`, sans les copier dans les journaux ou Git.
Le parcours consomme certains scénarios : pour une nouvelle soutenance, arrêter,
utiliser `.\demo.ps1 Reset` (nouvelle base, anciennes conservées), puis redémarrer
et actualiser le nom de base dans les configurations IntelliJ locales.
