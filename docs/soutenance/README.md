# Supports de soutenance

Édition du 30 décembre 2026, fondée sur le code master e150a78.

- [Guide de démonstration, 21 pages](Guide-demonstration.pdf), avec connexions, parcours publics et privés, paiements, compléments, suspension, requêtes SQL et lignes de code.
- [Cahier des charges, 21 pages](Cahier-des-charges.pdf), avec besoins, règles, cas d’utilisation, modèle entité-association, schéma relationnel, architecture, séquence et recette.

Les deux documents commencent par un sommaire numéroté cliquable. Les 49 repères de code distincts pointent vers le commit e150a78 afin de conserver leurs numéros de ligne.

Les sources imprimables sont [le guide HTML](Guide-demonstration.html) et [le cahier des charges HTML](Cahier-des-charges.html). Les illustrations sont intégrées et les documents utilisent le format A4.

La validation complète de référence compte 380 tests Java et 144 tests Angular. Les 77 tests ciblés de stabilité rejoués pour cette édition ont réussi. La CI du master a réussi lors de la validation 52779769836.

Pendant cette édition, le conteneur PostgreSQL local de référence était absent du moteur Docker courant. Les requêtes SQL sur les données personnelles n’ont donc pas été rejouées. Cette limite est signalée dans le guide. Les migrations précédemment validées et les tests isolés ne constituent pas une vérification de disponibilité de cette base locale.

Les mots de passe applicatifs restent dans la configuration locale. Les documents distinguent les paiements simulés, les sanctions historiques et les règles actuelles.
