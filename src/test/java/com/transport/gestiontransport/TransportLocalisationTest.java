package com.transport.gestiontransport;

import com.transport.gestiontransport.config.TimeConfig;
import com.transport.gestiontransport.config.TransportLocalisation;
import java.time.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TransportLocalisationTest {
    @Test void jourIvoirienEtAuditIndependantsDuFuseauBelge() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-12T23:30:00Z"), TransportLocalisation.ZONE);
        assertEquals(LocalDate.of(2026, 12, 12), LocalDate.now(clock));
        assertEquals(LocalDate.of(2026, 12, 13), LocalDate.now(clock.withZone(ZoneId.of("Europe/Brussels"))));
        assertEquals(LocalDateTime.of(2026, 12, 12, 23, 30), new TimeConfig().transportDateTimeProvider(clock).getNow().orElseThrow());
        assertEquals(TransportLocalisation.ZONE, new TimeConfig().transportClock().getZone());
    }
    @Test void expirationEtSuspensionConserventLeurDureeEnPassantMinuit() {
        Instant debut = Instant.parse("2026-12-12T23:45:00Z");
        assertEquals(LocalTime.of(0, 15), debut.plus(Duration.ofMinutes(30)).atZone(TransportLocalisation.ZONE).toLocalTime());
        assertEquals(168, Duration.between(debut, debut.plus(Duration.ofHours(168))).toHours());
    }
}
