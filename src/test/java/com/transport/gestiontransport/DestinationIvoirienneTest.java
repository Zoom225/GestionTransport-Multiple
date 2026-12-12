package com.transport.gestiontransport;
import com.transport.gestiontransport.entity.enums.DestinationIvoirienne;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class DestinationIvoirienneTest {
 @Test void catalogueStableEtAccentue() {
  assertEquals(40, DestinationIvoirienne.values().length);
  assertEquals("Bouaké", DestinationIvoirienne.BOUAKE.getLibelle());
  assertEquals(40, DestinationIvoirienne.options().stream().map(DestinationIvoirienne.Option::code).distinct().count());
  assertTrue(DestinationIvoirienne.options().stream().anyMatch(o -> o.code().equals("COCODY") && o.nature().equals("COMMUNE") && o.groupe().equals("ABIDJAN")));
 }
 @Test void anciennesDestinationsRefusees() {
  for (String code : new String[]{"BRUXELLES", "NAMUR", "MONS", "LIEGE", "ANVERS"})
   assertThrows(IllegalArgumentException.class, () -> DestinationIvoirienne.valueOf(code));
 }
}
