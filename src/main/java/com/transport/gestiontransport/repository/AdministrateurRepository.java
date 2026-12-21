package com.transport.gestiontransport.repository;

import com.transport.gestiontransport.entity.Administrateur;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AdministrateurRepository extends JpaRepository<Administrateur, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select a from Administrateur a where a.id = :id")
    Optional<Administrateur> findByIdForUpdate(@org.springframework.data.repository.query.Param("id") Long id);

    Optional<Administrateur> findByEmail(String email);
}
