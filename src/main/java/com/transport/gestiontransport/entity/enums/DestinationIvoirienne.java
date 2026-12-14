package com.transport.gestiontransport.entity.enums;

import java.util.Arrays;
import java.util.List;

/** Catalogue de destinations ; les communes ne sont pas des villes indépendantes. */
public enum DestinationIvoirienne {
    ABIDJAN("Abidjan", "DESTINATION_GENERIQUE", "ABIDJAN"),
    YAMOUSSOUKRO("Yamoussoukro", "VILLE", "AUTRES"),
    BOUAKE("Bouaké", "VILLE", "AUTRES"),
    SAN_PEDRO("San-Pédro", "VILLE", "AUTRES"),
    KORHOGO("Korhogo", "VILLE", "AUTRES"),
    DALOA("Daloa", "VILLE", "AUTRES"),
    MAN("Man", "VILLE", "AUTRES"),
    GAGNOA("Gagnoa", "VILLE", "AUTRES"),
    ABENGOUROU("Abengourou", "VILLE", "AUTRES"),
    BONDOUKOU("Bondoukou", "VILLE", "AUTRES"),
    ODIENNE("Odienné", "VILLE", "AUTRES"),
    SEGUELA("Séguéla", "VILLE", "AUTRES"),
    DIVO("Divo", "VILLE", "AUTRES"),
    SOUBRE("Soubré", "VILLE", "AUTRES"),
    AGBOVILLE("Agboville", "VILLE", "AUTRES"),
    GRAND_BASSAM("Grand-Bassam", "VILLE", "AUTRES"),
    DABOU("Dabou", "VILLE", "AUTRES"),
    ADZOPE("Adzopé", "VILLE", "AUTRES"),
    ABOISSO("Aboisso", "VILLE", "AUTRES"),
    FERKESSEDOUGOU("Ferkessédougou", "VILLE", "AUTRES"),
    TOUBA("Touba", "VILLE", "AUTRES"),
    BOUNA("Bouna", "VILLE", "AUTRES"),
    DUEKOUE("Duékoué", "VILLE", "AUTRES"),
    SINFRA("Sinfra", "VILLE", "AUTRES"),
    ISSIA("Issia", "VILLE", "AUTRES"),
    BINGERVILLE("Bingerville", "COMMUNE", "ABIDJAN"),
    ANYAMA("Anyama", "COMMUNE", "ABIDJAN"),
    SONGON("Songon", "COMMUNE", "ABIDJAN"),
    JACQUEVILLE("Jacqueville", "VILLE", "AUTRES"),
    ASSINIE_MAFIA("Assinie-Mafia", "LOCALITE", "AUTRES"),
    ABOBO("Abobo", "COMMUNE", "ABIDJAN"),
    ADJAME("Adjamé", "COMMUNE", "ABIDJAN"),
    ATTECOUBE("Attécoubé", "COMMUNE", "ABIDJAN"),
    COCODY("Cocody", "COMMUNE", "ABIDJAN"),
    KOUMASSI("Koumassi", "COMMUNE", "ABIDJAN"),
    MARCORY("Marcory", "COMMUNE", "ABIDJAN"),
    PLATEAU("Plateau", "COMMUNE", "ABIDJAN"),
    PORT_BOUET("Port-Bouët", "COMMUNE", "ABIDJAN"),
    TREICHVILLE("Treichville", "COMMUNE", "ABIDJAN"),
    YOPOUGON("Yopougon", "COMMUNE", "ABIDJAN");

    private final String libelle;
    private final String nature;
    private final String groupe;
    DestinationIvoirienne(String libelle, String nature, String groupe) {
        this.libelle = libelle; this.nature = nature; this.groupe = groupe;
    }
    public String getLibelle() { return libelle; }
    public boolean estDansDistrictAbidjan() { return "ABIDJAN".equals(groupe) && this != ABIDJAN; }
    public record Option(String code, String libelle, String nature, String groupe) {
        @com.fasterxml.jackson.annotation.JsonProperty
        public TypeDeplacement typeDeplacement() {
            return DestinationIvoirienne.valueOf(code).estDansDistrictAbidjan()
                    ? TypeDeplacement.DISTRICT_ABIDJAN : TypeDeplacement.INTERURBAIN;
        }
    }
    public static List<Option> options() {
        return Arrays.stream(values()).map(d -> new Option(d.name(), d.libelle, d.nature, d.groupe)).toList();
    }
}
