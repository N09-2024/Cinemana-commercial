package com.example.cinimana.service;

import com.example.cinimana.model.Seance;
import com.example.cinimana.repository.SeanceRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Service pour les tâches planifiées automatiques
 */
@Service
@RequiredArgsConstructor
public class ScheduledTasksService {

    private static final Logger logger = LoggerFactory.getLogger(ScheduledTasksService.class);
    private final SeanceRepository seanceRepository;

    /**
     * Désactive automatiquement les séances passées
     * S'exécute toutes les heures
     */
    @Scheduled(fixedRate = 3600000) // 3600000 ms = 1 heure
    @Transactional
    public void deactivatePastSeances() {
        logger.info("🕐 Exécution de la tâche planifiée: Désactivation des séances passées");

        try {
            LocalDateTime now = LocalDateTime.now();

            // Récupérer toutes les séances actives
            List<Seance> activeSeances = seanceRepository.findByActifTrue();

            int deactivatedCount = 0;

            for (Seance seance : activeSeances) {
                // Calculer l'heure de fin de la séance (début + durée du film)
                LocalDateTime endTime = seance.getDateHeure().plusMinutes(seance.getFilm().getDuree());

                // Si la séance est terminée, la désactiver
                if (endTime.isBefore(now)) {
                    seance.setActif(false);
                    seanceRepository.save(seance);
                    deactivatedCount++;

                    logger.info("✅ Séance {} désactivée (Film: {}, Fin: {})",
                            seance.getId(),
                            seance.getFilm().getTitre(),
                            endTime);
                }
            }

            if (deactivatedCount > 0) {
                logger.info("📊 Total de séances désactivées: {}", deactivatedCount);
            } else {
                logger.info("✔️ Aucune séance à désactiver");
            }

        } catch (Exception e) {
            logger.error("❌ Erreur lors de la désactivation des séances passées: {}", e.getMessage(), e);
        }
    }
}
