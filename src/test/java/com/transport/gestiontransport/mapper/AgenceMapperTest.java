package com.transport.gestiontransport.mapper;

import com.transport.gestiontransport.entity.Agence;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class AgenceMapperTest {
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Abidjan | Plateau, adresse fictive — projet académique | Plateau, Abidjan, Côte d’Ivoire",
            "Bouaké | Bouaké, adresse fictive — projet académique | Bouaké, Côte d’Ivoire",
            "Yamoussoukro | Adresse fictive — projet académique | Yamoussoukro, Côte d’Ivoire",
            "San-Pédro | Adresse fictive | San-Pédro, Côte d’Ivoire",
            "Korhogo | Korhogo, adresse fictif | Korhogo, Côte d’Ivoire",
            "Abidjan | Boulevard de la République, Plateau | Boulevard de la République, Plateau",
            "Bouaké | Bouaké, Côte d’Ivoire | Bouaké, Côte d’Ivoire"
    })
    void afficheLeLieuSansModifierLaSource(String ville, String adresse, String attendu) {
        var agence = Agence.builder().nom("Agence Mobilité " + ville).adresse(adresse).build();
        assertThat(new AgenceMapper().toResponse(agence).getAdresse()).isEqualTo(attendu);
        assertThat(agence.getAdresse()).isEqualTo(adresse);
    }
}
