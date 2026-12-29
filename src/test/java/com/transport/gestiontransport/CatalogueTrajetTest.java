package com.transport.gestiontransport;

import com.transport.gestiontransport.dto.request.GeographieTrajetRequest.Point;
import com.transport.gestiontransport.entity.PointTrajet;
import com.transport.gestiontransport.exception.BusinessException;
import org.junit.jupiter.api.Test;

import static com.transport.gestiontransport.GeographieTestRequests.*;
import static com.transport.gestiontransport.entity.enums.DestinationIvoirienne.*;
import static org.junit.jupiter.api.Assertions.*;

class CatalogueTrajetTest {
    @Test
    void exigeLeNomLaZoneEtLaCommuneDuCatalogue() {
        var lieu = point(ABIDJAN);
        CATALOGUE.verifier(ABIDJAN, lieu, null, null);
        assertThrows(BusinessException.class, () -> CATALOGUE.verifier(ABIDJAN,
                new Point(COCODY, lieu.zone(), "Adresse libre", null), null, null));
        assertThrows(BusinessException.class, () -> CATALOGUE.verifier(ABIDJAN,
                new Point(COCODY, "Autre zone", lieu.lieu(), null), null, null));
        assertThrows(BusinessException.class, () -> CATALOGUE.verifier(ABIDJAN,
                new Point(null, lieu.zone(), lieu.lieu(), null), null, null));
        assertThrows(BusinessException.class, () -> CATALOGUE.verifier(ABIDJAN,
                new Point(ADJAME, lieu.zone(), lieu.lieu(), null), null, null));
    }

    @Test
    void conserveUnAncienLieuSurLeMemePointEtAutoriseLesInstructions() {
        var ancien = new PointTrajet(null, null, "Ancienne adresse", null);
        var conserve = new Point(null, "", ancien.getLieu(), "Entrée principale");
        CATALOGUE.verifier(BOUAKE, conserve, BOUAKE, ancien);
        CATALOGUE.verifier(BOUAKE, point(BOUAKE), BOUAKE, ancien);
        assertThrows(BusinessException.class, () -> CATALOGUE.verifier(YAMOUSSOUKRO, conserve, BOUAKE, ancien));
        assertThrows(BusinessException.class, () -> CATALOGUE.verifier(BOUAKE,
                new Point(null, "", "Adresse modifiée", null), BOUAKE, ancien));
    }
}
