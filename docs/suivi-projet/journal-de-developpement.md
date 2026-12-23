# Journal de développement

Extrait de master arrêté au commit [de91867](https://github.com/Zoom225/GestionTransport-Multiple/commit/de9186798b81292d4d85bffb79b3e263371eb4aa). Les 255 commits, dont 75 fusions, couvrent 22 dates et 7 semaines avec activité. Git indique deux noms d’auteur, mise-a-jour-backend et Zoom225. Ces données ne mesurent ni les heures travaillées ni la part individuelle de chacun.

Le suivi couvre le développement de GestionTransport-Multiple du 11 novembre au 23 décembre 2026. Les travaux antérieurs sont hors périmètre.

Les semaines commencent le lundi et suivent la date locale d’auteur enregistrée par Git.

## Organisation des trajets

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
