package com.example.cinimana.service.commercial;

import com.example.cinimana.dto.commercial.request.SeanceRequestDTO;
import com.example.cinimana.dto.commercial.response.ReservationSimpleDTO;
import com.example.cinimana.dto.commercial.response.SeanceResponseDTO;
import com.example.cinimana.dto.commercial.response.SeanceStatsDTO;
import com.example.cinimana.exception.NotFoundException;
import com.example.cinimana.model.*;
import com.example.cinimana.repository.*;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Service pour la gestion des séances par les Commerciaux
 */
@Service
@RequiredArgsConstructor
public class CommercialSeanceService {

        private static final Logger logger = LoggerFactory.getLogger(CommercialSeanceService.class);

        private final SeanceRepository seanceRepository;
        private final FilmRepository filmRepository;
        private final SalleRepository salleRepository;
        private final CategorieRepository categorieRepository;
        private final ReservationRepository reservationRepository;
        private final HistoriqueSeanceRepository historiqueSeanceRepository;
        private final CommercialRepository commercialRepository;

        // ==================== CRUD OPERATIONS ====================

        /**
         * Créer une nouvelle séance
         */
        @Transactional
        public SeanceResponseDTO createSeance(SeanceRequestDTO dto) {
                logger.info("Création d'une nouvelle séance pour le film {} dans la salle {}", dto.filmId(),
                                dto.salleId());

                // Validation des entités liées
                Film film = filmRepository.findById(dto.filmId())
                                .orElseThrow(() -> new NotFoundException("Film non trouvé avec ID: " + dto.filmId()));

                Salle salle = salleRepository.findById(dto.salleId())
                                .orElseThrow(() -> new NotFoundException(
                                                "Salle non trouvée avec ID: " + dto.salleId()));

                Categorie categorie = categorieRepository.findById(dto.categorieId())
                                .orElseThrow(() -> new NotFoundException(
                                                "Catégorie non trouvée avec ID: " + dto.categorieId()));

                // VALIDATION CRITIQUE: Vérifier la disponibilité de la salle
                validateSalleAvailability(dto.salleId(), dto.dateHeure(), film.getDuree(), null);

                // Créer la séance
                Seance seance = new Seance();
                seance.setDateHeure(dto.dateHeure());
                // Prix is now derived from category
                // PlacesReservees is calculated
                seance.setFilm(film);
                seance.setSalle(salle);
                seance.setCategorie(categorie);
                seance.setLegacyPrixTicket(categorie.getPrixBase());

                Seance savedSeance = seanceRepository.save(seance);

                // Enregistrer dans l'historique
                logHistorique(savedSeance, TypeOperation.CREATION);

                logger.info("Séance créée avec succès: ID {}", savedSeance.getId());
                return mapToSeanceResponseDTO(savedSeance);
        }

        /**
         * Modifier une séance existante
         */
        @Transactional
        public SeanceResponseDTO updateSeance(Long id, SeanceRequestDTO dto) {
                logger.info("Modification de la séance {}", id);

                Seance seance = seanceRepository.findById(id)
                                .orElseThrow(() -> new NotFoundException("Séance non trouvée avec ID: " + id));

                // VALIDATION CRITIQUE: Vérifier qu'il n'y a pas de réservations validées
                validateNoValidatedReservations(id);

                // Validation des entités liées
                Film film = filmRepository.findById(dto.filmId())
                                .orElseThrow(() -> new NotFoundException("Film non trouvé avec ID: " + dto.filmId()));

                Salle salle = salleRepository.findById(dto.salleId())
                                .orElseThrow(() -> new NotFoundException(
                                                "Salle non trouvée avec ID: " + dto.salleId()));

                Categorie categorie = categorieRepository.findById(dto.categorieId())
                                .orElseThrow(() -> new NotFoundException(
                                                "Catégorie non trouvée avec ID: " + dto.categorieId()));

                // VALIDATION CRITIQUE: Vérifier la disponibilité de la salle (sauf pour la
                // séance actuelle)
                validateSalleAvailability(dto.salleId(), dto.dateHeure(), film.getDuree(), id);

                // Mettre à jour les champs
                seance.setDateHeure(dto.dateHeure());
                // Prix derived
                seance.setFilm(film);
                seance.setSalle(salle);
                seance.setCategorie(categorie);
                seance.setLegacyPrixTicket(categorie.getPrixBase());

                Seance updatedSeance = seanceRepository.save(seance);

                // Enregistrer dans l'historique
                logHistorique(updatedSeance, TypeOperation.MODIFICATION);

                logger.info("Séance modifiée avec succès: ID {}", id);
                return mapToSeanceResponseDTO(updatedSeance);
        }

