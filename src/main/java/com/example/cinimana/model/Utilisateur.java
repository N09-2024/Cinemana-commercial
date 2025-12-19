package com.example.cinimana.model;

import com.example.cinimana.config.IdGenerationListener;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Inheritance(strategy = InheritanceType.JOINED)
@DiscriminatorColumn(name = "role_type", discriminatorType = DiscriminatorType.STRING)
@EntityListeners(IdGenerationListener.class)
public class Utilisateur extends BaseEntity {

    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o == null || getClass() != o.getClass())
            return false;
        Utilisateur that = (Utilisateur) o;
        return id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "Utilisateur{" +
                "id='" + id + '\'' +
                ", email='" + email + '\'' +
                ", role=" + role +
                '}';
    }

    @Id
    @Column(length = 10, nullable = false, unique = true)
    private String id;

    @Column(unique = true)
    private String cin;

    private LocalDate dateNaissance;

    private LocalDate dateEmbauche;

    @Column(nullable = false)
    private String nom;

    @Column(nullable = false)
    private String prenom;

    @Column(unique = true, nullable = false)
    private String email;

    @Column(nullable = false)
    private String motDePasse;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;
    @Column(nullable = false)
    private boolean premiereConnexion = true;

    @Column(nullable = false)
    private boolean actif = true;

    @OneToMany(mappedBy = "utilisateur", cascade = CascadeType.ALL)
    private Set<HistoriqueUtilisateur> historiques = new HashSet<>();

}