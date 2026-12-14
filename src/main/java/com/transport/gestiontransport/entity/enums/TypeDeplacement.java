package com.transport.gestiontransport.entity.enums;

public enum TypeDeplacement {
    DISTRICT_ABIDJAN, INTERURBAIN;

    public boolean accepte(DestinationIvoirienne destination) {
        return destination != null && (this == DISTRICT_ABIDJAN
                ? destination.estDansDistrictAbidjan() : !destination.estDansDistrictAbidjan());
    }
}