        /**
         * Consulter une séance par ID
         */
        public SeanceResponseDTO getSeanceById(Long id) {
                Seance seance = seanceRepository.findById(id)
                                .orElseThrow(() -> new NotFoundException("Séance non trouvée avec ID: " + id));
                return mapToSeanceResponseDTO(seance);
        }

        /**
         * Lister les séances avec filtres optionnels
         */
        /**
         * Lister les séances avec filtres optionnels
         */
        public List<SeanceResponseDTO> getSeances(String filmId, String salleId,
                        LocalDateTime dateDebut, LocalDateTime dateFin) {

                List<Seance> seances;

                // 1. Optimisation: Filtrer par date en DB si possible
                if (dateDebut != null && dateFin != null) {
                        seances = seanceRepository.findByDateHeureBetween(dateDebut, dateFin);
                } else if (dateDebut != null) {
                        seances = seanceRepository.findSeancesDisponibles(dateDebut);
                } else {
                        seances = seanceRepository.findAll();
                }

                // 2. Filtrer en mémoire pour le reste (Film, Salle)
                return seances.stream()
                                .filter(s -> (filmId == null || filmId.isEmpty()) || s.getFilm().getId().equals(filmId))
                                .filter(s -> (salleId == null || salleId.isEmpty())
                                                || s.getSalle().getId().equals(salleId))
                                .map(this::mapToSeanceResponseDTO)
                                .collect(Collectors.toList());
        }

        // ==================== RESERVATIONS ====================

        /**
         * Consulter les réservations d'une séance
         */
        public List<ReservationSimpleDTO> getReservationsBySeance(Long seanceId) {
                Seance seance = seanceRepository.findById(seanceId)
                                .orElseThrow(() -> new NotFoundException("Séance non trouvée avec ID: " + seanceId));

                return reservationRepository.findBySeance(seance).stream()
                                .map(this::mapToReservationSimpleDTO)
                                .collect(Collectors.toList());
        }

        /**
         * Lister toutes les réservations (pour le mode Read-Only global)
         */
        public List<ReservationSimpleDTO> getAllReservations() {
                // In a real app, you might want pagination here.
                return reservationRepository.findAll().stream()
                                .sorted(java.util.Comparator.comparing(Reservation::getDateReservation).reversed())
                                .map(this::mapToReservationSimpleDTO)
                                .collect(Collectors.toList());
        }

        /**
         * Obtenir les statistiques d'une séance
         */
        public SeanceStatsDTO getSeanceStats(Long seanceId) {
                Seance seance = seanceRepository.findById(seanceId)
                                .orElseThrow(() -> new NotFoundException("Séance non trouvée avec ID: " + seanceId));

                List<Reservation> reservations = reservationRepository.findBySeance(seance);

                int nombreReservations = reservations.size();

                int totalPlacesReservees = seance.getSalle().getCapacite() - seance.getPlacesDisponibles();
                int placesDisponibles = seance.getPlacesDisponibles();
                int capaciteTotale = seance.getSalle().getCapacite();

                double tauxRemplissage = capaciteTotale > 0
                                ? (double) totalPlacesReservees / capaciteTotale * 100
                                : 0.0;

                long nombreReservationsEnAttente = reservations.stream()
                                .filter(r -> r.getStatut() == StatutReservation.EN_ATTENTE)
                                .count();

                long nombreReservationsValidees = reservations.stream()
                                .filter(r -> r.getStatut() == StatutReservation.VALIDEE)
                                .count();

                long nombreReservationsAnnulees = reservations.stream()
                                .filter(r -> r.getStatut() == StatutReservation.ANNULEE)
                                .count();

                double revenuTotal = reservations.stream()
                                .filter(r -> r.getStatut() == StatutReservation.VALIDEE)
                                .mapToDouble(Reservation::getMontantTotal)
                                .sum();

                return new SeanceStatsDTO(
                                seanceId,
                                nombreReservations,
                                totalPlacesReservees,
                                tauxRemplissage,
                                revenuTotal,
                                (int) nombreReservationsEnAttente,
                                (int) nombreReservationsValidees,
                                (int) nombreReservationsAnnulees,
                                placesDisponibles,
                                capaciteTotale);
        }

