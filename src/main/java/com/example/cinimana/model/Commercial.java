package com.example.cinimana.model;

import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrimaryKeyJoinColumn;
import lombok.Getter;
import lombok.Setter;
import java.util.HashSet;
import java.util.Set;
import jakarta.persistence.CascadeType;

@Entity
@Getter
@Setter
@PrimaryKeyJoinColumn(name = "id")
public class Commercial extends Utilisateur {

    @Override
    public String toString() {
        return "Commercial{" +
                "id='" + getId() + '\'' +
                '}';
    }

    @OneToMany(mappedBy = "commercial", cascade = CascadeType.ALL)
    private Set<HistoriqueSeance> historiquesSeances = new HashSet<>();
}