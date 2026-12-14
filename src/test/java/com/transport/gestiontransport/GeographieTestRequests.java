package com.transport.gestiontransport;

import com.transport.gestiontransport.dto.request.*;
import com.transport.gestiontransport.entity.enums.*;
import java.time.LocalDateTime;

public final class GeographieTestRequests {
    private GeographieTestRequests() {}
    public static CreateTrajetRequest create(Long vehicule, LocalDateTime date, String type,
            DestinationIvoirienne depart, DestinationIvoirienne arrivee, boolean consentement, Long chauffeur) {
        var mode = depart != null && depart.estDansDistrictAbidjan()
                ? TypeDeplacement.DISTRICT_ABIDJAN : TypeDeplacement.INTERURBAIN;
        var point = new GeographieTrajetRequest.Point(null, "Zone fictive du test", "Lieu identifiable du test", null);
        return new CreateTrajetRequest(vehicule, date, type, depart, arrivee, consentement, chauffeur,
                new GeographieTrajetRequest(mode, point, point));
    }
}