package com.transport.gestiontransport.entity.converter;

import com.transport.gestiontransport.entity.enums.TypeVoyageur;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** Maps the API's GLOBAL and AGENCE categories to GLOBAL and AGENCE in storage. */
@Converter
public class TypeVoyageurConverter implements AttributeConverter<TypeVoyageur, String> {
    @Override
    public String convertToDatabaseColumn(TypeVoyageur type) {
        if (type == null) return null;
        return switch (type) {
            case GLOBAL -> "GLOBAL";
            case AGENCE -> "AGENCE";
            case LIBRE -> "LIBRE";
        };
    }

    @Override
    public TypeVoyageur convertToEntityAttribute(String value) {
        if (value == null) return null;
        return switch (value) {
            case "GLOBAL" -> TypeVoyageur.GLOBAL;
            case "AGENCE" -> TypeVoyageur.AGENCE;
            default -> TypeVoyageur.valueOf(value);
        };
    }
}
