# Journal de développement

Historique de master arrêté au commit [de91867](https://github.com/Zoom225/GestionTransport-Multiple/commit/de9186798b81292d4d85bffb79b3e263371eb4aa). Les 297 commits, dont 95 fusions, couvrent 31 dates et 13 semaines avec activité. Git indique deux noms d’auteur, mise-a-jour-backend et Zoom225. Ces données ne mesurent ni les heures travaillées ni la part individuelle de chacun.

Aucun commit daté du 29 juillet au 10 novembre 2026 dans cet historique. Les premières semaines concernent le padel. La migration vers le transport apparaît en novembre.

Les semaines commencent le lundi et suivent la date locale d’auteur enregistrée par Git.

## Premier projet de réservation

Semaine du 22/06/2026 · 21 commits

Le projet initial organise des matchs de padel. Cette première version sert de point de départ pour comprendre les notions de membre et de réservation. [2e1096b](https://github.com/Zoom225/GestionTransport-Multiple/commit/2e1096babeda474b2ee47e640762de3e33a955f2)

Le message de commit signale des tests backend réussis. Aucun nombre de tests ne peut en être déduit. [3c8bef9](https://github.com/Zoom225/GestionTransport-Multiple/commit/3c8bef9a86dd460198375c3978dfa0503ee42314)

## Tâches planifiées

Semaine du 29/06/2026 · 8 commits

Activation du planificateur dans la première application. Une action peut ainsi être déclenchée sans intervention à l’écran. [c183b70](https://github.com/Zoom225/GestionTransport-Multiple/commit/c183b70ff7683888a03267cfae571a183eac1386)

Le travail se poursuit sur la présentation du projet. [b080e9a](https://github.com/Zoom225/GestionTransport-Multiple/commit/b080e9a0169c3967086bd40fb99752b87afa3549)

## Création et paiement

Semaine du 06/07/2026 · 2 commits

La demande de création de match, les données initiales et le service de paiement évoluent ensemble. [836d7a9](https://github.com/Zoom225/GestionTransport-Multiple/commit/836d7a96c47deb6712e4d80eb297013c9c8e1b7f)

Le même changement ajoute le README. Comparer les instructions aux fichiers Java modifiés. [836d7a9](https://github.com/Zoom225/GestionTransport-Multiple/commit/836d7a96c47deb6712e4d80eb297013c9c8e1b7f)

## Règles de réservation

Semaine du 13/07/2026 · 4 commits

Les services de match, de réservation et de paiement évoluent. Le domaine reste celui du padel. [c4de2eb](https://github.com/Zoom225/GestionTransport-Multiple/commit/c4de2eb140aeda4517328619cc6fef2f197c5fb7)

Trois fichiers de tests de service changent avec les règles métier. [c4de2eb](https://github.com/Zoom225/GestionTransport-Multiple/commit/c4de2eb140aeda4517328619cc6fef2f197c5fb7)

## Comptes des membres

Semaine du 20/07/2026 · 5 commits

Ajout de passwordHash au modèle Membre. Ce champ appartient à la première version du système de comptes. [ecc04d3](https://github.com/Zoom225/GestionTransport-Multiple/commit/ecc04d3a21bd9a0cb526bcf209e02af7c8f733f1)

Le changement du 25 juillet est intitulé « mise à jour ». Son diff fait foi pour le détail. [af0e3ff](https://github.com/Zoom225/GestionTransport-Multiple/commit/af0e3ff9e4be86b32ab2dff8ab0b1db36ed6f761)

## Deux langues

Semaine du 27/07/2026 · 2 commits

Introduction du français et de l’anglais dans l’interface. [676edcb](https://github.com/Zoom225/GestionTransport-Multiple/commit/676edcb77436f109b7e8dda936275212c7030e33)

Pour suivre cette fonctionnalité dans le temps, comparer avec les fichiers de langues séparés en décembre. [676edcb](https://github.com/Zoom225/GestionTransport-Multiple/commit/676edcb77436f109b7e8dda936275212c7030e33)

## Passage au covoiturage

Semaine du 09/11/2026 · 58 commits

Le schéma évolue vers le transport. Le projet gère désormais des véhicules et distingue chauffeur et passager. [84520cf](https://github.com/Zoom225/GestionTransport-Multiple/commit/84520cfde98854c1300349a4b99897897c91a023)

Une règle empêche de sélectionner le même lieu pour le départ et l’arrivée. [db91cec](https://github.com/Zoom225/GestionTransport-Multiple/commit/db91cec341b92ea3a0a51cd6a15be8b97d8ce9e7)

## Validation du covoiturage

Semaine du 16/11/2026 · 11 commits

Les sanctions et la validation du covoiturage rejoignent les règles métier. [e81284b](https://github.com/Zoom225/GestionTransport-Multiple/commit/e81284bf0bf1bc1a9a82afc39e4b2354039e6da0)

La validation automatisée utilise le Maven fourni par GitHub. [d74caeb](https://github.com/Zoom225/GestionTransport-Multiple/commit/d74caeb117a4b4dd3287a8efd1d5edb71839c6ce)

## Contrôles avant livraison

Semaine du 23/11/2026 · 58 commits

Un audit rassemble les points à vérifier avant la présentation du projet. [066cb53](https://github.com/Zoom225/GestionTransport-Multiple/commit/066cb530da28940aa7a0a001bb78303f05598b9a)

Les validations métier sont consignées dans le dépôt. [c04eaf9](https://github.com/Zoom225/GestionTransport-Multiple/commit/c04eaf9973f8a8c8701c52df3a2d1c924aa1acb5)

## Environnement de compilation

Semaine du 30/11/2026 · 16 commits

Le README rassemble les indications de démarrage du projet unifié. [a422c86](https://github.com/Zoom225/GestionTransport-Multiple/commit/a422c8624dd93706a46fb5b486623d009a6f2535)

Les versions de JPA et Hibernate sont documentées à partir des dépendances résolues. [f02e188](https://github.com/Zoom225/GestionTransport-Multiple/commit/f02e1888c5532cab57c69dfec40f1067c111430b)

## Géographie et heure locale

Semaine du 07/12/2026 · 40 commits

Le catalogue ivoirien prépare le choix des lieux. Le traitement des dates sans heure préserve le jour local. [ab71aca](https://github.com/Zoom225/GestionTransport-Multiple/commit/ab71acad2f1fdd27fe263b7983f62f27dd14472a)

Un test vérifie l’heure ivoirienne depuis un navigateur réglé sur la Belgique. [0316fc6](https://github.com/Zoom225/GestionTransport-Multiple/commit/0316fc6e315cd36deb3dd196ce402552c0afcdf7)

## Parcours de soutenance

Semaine du 14/12/2026 · 42 commits

Les lieux de rendez-vous entrent dans le parcours. La démonstration se concentre sur quatre voyageurs et utilise une base isolée. [23a6f42](https://github.com/Zoom225/GestionTransport-Multiple/commit/23a6f424688caf56c814e5aa4822fe7b39deac04)

Le test attend que le lieu précédent soit effacé lorsque la commune change. [9aa87d7](https://github.com/Zoom225/GestionTransport-Multiple/commit/9aa87d773005f7b3826c938ed8b061aa67e9f0ec)

## Comptes et architecture

Semaine du 21/12/2026 · 30 commits

La gestion des comptes par agence inclut la révocation des sessions. L’accueil évolue ensuite vers une galerie de quatre véhicules. [05a3beb](https://github.com/Zoom225/GestionTransport-Multiple/commit/05a3bebd509c65650e32e2e256659f66e79771e4)

Les vues Angular sont séparées des composants et les règles de participation sont regroupées. Le périmètre public de connexion est resserré. [a576ef6](https://github.com/Zoom225/GestionTransport-Multiple/commit/a576ef6bd9129266166446bc4f024ce75259d618)

[Chronologie complète](chronologie-du-projet.md) · [Fonctionnalités](fonctionnalites-realisees.md) · [Corrections](problemes-et-solutions.md) · [Architecture](evolution-architecture.md)
