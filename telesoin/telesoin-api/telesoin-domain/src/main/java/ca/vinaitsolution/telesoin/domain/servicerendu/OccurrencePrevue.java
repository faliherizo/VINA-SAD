package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Ce que la planification a prévu pour une occurrence, tel que le lit le suivi des services rendus
 * (ADR-0043) : une copie, livrée par le port {@link OccurrencesPrevues} — le suivi ne lit aucune table de
 * la planification.
 *
 * @param service    le service planifié (référentiel « service-offert »)
 * @param duree      la durée prévue
 * @param demande    la demande de services d'où découle l'intervention, s'il y en a une
 * @param plan       le plan d'intervention d'où elle découle, s'il y en a un
 */
public record OccurrencePrevue(UUID identifiant, UUID intervention, IdentifiantEtablissement etablissement,
                               IdentifiantEquipe equipe, Optional<IdentifiantUsager> usager, LocalDate jour,
                               Intervalle periode, boolean annulee, Set<String> intervenants,
                               IdentifiantValeur service, String lieu, Duration duree, Optional<UUID> demande,
                               Optional<UUID> plan) {

    public OccurrencePrevue {
        if (identifiant == null || intervention == null || etablissement == null || equipe == null || jour == null
                || periode == null || service == null || duree == null) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.occurrence-prevue-son-intervention-son-equipe-sa",
                    "Une occurrence prévue a son intervention, son équipe, sa période et son "
                    + "service.");
        }
        usager = usager == null ? Optional.empty() : usager;
        intervenants = intervenants == null ? Set.of() : Set.copyOf(intervenants);
        demande = demande == null ? Optional.empty() : demande;
        plan = plan == null ? Optional.empty() : plan;
    }

    /** On ne confirme pas ce qui a été annulé à la planification : il n'y avait plus rien à rendre. */
    public void exigerActive() {
        if (annulee) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.occurrence-ete-annulee-planification-service",
                    "Cette occurrence a été annulée à la planification : il n'y a pas de service à "
                    + "confirmer.");
        }
    }
}
