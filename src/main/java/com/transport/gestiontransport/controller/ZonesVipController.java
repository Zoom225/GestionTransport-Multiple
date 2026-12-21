package com.transport.gestiontransport.controller;

import com.transport.gestiontransport.service.impl.ZonesVipService;
import com.transport.gestiontransport.service.impl.ZonesVipService.Acces;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/voyageurs/{id}/zones-vip")
public class ZonesVipController {
    private final ZonesVipService zones;

    @GetMapping
    public Acces consulter(@PathVariable Long id) {
        return zones.consulter(id);
    }

    @PutMapping
    public Acces attribuer(@PathVariable Long id, @Valid @RequestBody Acces acces) {
        return zones.attribuer(id, acces);
    }
}
