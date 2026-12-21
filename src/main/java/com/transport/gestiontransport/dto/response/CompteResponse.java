package com.transport.gestiontransport.dto.response;

import com.transport.gestiontransport.entity.enums.StatutCompte;

public record CompteResponse(Long id, String type, String identifiant, String nom, String agence,
                             StatutCompte statut, boolean modifiable) {}
