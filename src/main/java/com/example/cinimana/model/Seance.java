package com.example.cinimana.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@AllArgsConstructor
public class Seance extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDateTime dateHeure;

    @Column(nullable = false)
    private boolean actif = true;

    // CHAMPS LEGACY (Requis par la BDD pour les contraintes NOT NULL)
    @Column(name = "active", nullable = false)
    private boolean legacyActive = true;

    @Column(name = "prix_ticket", nullable = false)
    private double legacyPrixTicket = 0.0;

    @Column(name = "places_reservees", nullable = false)
    private int placesReservees = 0;

    // placesReservees retiré : calculé dynamiquement depuis les réservations
    // private int placesReservees = 0;

    @ManyToOne
    @JoinColumn(name = "film_id", nullable = false)
    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    private Film film;

    @ManyToOne
    @JoinColumn(name = "salle_id", nullable = false)
    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    private Salle salle;

    @ManyToOne
    @JoinColumn(name = "categorie_id", nullable = false)
    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    private Categorie categorie;

    @OneToMany(mappedBy = "seance", cascade = CascadeType.ALL)
    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    private Set<Reservation> reservations = new HashSet<>();

    @OneToMany(mappedBy = "seance", cascade = CascadeType.ALL)
    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    private Set<HistoriqueSeance> historiques = new HashSet<>();

    /**
     * Récupère le prix du ticket depuis la catégorie associée
     */
    @Transient
    public double getPrixTicket() {
        return categorie != null ? categorie.getPrixBase() : 0.0;
    }

    /**
     * Calcule les places disponibles en comptant les sièges réservés
     */
    @Transient
    public int getPlacesDisponibles() {
        if (salle == null)
            return 0;

        // Compter les sièges réservés (hors réservations annulées)
        long siegesReserves = reservations.stream()
                .filter(r -> r.getStatut() != StatutReservation.ANNULEE)
                .mapToLong(r -> r.getSieges() != null ? r.getSieges().size() : 0)
                .sum();

        return salle.getCapacite() - (int) siegesReserves;
    }
}