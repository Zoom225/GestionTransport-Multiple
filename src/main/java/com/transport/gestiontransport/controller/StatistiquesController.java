package com.transport.gestiontransport.controller;

import com.transport.gestiontransport.dto.response.StatistiquesResponse;
import com.transport.gestiontransport.service.impl.StatistiquesService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class StatistiquesController {
    private final StatistiquesService statistiques;

    @GetMapping("/api/admin/statistiques")
    public StatistiquesResponse consulter() {
        return statistiques.consulter();
    }
}