        // ==================== VALIDATIONS ====================

        /**
         * VALIDATION CRITIQUE: Vérifier qu'une salle est disponible à l'heure donnée
         * Prend en compte la durée du film pour détecter les chevauchements
         */
        private void validateSalleAvailability(String salleId, LocalDateTime dateHeure,
                        int dureeFilm, Long excludeSeanceId) {
                LocalDateTime finSeance = dateHeure.plusMinutes(dureeFilm);

                // Récupérer la salle pour utiliser la méthode
                // findSeancesBySalleAndDateHeureBetween
                Salle salle = salleRepository.findById(salleId)
                                .orElseThrow(() -> new NotFoundException("Salle non trouvée: " + salleId));

                List<Seance> seancesExistantes = seanceRepository.findSeancesBySalleAndDateHeureBetween(
                                salle.getId(), // Salle ID is String in the model
                                dateHeure.minusHours(5), // Marge de sécurité pour détecter les conflits
                                dateHeure.plusHours(5));

                for (Seance s : seancesExistantes) {
                        // Exclure la séance actuelle si modification
                        if (excludeSeanceId != null && s.getId().equals(excludeSeanceId)) {
                                continue;
                        }

                        LocalDateTime finSeanceExistante = s.getDateHeure().plusMinutes(s.getFilm().getDuree());

                        // Vérifier chevauchement
                        boolean chevauchement = (dateHeure.isBefore(finSeanceExistante)
                                        && finSeance.isAfter(s.getDateHeure()));

                        if (chevauchement) {
                                throw new RuntimeException(
                                                String.format("La salle %s est déjà occupée de %s à %s (séance ID: %d)",
                                                                salle.getNom(), s.getDateHeure(), finSeanceExistante,
                                                                s.getId()));
                        }
                }
        }

        /**
         * VALIDATION CRITIQUE: Vérifier qu'il n'y a pas de réservations validées
         */
        private void validateNoValidatedReservations(Long seanceId) {
                Long countValidated = reservationRepository.countReservationsValideesForSeance(seanceId);
                if (countValidated != null && countValidated > 0) {
                        throw new RuntimeException(
                                        String.format("Impossible de modifier la séance: %d réservation(s) validée(s) existe(nt)",
                                                        countValidated));
                }
        }

        // ==================== HISTORIQUE ====================

        /**
         * HISTORIQUE AUTOMATIQUE: Enregistrer chaque opération dans l'historique
         */
        private void logHistorique(Seance seance, TypeOperation operation) {
                try {
                        // Récupérer le Commercial authentifié
                        String email = SecurityContextHolder.getContext().getAuthentication().getName();
                        Commercial commercial = commercialRepository.findByEmail(email)
                                        .orElseThrow(() -> new RuntimeException("Commercial non trouvé: " + email));

                        HistoriqueSeance historique = new HistoriqueSeance();
                        historique.setSeance(seance);
                        historique.setCommercial(commercial);
                        historique.setOperation(operation);
                        historique.setDateOperation(LocalDateTime.now());

                        historiqueSeanceRepository.save(historique);
                        logger.info("Historique enregistré: {} - Séance {} par Commercial {}",
                                        operation, seance.getId(), commercial.getId());
                } catch (Exception e) {
                        logger.error("Erreur lors de l'enregistrement de l'historique: {}", e.getMessage());
                        // Ne pas faire échouer l'opération pour un problème d'historique
                }
        }

        /**
         * Consulter l'historique du Commercial connecté
         */
        public List<com.example.cinimana.dto.commercial.response.HistoriqueSeanceDTO> getMyHistory() {
                String email = SecurityContextHolder.getContext().getAuthentication().getName();
                Commercial commercial = commercialRepository.findByEmail(email)
                                .orElseThrow(() -> new RuntimeException("Commercial non trouvé: " + email));

                return historiqueSeanceRepository.findByCommercialIdOrderByDateOperationDesc(commercial.getId())
                                .stream()
                                .map(h -> new com.example.cinimana.dto.commercial.response.HistoriqueSeanceDTO(
                                                h.getId(),
                                                h.getOperation(),
                                                h.getDateOperation(),
                                                h.getSeance().getId(),
                                                h.getSeance().getFilm().getTitre(),
                                                h.getSeance().getSalle().getNom()))
                                .collect(Collectors.toList());
        }

