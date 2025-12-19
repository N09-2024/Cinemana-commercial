package com.example.cinimana.repository;

import com.example.cinimana.model.Commercial;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface CommercialRepository extends JpaRepository<Commercial, String> {
    Optional<Commercial> findByEmail(String email);

    Optional<Commercial> findByPrenom(String prenom);

    // commercial
    Optional<Commercial> findByCin(String cin);
}