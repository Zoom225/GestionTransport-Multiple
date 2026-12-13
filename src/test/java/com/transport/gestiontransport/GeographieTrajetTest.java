package com.transport.gestiontransport;

import com.transport.gestiontransport.dto.request.GeographieTrajetRequest;
import com.transport.gestiontransport.entity.enums.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import static org.assertj.core.api.Assertions.*;
import static com.transport.gestiontransport.entity.enums.DestinationIvoirienne.*;

class GeographieTrajetTest {
    private GeographieTrajetRequest demande(TypeDeplacement mode, String lieu, DestinationIvoirienne commune) {
        var point = new GeographieTrajetRequest.Point(commune, "Zone du test", lieu, "Entrée principale");
        return new GeographieTrajetRequest(mode, point, point);
    }

    @Test void trajetsValides() {
        demande(TypeDeplacement.DISTRICT_ABIDJAN, "Carrefour du test", null).valider(YOPOUGON, COCODY);
        demande(TypeDeplacement.INTERURBAIN, "Gare du test", null).valider(ABIDJAN, BOUAKE);
        demande(TypeDeplacement.INTERURBAIN, "Gare du test", null).valider(BOUAKE, ABIDJAN);
        demande(TypeDeplacement.INTERURBAIN, "Gare du test", null).valider(KORHOGO, SAN_PEDRO);
    }

    @ParameterizedTest @EnumSource(DestinationIvoirienne.class)
    void classificationExclusiveEtIdentifiantsConserves(DestinationIvoirienne destination) {
        assertThat(TypeDeplacement.DISTRICT_ABIDJAN.accepte(destination))
                .isNotEqualTo(TypeDeplacement.INTERURBAIN.accepte(destination));
        assertThatThrownBy(() -> demande(TypeDeplacement.INTERURBAIN, "Lieu test", null)
                .valider(destination, destination)).isInstanceOf(RuntimeException.class);
    }

    @Test void exclusionsEtCommunesSecondaires() {
        assertThatThrownBy(() -> demande(TypeDeplacement.DISTRICT_ABIDJAN, "Gare", null).valider(YOPOUGON, BOUAKE)).hasMessageContaining("mode");
        assertThatThrownBy(() -> demande(TypeDeplacement.INTERURBAIN, "Gare", null).valider(YOPOUGON, BOUAKE)).hasMessageContaining("mode");
        var depart = new GeographieTrajetRequest.Point(ADJAME, "Secteur gare", "Gare du test", null);
        var arrivee = new GeographieTrajetRequest.Point(null, "Commerce", "Gare du test", null);
        new GeographieTrajetRequest(TypeDeplacement.INTERURBAIN, depart, arrivee).valider(ABIDJAN, BOUAKE);
        assertThatThrownBy(() -> new GeographieTrajetRequest(TypeDeplacement.INTERURBAIN, arrivee, depart).valider(ABIDJAN, BOUAKE)).hasMessageContaining("commune secondaire");
    }

    @Test void lieuxObligatoiresEtTextesControles() {
        for (String lieu : new String[]{"", "  ", "<script>alert(1)</script>", "ligne\nseconde", "a".repeat(201)}) {
            assertThatThrownBy(() -> demande(TypeDeplacement.DISTRICT_ABIDJAN, lieu, null).valider(ABOBO, MARCORY)).isInstanceOf(RuntimeException.class);
        }
        var point = new GeographieTrajetRequest.Point(null, null, "Lieu test", null);
        assertThatThrownBy(() -> new GeographieTrajetRequest(TypeDeplacement.DISTRICT_ABIDJAN, point, null).valider(ABOBO, MARCORY)).hasMessageContaining("deux points");
    }
}
