package com.transport.gestiontransport.repository;

import com.transport.gestiontransport.entity.ChauffeurAgence;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import java.util.List;

public interface ChauffeurAgenceRepository extends JpaRepository<ChauffeurAgence, String> {
    // Même ordre de verrouillage pour toutes les créations concurrentes de l’agence.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ChauffeurAgence c where c.agence.id = :agenceId and c.actif = true order by c.code")
    List<ChauffeurAgence> verrouillerEquipe(Long agenceId);
}
