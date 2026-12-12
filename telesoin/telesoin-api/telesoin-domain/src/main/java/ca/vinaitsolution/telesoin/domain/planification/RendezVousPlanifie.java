package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Un rendez-vous tel que le relevé des horaires le lit (critère 17.6; ADR-0230) : une occurrence d'intervention, son
 * jour et sa période, son statut, l'équipe qui en répond, l'usager visé, le service, le mode, le lieu et les
 * intervenants qui y sont affectés — sans ceux qu'on a remplacés.
 *
 * @param intervention la série dont l'occurrence fait partie
 * @param equipe       l'équipe qui répond de l'intervention, et son libellé
 * @param lieu         le lieu de l'intervention, tel que planifié (adresse, point de service, « au téléphone »)
 */
public record RendezVousPlanifie(UUID identifiant, UUID intervention, LocalDate jour, Instant debut, Instant fin,
                                 StatutAuReleve statut, Equipe equipe, Optional<IdentifiantUsager> usager,
                                 Prestation prestation, List<Affectation> affectations) {

    /** L'équipe qui répond du rendez-vous. */
    public record Equipe(IdentifiantEquipe identifiant, String libelle) {

        public Equipe {
            Objects.requireNonNull(identifiant, "identifiant");
            libelle = libelle == null ? "" : libelle;
        }
    }

    /** Ce qui est rendu : le service et son mode (valeurs de référentiel), et le lieu prévu. */
    public record Prestation(IdentifiantValeur service, IdentifiantValeur mode, String lieu) {

        public Prestation {
            Objects.requireNonNull(service, "service");
            Objects.requireNonNull(mode, "mode");
            lieu = lieu == null ? "" : lieu;
        }
    }

    /** Un intervenant affecté au rendez-vous, et le nom sous lequel il se présente; son nom peut être inconnu. */
    public record Affectation(String intervenant, Optional<String> nom) {

        public Affectation {
            Objects.requireNonNull(intervenant, "intervenant");
            nom = nom == null ? Optional.empty() : nom;
        }
    }

    public RendezVousPlanifie {
        if (identifiant == null || intervention == null || jour == null || debut == null || fin == null
                || statut == null || equipe == null || prestation == null) {
            throw new RegleMetierViolee("refus.domaine.planification.rendez-vous-releve-complet",
                    "Un rendez-vous relevé a son identifiant, sa série, son jour, sa période, son statut, son équipe "
                    + "et sa prestation.");
        }
        usager = usager == null ? Optional.empty() : usager;
        affectations = affectations == null ? List.of() : List.copyOf(affectations);
    }
}
