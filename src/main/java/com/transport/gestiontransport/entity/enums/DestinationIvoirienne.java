package com.transport.gestiontransport.entity.enums;

import java.util.Arrays;
import java.util.List;

/** Catalogue de destinations ; les communes ne sont pas des villes ind?pendantes. */
public enum DestinationIvoirienne {
    ABIDJAN("Abidjan", "DESTINATION_GENERIQUE", "ABIDJAN"),
    YAMOUSSOUKRO("Yamoussoukro", "VILLE", "AUTRES"),
    BOUAKE("Bouak?", "VILLE", "AUTRES"),
    SAN_PEDRO("San-P?dro", "VILLE", "AUTRES"),
    KORHOGO("Korhogo", "VILLE", "AUTRES"),
    DALOA("Daloa", "VILLE", "AUTRES"),
    MAN("Man", "VILLE", "AUTRES"),
    GAGNOA("Gagnoa", "VILLE", "AUTRES"),
    ABENGOUROU("Abengourou", "VILLE", "AUTRES"),
    BONDOUKOU("Bondoukou", "VILLE", "AUTRES"),
    ODIENNE("Odienn?", "VILLE", "AUTRES"),
    SEGUELA("S?gu?la", "VILLE", "AUTRES"),
    DIVO("Divo", "VILLE", "AUTRES"),
    SOUBRE("Soubr?", "VILLE", "AUTRES"),
    AGBOVILLE("Agboville", "VILLE", "AUTRES"),
    GRAND_BASSAM("Grand-Bassam", "VILLE", "AUTRES"),
    DABOU("Dabou", "VILLE", "AUTRES"),
    ADZOPE("Adzop?", "VILLE", "AUTRES"),
    ABOISSO("Aboisso", "VILLE", "AUTRES"),
    FERKESSEDOUGOU("Ferkess?dougou", "VILLE", "AUTRES"),
    TOUBA("Touba", "VILLE", "AUTRES"),
    BOUNA("Bouna", "VILLE", "AUTRES"),
    DUEKOUE("Du?kou?", "VILLE", "AUTRES"),
    SINFRA("Sinfra", "VILLE", "AUTRES"),
    ISSIA("Issia", "VILLE", "AUTRES"),
    BINGERVILLE("Bingerville", "COMMUNE", "ABIDJAN"),
    ANYAMA("Anyama", "COMMUNE", "ABIDJAN"),
    SONGON("Songon", "COMMUNE", "ABIDJAN"),
    JACQUEVILLE("Jacqueville", "VILLE", "AUTRES"),
    ASSINIE_MAFIA("Assinie-Mafia", "LOCALITE", "AUTRES"),
    ABOBO("Abobo", "COMMUNE", "ABIDJAN"),
    ADJAME("Adjam?", "COMMUNE", "ABIDJAN"),
    ATTECOUBE("Att?coub?", "COMMUNE", "ABIDJAN"),
    COCODY("Cocody", "COMMUNE", "ABIDJAN"),
    KOUMASSI("Koumassi", "COMMUNE", "ABIDJAN"),
    MARCORY("Marcory", "COMMUNE", "ABIDJAN"),
    PLATEAU("Plateau", "COMMUNE", "ABIDJAN"),
    PORT_BOUET("Port-Bou?t", "COMMUNE", "ABIDJAN"),
    TREICHVILLE("Treichville", "COMMUNE", "ABIDJAN"),
    YOPOUGON("Yopougon", "COMMUNE", "ABIDJAN");

    private final String libelle;
    private final String nature;
    private final String groupe;
    DestinationIvoirienne(String libelle, String nature, String groupe) {
        this.libelle = libelle; this.nature = nature; this.groupe = groupe;
    }
    public String getLibelle() { return libelle; }
    public record Option(String code, String libelle, String nature, String groupe) {}
    public static List<Option> options() {
        return Arrays.stream(values()).map(d -> new Option(d.name(), d.libelle, d.nature, d.groupe)).toList();
    }
}
