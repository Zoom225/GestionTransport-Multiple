package com.transport.gestiontransport.dto.response;

import java.math.BigDecimal;

public record StatistiquesResponse(long total, long enAttente, BigDecimal recettes) {}
