# Refactoring C?te d?Ivoire ? issue #116

?tat : chantier en cours, non livrable. Ne pas d?ployer cette branche ni la connecter ? une base historique.

## Base et p?rim?tre r?alis?
Branche feature/localisation-cote-ivoire cr??e depuis f6eefc5, t?te du candidat corrig? #115 encore ouvert. Le r?pertoire ?tait propre. Aucun reset, aucune r??criture publi?e, aucune modification de la release v1.0.0-tfe.

Renommage VilleBelge vers DestinationIvoirienne dans les entit?s, DTO, API, services et tests. Catalogue de 40 destinations avec codes stables, accents, nature et groupe expos?s par l?API existante /api/trajets/villes. Les s?lecteurs Angular exploitent cette source. Les parcours synth?tiques Java utilisent des communes d?Abidjan ; aucune ligne PostgreSQL historique n?a ?t? convertie.

Sources g?ographiques : [DGI, district d?Abidjan](https://fiscalitelocale.dgi.gouv.ci/collectivite.php?id=202), [Gouvernement, communes](https://gouv.ci/publications/conseils-des-ministres/3002), [C?te d?Ivoire Tourisme, Assinie-Mafia](https://www.tourisme.ci/destinations-touristiques/assinie-mafia/). Anyama, Bingerville et Songon regroup?es avec Abidjan ; Assinie-Mafia affich?e comme localit?, sans pr?tention de classification administrative exhaustive.

## Migration pr?par?e
scripts/migrations/issue-116-destinations-ivoiriennes.sql : transaction, contr?le du nom de base, refus de toute destination historique, remplacement des deux CHECK uniquement. Aucune modification des identifiants, montants, dates, relations ou index. Les neuf tables restent pr?sentes. Seconde ex?cution pr?vue sans effet sur les donn?es. Int?gration dans la pr?paration des tests locaux et CI ; validation r?elle PostgreSQL ? confirmer.

Retour arri?re : sur une base de test jetable vide, recr?er une nouvelle base avec scripts/schema-transport.sql et le code stable. Conserver la base ivoirienne si elle contient des donn?es ; ne jamais r?appliquer les contraintes belges sur ses trajets. Aucune proc?dure de migration m?tier autoris?e.

## Preuves
Commande cibl?e Windows : ./mvnw.cmd -Dtest=DestinationIvoirienneTest,TrajetServiceTest,AdminAuthorizationServiceTest test : 33 tests, z?ro ?chec, z?ro erreur, z?ro ignor?. Compilation Java 21 r?ussie dans cette ex?cution.
Tests frontend initialement impossibles : vitest absent. Build initial impossible : ng absent. npm ci --ignore-scripts lanc? depuis le verrou existant, sans ajout de d?pendance. Suite PostgreSQL via scripts/test-all.ps1 -NoIdeConfig lanc?e ; r?sultat ? relever avant toute livraison. Ne pas assimiler ces lancements ? des succ?s.

## Travaux restant obligatoires
- XOF et tarifs fictifs 2 500 / 10 000 FCFA : non r?alis?s ; les tarifs EUR actuels restent pr?sents. Aucun historique converti.
- Africa/Abidjan et tests de minuit : non r?alis?s ; Clock UTC existante conserv?e.
- Nouvelle d?monstration ivoirienne isol?e, fixtures SQL, DataInitializer (libell?s d?agence encore anciens), scripts de parcours : ? terminer. demo.ps1 existant d?crit encore l?ancienne d?monstration et ne doit pas servir ? valider cette branche.
- Traductions, liens de recherche, images belges, palette, fr-CI et responsive : ? terminer. Aucune nouvelle image ni licence revendiqu?e.
- Suite compl?te backend/frontend, migration PostgreSQL ex?cut?e deux fois et refus historiques, Docker, navigateur, OpenAPI et CI verte : ? obtenir.
- README, guides, diagrammes, tra?abilit? et ?l?ments PDF : ? actualiser. Aucun PDF modifi?.

## S?curit? et int?grit?
Aucune modification de SecurityConfig, JWT, BCrypt, CORS, guards, transactions ou verrouillages. Aucun acc?s aux bases m?tier, aucune suppression de volume ni conversion de donn?es historiques. La validation de non-r?gression compl?te reste indispensable.

## Skills
Catalogue disponible consult?. Aucun Skill Java/Spring, Angular, PostgreSQL, migration, UI UX Pro Max ou Playwright pr?sent. Le Skill ij-debugger est disponible mais non utilis? : aucun diagnostic n?cessitant une session de d?bogage. Aucun Skill install? ou pr?tendument ex?cut?.

## D?marrage
Aucune commande de d?marrage ivoirienne valid?e ? ce stade. Pour la validation cibl?e : Java 21 puis ./mvnw.cmd -Dtest=DestinationIvoirienneTest,TrajetServiceTest,AdminAuthorizationServiceTest test. Pour pr?parer les bases de test isol?es : ./scripts/test-all.ps1 -NoIdeConfig. Ne pas utiliser les identifiants ni la base m?tier.
