package com.transport.gestiontransport.controller;

import com.transport.gestiontransport.dto.request.TrajetRequest;
import com.transport.gestiontransport.entity.Voyageur;
import com.transport.gestiontransport.dto.request.CreateTrajetRequest;
import com.transport.gestiontransport.dto.response.TrajetDto;
import com.transport.gestiontransport.dto.response.LieuRendezVousDto;
import com.transport.gestiontransport.dto.response.RendezVousDto;
import com.transport.gestiontransport.entity.enums.DestinationIvoirienne;
import com.transport.gestiontransport.entity.enums.TypeDeplacement;
import com.transport.gestiontransport.exception.BusinessException;
import com.transport.gestiontransport.service.CatalogueLieuxService;
import com.transport.gestiontransport.service.TrajetService;
import com.transport.gestiontransport.service.impl.AdminAuthorizationService;
import com.transport.gestiontransport.service.impl.VoyageurCourantService;
import com.transport.gestiontransport.service.impl.RendezVousService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/trajets")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Trajets", description = "Endpoints de gestion des trajets de transport.")
public class TrajetController {

    private final TrajetService trajetService;
    private final AdminAuthorizationService adminAuthorizationService;
    private final VoyageurCourantService currentVoyageurService;
    private final RendezVousService rendezVousService;
    private final CatalogueLieuxService catalogueLieux;

    @GetMapping("/{id}/rendez-vous")
    @Operation(summary = "Consulter les lieux exacts", description = "Responsable, chauffeur, voyageur confirmé ou administrateur dans son périmètre.")
    public RendezVousDto rendezVous(@PathVariable Long id) {
        return rendezVousService.consulter(id);
    }

    @PostMapping("/{id}/sanction/pay")
    public ResponseEntity<Void> payerSanction(@PathVariable Long id) {
        trajetService.payerSanction(id, currentVoyageurService.currentVoyageurId());
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Créer un trajet",
            description = "Crée un trajet PUBLIC ou PRIVÉ pour le voyageur connecté. " +
                    "Le chauffeur est identifié depuis la session ; un administrateur doit sélectionner un chauffeur autorisé.",
            security = @SecurityRequirement(name = "Bearer Auth")
    )
    // Reçoit les données validées du trajet et oriente la création selon le rôle.
    @PostMapping
    public ResponseEntity<TrajetDto> createTrajet(@Valid @RequestBody CreateTrajetRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String username = authentication.getName();
        log.info("Requête de création de trajet reçue de l'utilisateur '{}' pour le vehicule ID {}", username, request.vehiculeId());

        if (username == null || "anonymousUser".equals(username)) {
            log.warn("Tentative de création de trajet par un utilisateur non authentifié.");
            return new ResponseEntity<>(HttpStatus.UNAUTHORIZED);
        }

        TrajetDto createdTrajet = adminAuthorizationService.isAdmin()
                ? trajetService.createTrajetForAdmin(request) : trajetService.createTrajet(request, username);
        return new ResponseEntity<>(createdTrajet, HttpStatus.CREATED);
    }

    @Operation(
            summary = "Lister tous les trajets",
            description = "Retourne les trajets visibles pour l'administrateur connecté. " +
                    "Un admin GLOBAL voit tous les trajets ; un admin AGENCE voit uniquement ceux de son agence.",
            security = @SecurityRequirement(name = "Bearer Auth")
    )
    @GetMapping
    public ResponseEntity<List<TrajetDto>> getAllTrajets() {
        return ResponseEntity.ok(adminAuthorizationService.filterTrajetDtos(trajetService.findAllTrajets()));
    }

    @Operation(
            summary = "Lister les trajets publics disponibles",
            description = "Retourne les trajets PUBLICS planifiés et encore disponibles. Endpoint public."
    )
    @GetMapping("/public")
    public ResponseEntity<List<TrajetDto>> getPublicTrajets(
            @RequestParam(required = false) DestinationIvoirienne depart,
            @RequestParam(required = false) DestinationIvoirienne arrivee,
            @RequestParam(required = false) LocalDate date,
            @RequestParam(required = false) TypeDeplacement typeDeplacement) {
        if (typeDeplacement != null && ((depart != null && !typeDeplacement.accepte(depart))
                || (arrivee != null && !typeDeplacement.accepte(arrivee)))) {
            throw new BusinessException("Destination incompatible avec le mode de déplacement.");
        }
        return ResponseEntity.ok(trajetService.searchPublicTrajets(depart, arrivee, date).stream()
                .filter(t -> typeDeplacement == null || (typeDeplacement.accepte(t.villeDepart())
                        && typeDeplacement.accepte(t.villeArrivee()))).toList());
    }

