package com.transport.gestiontransport.config;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.autoconfigure.orm.jpa.EntityManagerFactoryDependsOnPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

/** Empêche ddl-auto=update de créer des tables parallèles avant une migration explicite. */
@Configuration(proxyBeanMethods = false)
public class TransportSchemaGuard {
    @Bean
    static EntityManagerFactoryDependsOnPostProcessor schemaGuardBeforeHibernate() {
        return new EntityManagerFactoryDependsOnPostProcessor("transportSchemaPreflight");
    }

    @Bean
    InitializingBean transportSchemaPreflight(DataSource dataSource, Environment environment) {
        return () -> {
            if (environment.acceptsProfiles(Profiles.of("dev-schema"))) {
                if (environment.acceptsProfiles(Profiles.of("production"))) {
                    throw new IllegalStateException("Le profil dev-schema est incompatible avec production.");
                }
                verifyDevelopmentDatabase(dataSource);
            }
            verify(dataSource);
        };
    }

    static void verifyDevelopmentDatabase(DataSource dataSource) throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            String database = connection.getCatalog();
            if (!connection.getMetaData().getDatabaseProductName().equalsIgnoreCase("PostgreSQL")
                    || database == null || !database.matches("gestiontransport_ci_dev(?:_[a-z0-9_]+)?")) {
                throw new IllegalStateException(
                        "dev-schema exige une base PostgreSQL gestiontransport_ci_dev ou une copie suffixée.");
            }
        }
    }

    static void verify(DataSource dataSource) throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            if (!connection.getMetaData().getDatabaseProductName().equalsIgnoreCase("PostgreSQL")) return;
            try (Statement statement = connection.createStatement();
                 ResultSet result = statement.executeQuery("""
                         SELECT CASE WHEN count(*) = 0 THEN 0
                           WHEN count(*) = 11 AND count(*) FILTER (WHERE tablename IN
                             ('administrateurs','agences','indisponibilites_service','paiements','reservations',
                              'restrictions','trajets','vehicules','voyageurs','voyageur_zones_vip','chauffeurs_agence')) = 11 THEN 0 ELSE 1 END
                         FROM pg_tables WHERE schemaname='public'
                         """)) {
                result.next();
                if (result.getLong(1) > 0) {
                    throw new IllegalStateException("Schéma SQL historique détecté : démarrage arrêté avant Hibernate. "
                            + "Sauvegarder, valider la migration Transport sur copie puis obtenir la validation métier. "
                            + "Aucune création automatique de tables parallèles n'est autorisée.");
                }
            }
            try (Statement statement = connection.createStatement();
                 ResultSet result = statement.executeQuery("""
                         SELECT count(*) FROM information_schema.columns
                         WHERE table_schema = 'public'
                           AND (table_name, column_name) IN (
                             ('paiements','montant'), ('trajets','prix_total'),
                             ('trajets','prix_par_passager'), ('vehicules','prix'), ('voyageurs','solde'))
                           AND (data_type <> 'numeric'
                             OR numeric_precision IS DISTINCT FROM 19 OR numeric_scale IS DISTINCT FROM 2)
                         """)) {
                result.next();
                if (result.getLong(1) > 0) {
                    throw new IllegalStateException("Montants SQL à migrer avant Hibernate. "
                            + "Valider et appliquer scripts/migrations/issue-45-montants-bigdecimal.sql sur une copie.");
                }
            }
        }
    }
}
