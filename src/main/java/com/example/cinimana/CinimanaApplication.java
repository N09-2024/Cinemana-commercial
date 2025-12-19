package com.example.cinimana;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.example.cinimana.model.Admin;
import com.example.cinimana.model.Commercial;
import com.example.cinimana.model.Role;
import com.example.cinimana.repository.AdminRepository;
import com.example.cinimana.repository.CommercialRepository;

@SpringBootApplication
@EnableScheduling
public class CinimanaApplication {

    public static void main(String[] args) {
        SpringApplication.run(CinimanaApplication.class, args);
    }

    @Bean
    CommandLineRunner initData(
            AdminRepository adminRepository,
            CommercialRepository commercialRepository,
            PasswordEncoder passwordEncoder) {

        return args -> {

            // --- Admin ---
            Admin admin = adminRepository.findByEmail("admin@cinimana.com").orElse(new Admin());
            admin.setNom("Super");
            admin.setPrenom("Admin");
            admin.setEmail("admin@cinimana.com");
            admin.setMotDePasse(passwordEncoder.encode("admin123"));
            admin.setRole(Role.ADMIN);
            adminRepository.save(admin);
            System.out.println(" Admin mis à jour → email: admin@cinimana.com / mdp: admin123");

            // --- Commercial ---
            Commercial commercial = commercialRepository.findByEmail("nouha@cinimana.com").orElse(new Commercial());
            commercial.setNom("Nouha");
            commercial.setPrenom("Nouha");
            commercial.setEmail("nouha@cinimana.com");
            commercial.setMotDePasse(passwordEncoder.encode("password123"));
            commercial.setRole(Role.COMMERCIAL);
            commercial.setCin("AB1");
            commercial.setDateEmbauche(java.time.LocalDate.of(2024, 1, 15));
            commercial.setDateNaissance(java.time.LocalDate.of(1995, 8, 24));
            commercial.setActif(true);
            commercial.setPremiereConnexion(false);
            commercialRepository.save(commercial);
            System.out.println(" Commercial mis à jour → email: nouha@cinimana.com / mdp: password123");

        };
    }
}