    @GetMapping("/villes")
    public List<DestinationIvoirienne.Option> getVilles() {
        return DestinationIvoirienne.options();
    }

    @GetMapping("/lieux")
    @Operation(summary = "Lister les lieux publics du catalogue de rendez-vous")
    public List<LieuRendezVousDto> getLieux() {
        return catalogueLieux.lister();
    }

    @Operation(
            summary = "Consulter un trajet",
            description = "Retourne le détail d'un trajet. Accessible aux voyageurs et aux administrateurs authentifiés.",
            security = @SecurityRequirement(name = "Bearer Auth")
    )
    @GetMapping("/{id}")
    public ResponseEntity<TrajetDto> getById(
            @Parameter(description = "ID du trajet", required = true)
            @PathVariable Long id) {
        return ResponseEntity.ok(trajetService.getTrajetDtoById(id));
    }

    @Operation(
            summary = "Lister les trajets organisés par un voyageur",
            description = "Retourne les trajets organisés par le voyageur connecté. " +
                    "Le voyageur connecté doit correspondre à l'ID fourni.",
            security = @SecurityRequirement(name = "Bearer Auth")
    )
    @GetMapping("/organisateur/{organisateurId}")
    public ResponseEntity<List<TrajetDto>> getByOrganisateur(
            @Parameter(description = "ID de l'organisateur", required = true)
            @PathVariable Long organisateurId) {
        currentVoyageurService.requireCurrentVoyageur(organisateurId);
        return ResponseEntity.ok(trajetService.findByOrganisateur(organisateurId));
    }

    @Operation(
            summary = "Lister les trajets d'une agence",
            description = "Retourne les trajets d'une agence. Accessible à un admin GLOBAL ou à un admin AGENCE dans son périmètre.",
            security = @SecurityRequirement(name = "Bearer Auth")
    )
    @GetMapping("/agence/{agenceId}")
    public ResponseEntity<List<TrajetDto>> getByAgence(
            @Parameter(description = "ID de cette agence", required = true)
            @PathVariable Long agenceId) {
        adminAuthorizationService.checkAgenceAccess(agenceId);
        return ResponseEntity.ok(trajetService.findByAgence(agenceId));
    }

    @Operation(
            summary = "Modifier un trajet",
            description = "Modifie un trajet existant. Accessible uniquement au voyageur organisateur.",
            security = @SecurityRequirement(name = "Bearer Auth")
    )
    @PutMapping("/{id}")
    public ResponseEntity<TrajetDto> updateTrajet(
            @Parameter(description = "ID du trajet", required = true)
            @PathVariable Long id,
            @Valid @RequestBody TrajetRequest request) {
        currentVoyageurService.requireCurrentVoyageur(request.getOrganisateurId());
        return ResponseEntity.ok(trajetService.updateTrajet(id, request));
    }

    @Operation(summary = "Supprimer un trajet planifié sans historique", security = @SecurityRequirement(name = "Bearer Auth"))
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTrajet(@PathVariable Long id) {
        trajetService.deleteTrajet(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Annuler un trajet",
            description = "Annule un trajet existant. Accessible uniquement au voyageur organisateur.",
            security = @SecurityRequirement(name = "Bearer Auth")
    )
    @PatchMapping("/{id}/cancel")
    public ResponseEntity<Void> cancelTrajet(
            @Parameter(description = "ID du trajet", required = true)
            @PathVariable Long id,
            @RequestParam(required = false) Long requesterId) {
        Voyageur currentVoyageur = currentVoyageurService.currentVoyageur();
        if (requesterId != null && !currentVoyageur.getId().equals(requesterId)) {
            return new ResponseEntity<>(HttpStatus.FORBIDDEN);
        }
        trajetService.cancelTrajet(id, currentVoyageur.getId());
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Convertir un trajet privé en public",
            description = "Publie un trajet privé consentant dans les 24 heures avant départ. " +
                    "Accessible à un admin GLOBAL ou à un admin AGENCE dans son périmètre.",
            security = @SecurityRequirement(name = "Bearer Auth")
    )
    @PatchMapping("/{id}/convert-public")
    public ResponseEntity<Void> convertToPublic(
            @Parameter(description = "ID du trajet", required = true)
            @PathVariable Long id) {
        adminAuthorizationService.checkTrajetAccess(id); // Ligne modifiée
        trajetService.convertToPublic(id);
        return ResponseEntity.noContent().build();
    }
}