        // ==================== MAPPING ====================

        public SeanceResponseDTO toggleSeanceStatus(Long id) {
                Seance seance = seanceRepository.findById(id)
                                .orElseThrow(() -> new NotFoundException("Séance non trouvée avec ID: " + id));

                // Toggle status
                seance.setActif(!seance.isActif());
                Seance updatedSeance = seanceRepository.save(seance);

                // Log history
                logHistorique(updatedSeance, TypeOperation.MODIFICATION);

                return mapToSeanceResponseDTO(updatedSeance);
        }

        // ==================== MAPPING ====================

        private SeanceResponseDTO mapToSeanceResponseDTO(Seance seance) {
                int placesReservees = 0;
                if (seance.getSalle() != null) {
                        placesReservees = seance.getSalle().getCapacite() - seance.getPlacesDisponibles();
                }
                return new SeanceResponseDTO(
                                seance.getId(),
                                seance.getDateHeure(),
                                seance.getPrixTicket(),
                                placesReservees,
                                seance.getPlacesDisponibles(),
                                seance.getFilm().getTitre(),
                                seance.getFilm().getGenre(),
                                seance.getFilm().getId(),
                                seance.getSalle().getNom(),
                                seance.getSalle().getId(),
                                seance.getSalle().getCapacite(),
                                seance.getCategorie().getNom(),
                                seance.getCategorie().getId(),
                                seance.getCreatedAt(),
                                seance.getUpdatedAt(),
                                seance.isActif()); // Changed isActive() to isActif()
        }

        private ReservationSimpleDTO mapToReservationSimpleDTO(Reservation reservation) {
                return new ReservationSimpleDTO(
                                reservation.getId(),
                                reservation.getNombrePlace(),
                                reservation.getDateReservation(),
                                reservation.getStatut(),
                                reservation.getMontantTotal(),
                                reservation.getTicketPdfUrl(),
                                reservation.getDateValidation(),
                                reservation.getClient().getId(),
                                reservation.getClient().getNom(),
                                reservation.getClient().getPrenom(),
                                reservation.getClient().getEmail(),
                                reservation.getSeance().getId(),
                                reservation.getSeance().getDateHeure(),
                                reservation.getSeance().getFilm().getTitre());
        }
        // ==================== STATISTIQUES DASHBOARD ====================

