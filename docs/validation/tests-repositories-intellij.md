# Tests des repositories dans IntelliJ

La configuration **Tests repositories - H2** exécute les tests ordinaires sans base externe. Les deux tests de validation du schéma PostgreSQL restent conditionnels et sont ignorés dans ce lancement. Un message SQL de contrainte peut être attendu par un test négatif. Le résultat JUnit ou Surefire détermine le verdict.

La configuration **GestionTransport - Tous les tests PostgreSQL** est préparée avec les bases isolées du script suivant, depuis la racine du projet.

~~~powershell
.\scripts\test-all.ps1
~~~

Le script démarre le conteneur gestiontransport-tests sur le port 5542, crée deux bases à suffixe unique, vérifie le schéma et génère une configuration personnelle IntelliJ. Une configuration ancienne peut encore désigner une base qui n’existe plus ou un conteneur arrêté. Relancer le script renouvelle ces références.

Les paramètres POSTGRES_BASELINE_URL et TRANSPORT_SCHEMA_URL doivent désigner les bases de test préparées. Pour exécuter les 14 tests du dossier repository sans test ignoré, son lancement JUnit personnel a également reçu TRANSPORT_SCHEMA_URL, DB_USER et DB_PASSWORD de la copie PostgreSQL. Les lancements H2 ordinaires ne doivent pas hériter des anciennes adresses. L’application continue à utiliser sa configuration de base métier.

Le contrôle des relations accepte exactement un conducteur, soit l’ancien voyageur conservé dans l’historique, soit le chauffeur d’agence actuel. Une nouvelle lecture JPA vérifie également le chauffeur d’agence et son rattachement au véhicule.

Validation locale du 1er janvier 2027. Tests repositories ordinaires, 12 exécutés et réussis, deux tests PostgreSQL ignorés par leur condition. Validation complète avec scripts/test-all.ps1, 381 tests exécutés, aucun échec, aucune erreur, aucun test ignoré, compilation du JAR réussie. Les deux tests de schéma ont été exécutés sur copie PostgreSQL isolée.

Vérification directe dans IntelliJ après configuration du lancement repository, 14 tests exécutés et réussis sur 14, aucun test ignoré. Les identifiants locaux et adresses de copies restent dans les configurations personnelles ignorées par Git.
