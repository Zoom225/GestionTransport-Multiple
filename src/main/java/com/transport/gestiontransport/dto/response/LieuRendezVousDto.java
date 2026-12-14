package com.transport.gestiontransport.dto.response;

import com.transport.gestiontransport.entity.enums.DestinationIvoirienne;

import java.time.LocalDate;

public record LieuRendezVousDto(
        String id,
        DestinationIvoirienne destination,
        String ville,
        String commune,
        String zone,
        String nom,
        String type,
        String adresse,
        Double latitude,
        Double longitude,
        String source,
        LocalDate verifieLe
) {}
