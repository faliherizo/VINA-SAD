package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.horaire.Annulation;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Une occurrence d'une intervention planifiée (critères 5.2, 5.3 et 5.8, ADR-0040) : un jour, une période
 * en instants, et ses participants — un seul pour une visite, plusieurs pour une intervention conjointe ou
 * une rencontre interprofessionnelle.
 *
 * <p>C'est l'exception sur une occurrence : elle se déplace, ou s'annule avec un motif, sans toucher au
 * reste de la série. Une occurrence annulée reste à l'agenda, barrée, pour qu'on voie ce qui n'a pas eu
 * lieu; elle ne reçoit plus personne et ne se déplace plus.
 */
public record OccurrenceDIntervention(UUID identifiant, UUID intervention, IdentifiantEtablissement etablissement,
                                      IdentifiantEquipe equipe, Optional<IdentifiantUsager> usager, LocalDate jour,
                                      Intervalle periode, boolean deplacee, Annulation annulation,
                                      List<Participant> participants) {

    public OccurrenceDIntervention {
        if (identifiant == null || intervention == null || etablissement == null || equipe == null || jour == null
                || periode == null) {
            throw new RegleMetierViolee("Une occurrence appartient à une intervention, un jour et une période.");
        }
        usager = usager == null ? Optional.empty() : usager;
        participants = participants == null ? List.of() : List.copyOf(participants);
    }

    /** La première forme d'une occurrence : prévue, sans participant. */
    static OccurrenceDIntervention prevoir(UUID identifiant, InterventionPlanifiee intervention, LocalDate jour,
                                           Intervalle periode) {
        return new OccurrenceDIntervention(identifiant, intervention.identifiant(), intervention.etablissement(),
                intervention.equipe(), intervention.usager(), jour, periode, false, null, List.of());
    }

    public boolean estActive() {
        return annulation == null;
    }

    public Optional<Annulation> annulationEventuelle() {
        return Optional.ofNullable(annulation);
    }

    public Set<String> intervenants() {
        return participants.stream().map(Participant::intervenant).collect(Collectors.toUnmodifiableSet());
    }

    /** La même occurrence, annulée avec son motif; une seule fois. */
    public OccurrenceDIntervention annuler(Annulation motivee) {
        exigerActive();
        return new OccurrenceDIntervention(identifiant, intervention, etablissement, equipe, usager, jour, periode,
                deplacee, motivee, participants);
    }

    /**
     * La même occurrence à une autre période, au jour où celle-ci commence au fuseau de l'établissement. On
     * ne déplace pas une occurrence dans le passé : elle constaterait alors un fait, qui relève de la note
     * d'intervention.
     */
    public OccurrenceDIntervention deplacer(Intervalle nouvelle, ZoneId fuseau, Instant maintenant) {
        exigerActive();
        if (nouvelle.debut().isBefore(maintenant)) {
            throw new RegleMetierViolee("On ne déplace pas une occurrence dans le passé.");
        }
        return new OccurrenceDIntervention(identifiant, intervention, etablissement, equipe, usager,
                LocalDate.ofInstant(nouvelle.debut(), fuseau), nouvelle, true, annulation, participants);
    }

    /** La même occurrence, avec ces participants de plus; chacun n'y figure qu'une fois. */
    public OccurrenceDIntervention accueillir(List<Participant> nouveaux) {
        exigerActive();
        List<Participant> tous = new ArrayList<>(participants);
        for (Participant participant : nouveaux) {
            if (tous.stream().anyMatch(present -> present.intervenant().equals(participant.intervenant()))) {
                throw new RegleMetierViolee(participant.intervenant() + " participe déjà à cette occurrence.");
            }
            tous.add(participant);
        }
        return new OccurrenceDIntervention(identifiant, intervention, etablissement, equipe, usager, jour, periode,
                deplacee, annulation, tous);
    }

    private void exigerActive() {
        if (!estActive()) {
            throw new RegleMetierViolee("Cette occurrence est annulée : elle ne change plus.");
        }
    }
}
