package com.transport.gestiontransport.controller;

import com.transport.gestiontransport.dto.response.CompteResponse;
import com.transport.gestiontransport.entity.enums.StatutCompte;
import com.transport.gestiontransport.service.impl.CompteService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/comptes")
@RequiredArgsConstructor
public class CompteController {
    private final CompteService comptes;

    public record Changement(@NotNull StatutCompte statut) {}

    @GetMapping
    public List<CompteResponse> consulter() {
        return comptes.consulter();
    }

    @PatchMapping("/voyageurs/{id}")
    public CompteResponse changerVoyageur(@PathVariable Long id, @Valid @RequestBody Changement demande) {
        return comptes.changerVoyageur(id, demande.statut());
    }

    @PatchMapping("/administrateurs/{id}")
    public CompteResponse changerAdministrateur(@PathVariable Long id, @Valid @RequestBody Changement demande) {
        return comptes.changerAdministrateur(id, demande.statut());
    }
}
