package com.transport.gestiontransport.repository;

import com.transport.gestiontransport.entity.Reservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Collection;
import com.transport.gestiontransport.entity.enums.StatutReservation;

@Repository
public interface ReservationRepository extends JpaRepository<Reservation, Long> {
    long countByTrajetIdAndStatutIn(Long trajetId, Collection<StatutReservation> statuts);

    boolean existsByTrajetId(Long trajetId);

    List<Reservation> findByTrajetId(Long trajetId);
    List<Reservation> findByVoyageurId(Long voyageurId);
    boolean existsByTrajetIdAndVoyageurId(Long trajetId, Long voyageurId);
    List<Reservation> findByTrajetIdAndVoyageurIdAndStatutIn(Long trajetId, Long voyageurId, Collection<StatutReservation> statuts);
    boolean existsByTrajetIdAndVoyageurIdAndStatutIn(Long trajetId, Long voyageurId, Collection<StatutReservation> statuts);
    List<Reservation> findByStatutOrderByTrajetIdAscIdAsc(StatutReservation statut);

    @org.springframework.data.jpa.repository.Query("""
        select new com.transport.gestiontransport.dto.response.StatistiquesResponse(
            count(r), count(case when r.statut = EN_ATTENTE then 1 end),
            coalesce(sum(case when p.statut = PAYE then p.montant else 0 end), 0))
        from Reservation r
        left join r.paiement p
        left join r.trajet.vehicule v
        where :global = true or v.agence.id = :agenceId
        """)
    com.transport.gestiontransport.dto.response.StatistiquesResponse statistiques(boolean global, Long agenceId);
}
