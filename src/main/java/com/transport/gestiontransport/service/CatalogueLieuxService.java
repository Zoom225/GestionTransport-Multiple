package com.transport.gestiontransport.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.transport.gestiontransport.dto.response.LieuRendezVousDto;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import com.transport.gestiontransport.dto.request.GeographieTrajetRequest.Point;
import com.transport.gestiontransport.entity.PointTrajet;
import com.transport.gestiontransport.entity.enums.DestinationIvoirienne;
import com.transport.gestiontransport.exception.BusinessException;
import java.util.Objects;
import java.io.IOException;
import java.util.List;

@Service
public class CatalogueLieuxService {
    private final List<LieuRendezVousDto> lieux;

    public CatalogueLieuxService(ObjectMapper mapper) {
        var fichier = new ClassPathResource("geographie/lieux-rendez-vous.json");
        try (var contenu = fichier.getInputStream()) {
            lieux = List.copyOf(mapper.readValue(contenu, new TypeReference<List<LieuRendezVousDto>>() {}));
        } catch (IOException e) {
            throw new IllegalStateException("Le catalogue des lieux de rendez-vous est illisible.", e);
        }
    }

    // Une ancienne adresse peut rester sur son trajet, même si les instructions changent.
    public void verifier(DestinationIvoirienne ville, Point point,
                         DestinationIvoirienne villeInitiale, PointTrajet ancien) {
        if (ancien != null && ville == villeInitiale
                && ancien.getCommunePrecision() == point.communePrecision()
                && Objects.equals(vide(ancien.getZone()), vide(point.zone()))
                && Objects.equals(ancien.getLieu(), point.lieu())) {
            return;
        }
        var destination = ville == DestinationIvoirienne.ABIDJAN ? point.communePrecision() : ville;
        if (destination == null || lieux.stream().noneMatch(lieu -> lieu.destination() == destination
                && lieu.zone().equals(point.zone()) && lieu.nom().equals(point.lieu()))) {
            throw new BusinessException("Sélectionnez un lieu du catalogue pour la destination choisie.");
        }
    }

    private static String vide(String zone) {
        return zone == null ? "" : zone;
    }

    public List<LieuRendezVousDto> lister() {
        return lieux;
    }
}
