package com.transport.gestiontransport.dto.response;

import com.transport.gestiontransport.dto.request.GeographieTrajetRequest.Point;
import com.transport.gestiontransport.entity.enums.TypeDeplacement;

/** Les points et le mode sont absents sur un trajet historique non complété. */
public record RendezVousDto(TypeDeplacement typeDeplacement, Point depart, Point arrivee) {}
