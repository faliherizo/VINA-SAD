package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Une occurrence d'intervention, vue par le suivi des interventions (critère 5.6 du Devis, ADR-0051) : ce que
 * la planification a prévu (ADR-0040) et où elle en est (ADR-0044). Une copie, livrée par le port
 * {@link InterventionsASuivre} — le suivi ne lit aucune table de la planification.
 *
 * @param mode         le mode d'intervention (référentiel « mode-d-intervention »)
 * @param service      le service planifié (référentiel « service-offert »)
 * @param deplacee     vrai si l'occurrence a été déplacée à une autre période
 * @param intervenants les participants actuels; aucun : personne n'est assigné
 */
public record InterventionASuivre(UUID occurrence, IdentifiantEquipe equipe, Optional<IdentifiantUsager> usager,
                                  IdentifiantValeur mode, IdentifiantValeur service, LocalDate jour,
                                  Intervalle periode, SituationALaPlanification situation, boolean deplacee,
                                  Set<String> intervenants) {

    public InterventionASuivre {
        if (occurrence == null || equipe == null || mode == null || service == null || jour == null
                || periode == null || situation == null) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.intervention-suivre-porte-son-occurrence-son",
                    "Une intervention à suivre porte son occurrence, son équipe, son mode, son "
                    + "service, son jour, sa période et sa situation à la planification.");
        }
        usager = usager == null ? Optional.empty() : usager;
        intervenants = intervenants == null ? Set.of() : Set.copyOf(intervenants);
    }

    public boolean estAssignee() {
        return !intervenants.isEmpty();
    }
}
