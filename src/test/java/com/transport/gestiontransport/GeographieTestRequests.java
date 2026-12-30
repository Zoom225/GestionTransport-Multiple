package com.transport.gestiontransport;

import com.transport.gestiontransport.dto.request.*;
import com.transport.gestiontransport.entity.enums.*;
import java.time.LocalDateTime;

public final class GeographieTestRequests {
    private GeographieTestRequests() {}
    public static final com.transport.gestiontransport.service.CatalogueLieuxService CATALOGUE =
            new com.transport.gestiontransport.service.CatalogueLieuxService(
                    new com.fasterxml.jackson.databind.ObjectMapper().findAndRegisterModules());

    static GeographieTrajetRequest.Point point(DestinationIvoirienne ville) {
        var commune = ville == DestinationIvoirienne.ABIDJAN ? DestinationIvoirienne.COCODY : null;
        var lieu = CATALOGUE.lister().stream()
                .filter(p -> p.destination() == (commune == null ? ville : commune))
                .findFirst().orElseThrow();
        return new GeographieTrajetRequest.Point(commune, lieu.zone(), lieu.nom(), null);
    }

    public static CreateTrajetRequest create(Long vehicule, LocalDateTime date, String type,
            DestinationIvoirienne depart, DestinationIvoirienne arrivee, boolean consentement, Long chauffeur) {
        var mode = depart != null && depart.estDansDistrictAbidjan()
                ? TypeDeplacement.DISTRICT_ABIDJAN : TypeDeplacement.INTERURBAIN;
        return new CreateTrajetRequest(vehicule, date, type, depart, arrivee, consentement, "PRIVE".equals(type), chauffeur,
                new GeographieTrajetRequest(mode, point(depart), point(arrivee)));
    }
}