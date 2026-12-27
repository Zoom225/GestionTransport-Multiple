package com.transport.gestiontransport;

import com.transport.gestiontransport.repository.AdministrateurRepository;
import com.transport.gestiontransport.repository.AgenceRepository;
import com.transport.gestiontransport.repository.IndisponibiliteServiceRepository;
import com.transport.gestiontransport.repository.PaiementRepository;
import com.transport.gestiontransport.repository.ReservationRepository;
import com.transport.gestiontransport.repository.RestrictionRepository;
import com.transport.gestiontransport.repository.TrajetRepository;
import com.transport.gestiontransport.repository.VehiculeRepository;
import com.transport.gestiontransport.repository.VoyageurRepository;
import com.transport.gestiontransport.service.CatalogueLieuxService;
import jakarta.persistence.EntityManager;
import org.hibernate.Session;
import org.hibernate.jdbc.Work;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.time.Clock;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InitialisationIsoleeTest {
    private static final String COPIE = "transport_demo_ci_001122334455";
    private static final String ADMIN_TEST = "exemple123";
    private static final String VOYAGEUR_TEST = "exemple1234";

    @Mock EntityManager entityManager;
    @Mock Session session;
    @Mock Connection connection;
    @Mock DatabaseMetaData metadata;
    @Mock AgenceRepository agences;
    @Mock AdministrateurRepository administrateurs;
    @Mock VoyageurRepository voyageurs;
    @Mock VehiculeRepository vehicules;
    @Mock IndisponibiliteServiceRepository indisponibilites;
    @Mock TrajetRepository trajets;
    @Mock ReservationRepository reservations;
    @Mock PaiementRepository paiements;
    @Mock RestrictionRepository restrictions;
    @Mock CatalogueLieuxService catalogue;
    @Mock PasswordEncoder encoder;
    InitialisationDonnees initializer;

    @BeforeEach
    void preparer() throws Exception {
        var environment = new org.springframework.mock.env.MockEnvironment();
        environment.setActiveProfiles("demo-fixture");
        initializer = new InitialisationDonnees(agences, vehicules, voyageurs, administrateurs, indisponibilites,
                trajets, reservations, paiements, restrictions, encoder, entityManager, catalogue,
                Clock.systemUTC(), environment);
        when(entityManager.unwrap(Session.class)).thenReturn(session);
        doAnswer(invocation -> {
            invocation.<Work>getArgument(0).execute(connection);
            return null;
        }).when(session).doWork(any(Work.class));
        when(connection.getMetaData()).thenReturn(metadata);
        when(metadata.getDatabaseProductName()).thenReturn("PostgreSQL");
        ReflectionTestUtils.setField(initializer, "demoAdminPassword", ADMIN_TEST);
        ReflectionTestUtils.setField(initializer, "demoVoyageurPassword", VOYAGEUR_TEST);
    }

    @Test
    void conserveDouzeCaracteresSansActivationLocale() throws Exception {
        when(connection.getCatalog()).thenReturn(COPIE);
        when(metadata.getUserName()).thenReturn("transport_demo");

        assertThatThrownBy(() -> initializer.run(null)).hasMessageContaining("au moins 12");
        verifyNoInteractions(encoder);
    }

    @ParameterizedTest
    @CsvSource({"jdbc:postgresql://localhost:5454/tranport_multiples,tranport_multiples,transport",
            "jdbc:postgresql://serveur.example.test:5454/transport_demo_ci_001122334455,transport_demo_ci_001122334455,transport_demo"})
    void refuseLeModeLocalHorsCopieDeBoucleLocale(String url, String database, String role) throws Exception {
        when(connection.getCatalog()).thenReturn(database);
        when(metadata.getUserName()).thenReturn(role);
        if (COPIE.equals(database)) when(metadata.getURL()).thenReturn(url);
        ReflectionTestUtils.setField(initializer, "localCredentials", true);

        assertThatThrownBy(() -> initializer.run(null)).hasMessageContaining("boucle locale");
        verifyNoInteractions(encoder);
    }

    @Test
    void autoriseDixEtOnzeCaracteresSurUneCopieLocale() throws Exception {
        when(connection.getCatalog()).thenReturn(COPIE);
        when(metadata.getUserName()).thenReturn("transport_demo");
        when(metadata.getURL()).thenReturn("jdbc:postgresql://localhost:5454/" + COPIE);
        ReflectionTestUtils.setField(initializer, "localCredentials", true);
        var temoin = new IllegalStateException("Arrêt témoin après encodage");
        when(encoder.encode(ADMIN_TEST)).thenReturn("empreinte-test");
        when(encoder.encode(VOYAGEUR_TEST)).thenThrow(temoin);

        assertThatThrownBy(() -> initializer.run(null)).isSameAs(temoin);
        verify(encoder).encode(ADMIN_TEST);
        verify(encoder).encode(VOYAGEUR_TEST);
    }
}
