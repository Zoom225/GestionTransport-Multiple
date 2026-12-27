package com.transport.gestiontransport.controller;

import com.transport.gestiontransport.service.AlertesReservation;
import com.transport.gestiontransport.service.impl.VoyageurCourantService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.async.DeferredResult;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class AlertesReservationController {
    private final AlertesReservation alertes;
    private final VoyageurCourantService courant;

    // Le destinataire provient exclusivement du voyageur authentifié.
    @GetMapping("/api/reservations/voyageur/alertes")
    public DeferredResult<AlertesReservation.Alerte> attendre(
            @RequestParam(required = false) UUID depuis, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return alertes.attendre(courant.currentVoyageur().getId(), depuis);
    }
}
