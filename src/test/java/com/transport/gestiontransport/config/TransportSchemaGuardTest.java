package com.transport.gestiontransport.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.config.ConfigDataEnvironmentPostProcessor;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import java.util.Map;
import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.Statement;
import java.sql.ResultSet;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class TransportSchemaGuardTest {
    @Test
    void chargeLaConfigurationPrincipaleEnValidationEtLeProfilDedieEnUpdate() {
        for (String profile : new String[]{"default", "dev-schema", "production"}) {
            StandardEnvironment environment = new StandardEnvironment();
            environment.getPropertySources().addFirst(new MapPropertySource("configuration-test", Map.of(
                    "spring.config.location", "file:src/main/resources/application.properties",
                    "spring.profiles.active", profile)));
            ConfigDataEnvironmentPostProcessor.applyTo(environment);
            assertThat(environment.getProperty("spring.jpa.hibernate.ddl-auto"))
                    .isEqualTo(profile.equals("dev-schema") ? "update" : "validate");
            assertThat(environment.getProperty("spring.datasource.driver-class-name"))
                    .isEqualTo("org.postgresql.Driver");
        }
    }

    @Test
    void reserveLeProfilDeDeveloppementAuxBasesIvoiriennesDediees() throws Exception {
        DataSource source = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        DatabaseMetaData metadata = mock(DatabaseMetaData.class);
        when(source.getConnection()).thenReturn(connection);
        when(connection.getMetaData()).thenReturn(metadata);
        when(metadata.getDatabaseProductName()).thenReturn("PostgreSQL");
        for (String database : new String[]{"gestiontransport_ci_dev", "gestiontransport_ci_dev_validation"}) {
            when(connection.getCatalog()).thenReturn(database);
            assertThatCode(() -> TransportSchemaGuard.verifyDevelopmentDatabase(source)).doesNotThrowAnyException();
        }
        for (String database : new String[]{"transportService", "transport_demo_ci_8c3a983ed440", "gestiontransport_ci"}) {
            when(connection.getCatalog()).thenReturn(database);
            assertThatThrownBy(() -> TransportSchemaGuard.verifyDevelopmentDatabase(source))
                    .isInstanceOf(IllegalStateException.class);
        }
    }

    @Test
    void refuseUnSchemaHistoriqueAvantTouteGenerationHibernate() throws Exception {
        assertThatThrownBy(() -> TransportSchemaGuard.verify(postgres(1, 0)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("avant Hibernate");
    }

    @Test
    void accepteUneBasePostgresNeuveOuMigree() throws Exception {
        assertThatCode(() -> TransportSchemaGuard.verify(postgres(0, 0))).doesNotThrowAnyException();
    }

    @Test
    void refuseLesMontantsFlottantsAvantHibernate() throws Exception {
        assertThatThrownBy(() -> TransportSchemaGuard.verify(postgres(0, 1)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("issue-45-montants-bigdecimal.sql");
    }


    @Test
    void preserveLesTestsH2Existants() throws Exception {
        DataSource source = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        DatabaseMetaData metadata = mock(DatabaseMetaData.class);
        when(source.getConnection()).thenReturn(connection);
        when(connection.getMetaData()).thenReturn(metadata);
        when(metadata.getDatabaseProductName()).thenReturn("H2");
        TransportSchemaGuard.verify(source);
        verify(connection, never()).createStatement();
    }

    private DataSource postgres(long tablesHistoriques, long colonnesMonetairesIncompatibles) throws Exception {
        DataSource source = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        DatabaseMetaData metadata = mock(DatabaseMetaData.class);
        Statement statement = mock(Statement.class);
        ResultSet result = mock(ResultSet.class);
        when(source.getConnection()).thenReturn(connection);
        when(connection.getMetaData()).thenReturn(metadata);
        when(metadata.getDatabaseProductName()).thenReturn("PostgreSQL");
        when(connection.createStatement()).thenReturn(statement);
        when(statement.executeQuery(anyString())).thenReturn(result);
        when(result.getLong(1)).thenReturn(tablesHistoriques, colonnesMonetairesIncompatibles);
        return source;
    }
}
