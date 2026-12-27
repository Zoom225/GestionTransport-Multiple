package com.transport.gestiontransport.mapper;

import com.transport.gestiontransport.dto.request.AgenceRequest;
import com.transport.gestiontransport.dto.response.AgenceResponse;
import com.transport.gestiontransport.entity.Agence;
import org.springframework.stereotype.Component;

@Component
public class AgenceMapper {

    public Agence toEntity(AgenceRequest request) {
        if (request == null) {
            return null;
        }
        return Agence.builder()
                .nom(request.getNom())
                .adresse(request.getAdresse())
                .heureOuverture(request.getHeureOuverture())
                .heureFermeture(request.getHeureFermeture())
                .dureeTrajetMinutes(request.getDureeTrajetMinutes())
                .dureeEntreTrajetMinutes(request.getDureeEntreTrajetMinutes())
                .anneeCivile(request.getAnneeCivile())
                .build();
    }

    public AgenceResponse toResponse(Agence agence) {
        if (agence == null) {
            return null;
        }
        return AgenceResponse.builder()
                .id(agence.getId())
                .nom(agence.getNom())
                .adresse(adresseAffichee(agence))
                .heureOuverture(agence.getHeureOuverture())
                .heureFermeture(agence.getHeureFermeture())
                .dureeTrajetMinutes(agence.getDureeTrajetMinutes())
                .dureeEntreTrajetMinutes(agence.getDureeEntreTrajetMinutes())
                .anneeCivile(agence.getAnneeCivile())
                .build();
    }

    // Remplace les anciens libellés de démonstration sans modifier les adresses enregistrées.
    private String adresseAffichee(Agence agence) {
        String adresse = agence.getAdresse();
        if (adresse == null) return null;
        String lieu = adresse.replaceFirst("(?iu)(?:^|, *)adresse ficti(?:ve|f)(?: *[—–-] *projet académique)? *$", "");
        if (lieu.equals(adresse)) return adresse;
        if (lieu.isBlank() && agence.getNom() != null) {
            lieu = agence.getNom().replaceFirst("^Agence Mobilité ", "");
        }
        return switch (lieu) {
            case "Plateau" -> "Plateau, Abidjan, Côte d’Ivoire";
            case "Abidjan", "Bouaké", "Yamoussoukro", "San-Pédro", "Korhogo" -> lieu + ", Côte d’Ivoire";
            default -> lieu;
        };
    }
}
