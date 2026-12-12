package com.transport.gestiontransport.config;

import java.math.BigDecimal;
import java.time.ZoneId;

/** Paramètres de la nouvelle démonstration ; aucune conversion de données historiques. */
public final class TransportLocalisation {
    public static final String DEVISE = "XOF";
    public static final ZoneId ZONE = ZoneId.of("Africa/Abidjan");
    public static final BigDecimal PRIX_PASSAGER = new BigDecimal("2500.00");
    private TransportLocalisation() { }
}
