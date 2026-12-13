package com.transport.gestiontransport.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.transport.gestiontransport.dto.response.LieuRendezVousDto;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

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

    public List<LieuRendezVousDto> lister() {
        return lieux;
    }
}