        /**
         * Obtenir les statistiques globales pour le dashboard (Optimisé)
         */
        @Transactional(readOnly = true)
        public com.example.cinimana.dto.commercial.response.DashboardStatsDTO getDashboardStats(
                        java.time.LocalDate debut, java.time.LocalDate fin) {

                LocalDateTime dateDebut = debut.atStartOfDay();
                LocalDateTime dateFin = fin.atTime(23, 59, 59);

                // 1. Bulk Fetch: Tout récupérer en 2 requêtes principales
                List<Seance> seancesPeriode = seanceRepository.findByDateHeureBetween(dateDebut, dateFin);
                List<Reservation> reservationsPeriode = reservationRepository.findReservationsBetweenDates(dateDebut,
                                dateFin);

                // 2. Calculs globaux
                long totalSeances = seanceRepository.countByActifTrue();
                long totalReservations = reservationRepository.countByStatutNot(StatutReservation.ANNULEE);

                double revenuTotal = reservationsPeriode.stream()
                                .filter(r -> r.getStatut() == StatutReservation.VALIDEE)
                                .mapToDouble(Reservation::getMontantTotal)
                                .sum();

                // Taux de remplissage global (Basé sur les séances de la période qui ont eu
                // lieu
                // ou sont en cours)
                // On ne compte que les places des séances de la période
                long totalCapacite = seancesPeriode.stream()
                                .mapToLong(s -> s.getSalle() != null ? s.getSalle().getCapacite() : 0)
                                .sum();

                long totalSiegesReserves = reservationsPeriode.stream()
                                .filter(r -> r.getStatut() != StatutReservation.ANNULEE)
                                .mapToLong(r -> r.getSieges() != null ? r.getSieges().size() : 0) // Supposant
                                                                                                  // getSieges() existe
                                .sum();
                // Fallback si getSieges().size() n'est pas fiable, utiliser nombrePlace
                if (totalSiegesReserves == 0 && totalReservations > 0) {
                        totalSiegesReserves = reservationsPeriode.stream()
                                        .filter(r -> r.getStatut() != StatutReservation.ANNULEE)
                                        .mapToLong(Reservation::getNombrePlace)
                                        .sum();
                }

                double tauxRemplissageGlobal = totalCapacite > 0 ? (double) totalSiegesReserves / totalCapacite * 100
                                : 0.0;

                // 3. Agrégation par jour (En mémoire)
                List<com.example.cinimana.dto.commercial.response.DailyStatsDTO> statsParJour = new java.util.ArrayList<>();
                java.time.LocalDate currentDate = debut;

                while (!currentDate.isAfter(fin)) {
                        final java.time.LocalDate thisDay = currentDate;

                        // Séances du jour
                        long dailySeancesCount = seancesPeriode.stream()
                                        .filter(s -> s.getDateHeure().toLocalDate().equals(thisDay))
                                        .count();

                        // Réservations du jour (basé sur dateReservation)
                        List<Reservation> dailyRes = reservationsPeriode.stream()
                                        .filter(r -> r.getDateReservation().toLocalDate().equals(thisDay))
                                        .toList();

                        int dailyReservationsCount = (int) dailyRes.stream()
                                        .filter(r -> r.getStatut() != StatutReservation.ANNULEE)
                                        .count();

                        double dailyRevenu = dailyRes.stream()
                                        .filter(r -> r.getStatut() == StatutReservation.VALIDEE)
                                        .mapToDouble(Reservation::getMontantTotal)
                                        .sum();

                        statsParJour.add(new com.example.cinimana.dto.commercial.response.DailyStatsDTO(
                                        thisDay, (int) dailySeancesCount, dailyReservationsCount, dailyRevenu));

                        currentDate = currentDate.plusDays(1);
                }

                // 4. Quick Lists (Limitées, requêtes légères)
                List<Seance> nextSeances = seanceRepository.findSeancesDisponibles(LocalDateTime.now()).stream()
                                .limit(5)
                                .collect(Collectors.toList());

                List<Reservation> lastReservations = reservationRepository.findTop5ByOrderByDateReservationDesc();

                List<SeanceResponseDTO> upcomingSeances = nextSeances.stream()
                                .map(this::mapToSeanceResponseDTO)
                                .collect(Collectors.toList());

                List<ReservationSimpleDTO> recentReservations = lastReservations.stream()
                                .map(this::mapToReservationSimpleDTO)
                                .collect(Collectors.toList());

                return new com.example.cinimana.dto.commercial.response.DashboardStatsDTO(
                                totalSeances,
                                totalReservations,
                                revenuTotal,
                                tauxRemplissageGlobal,
                                statsParJour,
                                upcomingSeances,
                                recentReservations);
        }

        // ==================== DEPENDENCIES (Films, Salles, Categories)
        // ====================

        public List<com.example.cinimana.dto.response.FilmResponseDTO> getActiveFilms() {
                return filmRepository.findAll().stream()
                                .map(f -> new com.example.cinimana.dto.response.FilmResponseDTO(
                                                f.getId(),
                                                f.getTitre(),
                                                f.getDescription(),
                                                f.getDuree(),
                                                f.getGenre(),
                                                f.getDateSortie(),
                                                f.getAfficheUrl(),
                                                f.getTrailerUrl(),
                                                f.isActif()))
                                .collect(Collectors.toList());
        }

        public List<com.example.cinimana.dto.response.SalleResponseDTO> getActiveSalles() {
                return salleRepository.findAll().stream()
                                .map(s -> new com.example.cinimana.dto.response.SalleResponseDTO(
                                                s.getId(),
                                                s.getNom(),
                                                s.getCapacite(),
                                                s.getType(),
                                                s.isActif()))
                                .collect(Collectors.toList());
        }

        public List<com.example.cinimana.dto.commercial.response.CategorieSimpleDTO> getAllCategories() {
                return categorieRepository.findAll().stream()
                                .map(c -> new com.example.cinimana.dto.commercial.response.CategorieSimpleDTO(
                                                c.getId(),
                                                c.getNom(),
                                                c.getDescription(),
                                                c.getPrixBase()))
                                .collect(Collectors.toList());
        }
}
