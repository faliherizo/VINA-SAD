package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.util.Set;

/**
 * Ce qu'une intervention planifiée exige, quelle que soit l'occurrence (critère 5.2, ADR-0040) : le
 * service rendu (référentiel « service-offert » de l'organisation), son mode et sa priorité, le lieu, la
 * durée, la fenêtre horaire et les compétences requises de qui la fera.
 *
 * <p>Le lieu est un texte : une adresse de domicile, un point de service, « au téléphone ». Il n'est pas
 * géocodé ici; les routes (lot H) le feront.
 */
public record Caracteristiques(IdentifiantValeur service, IdentifiantValeur mode, IdentifiantValeur priorite,
                               String lieu, Duration duree, FenetreHoraire fenetre,
                               Set<IdentifiantValeur> competencesRequises) {

    static final int LIEU_MAXIMAL = 300;
    static final Duration DUREE_MINIMALE = Duration.ofMinutes(5);

    public Caracteristiques {
        if (service == null || mode == null || priorite == null) {
            throw new RegleMetierViolee("refus.domaine.planification.intervention-nomme-son-service-son-mode-sa",
                    "Une intervention nomme son service, son mode et sa priorité.");
        }
        if (lieu == null || lieu.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.planification.intervention-lieu-adresse-point-service",
                    "Une intervention a un lieu : une adresse, un point de service, « au "
                    + "téléphone ».");
        }
        lieu = lieu.strip();
        if (lieu.length() > LIEU_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.planification.lieu-tient-caracteres",
                    "Le lieu tient en {{lieuMaximal}} caractères.",
                    ParametreDeRefus.texte("lieuMaximal", String.valueOf(LIEU_MAXIMAL)));
        }
        if (fenetre == null || duree == null || duree.compareTo(DUREE_MINIMALE) < 0) {
            throw new RegleMetierViolee("refus.domaine.planification.intervention-fenetre-horaire-dure-moins-cinq",
                    "Une intervention a une fenêtre horaire et dure au moins cinq minutes.");
        }
        if (!fenetre.admet(duree)) {
            throw new RegleMetierViolee("refus.domaine.planification.duree-intervention-depasse-sa-fenetre-horaire",
                    "La durée de l'intervention dépasse sa fenêtre horaire.");
        }
        competencesRequises = competencesRequises == null ? Set.of() : Set.copyOf(competencesRequises);
    }
}
