package com.example.cinimana.model;

import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrimaryKeyJoinColumn;
import lombok.Getter;
import lombok.Setter;
import java.util.HashSet;
import java.util.Set;

@Entity
@Getter
@Setter
@PrimaryKeyJoinColumn(name = "id")
public class Caissier extends Utilisateur {

    @Override
    public String toString() {
        return "Caissier{" +
                "id='" + getId() + '\'' +
                '}';
    }

    @OneToMany(mappedBy = "caissier")
    private Set<Reservation> reservationsValidees = new HashSet<>();
}