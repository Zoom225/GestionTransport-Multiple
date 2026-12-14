package com.transport.gestiontransport.entity;

import com.transport.gestiontransport.entity.enums.DestinationIvoirienne;
import jakarta.persistence.*;
import lombok.*;

@Embeddable
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class PointTrajet {
    @Enumerated(EnumType.STRING)
    private DestinationIvoirienne communePrecision;
    @Column(length = 120)
    private String zone;
    @Column(length = 200)
    private String lieu;
    @Column(length = 500)
    private String instructions;
}
