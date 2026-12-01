package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.horaire.Annulation;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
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
 *
 * <p><strong>Continuité</strong> (critères 2.7, 5.5 et 5.11, ADR-0044). Un participant se
 * <em>remplace</em> : il quitte la liste des participants, et son {@link Retrait} — remplaçant, motif,
 * auteur, instant — s'ajoute à ceux de l'occurrence. Une occurrence se <em>suspend</em> avec les services
 * de son usager, sans être annulée ni supprimée : elle garde sa place, ses participants, et reprend telle
 * quelle. Suspendue, elle ne reçoit plus personne, ne se déplace plus et n'occupe plus ses participants.
 *
 * @param participants les participants actuels, sans ceux qu'on a remplacés
 * @param suspension   la suspension des services qui la tient en attente, ou {@code null}
 * @param retraits     les participants remplacés, dans l'ordre où ils l'ont été
 */
public record OccurrenceDIntervention(UUID identifiant, UUID intervention, IdentifiantEtablissement etablissement,
                                      IdentifiantEquipe equipe, Optional<IdentifiantUsager> usager, LocalDate jour,
                                      Intervalle periode, boolean deplacee, Annulation annulation,
                                      List<Participant> participants, UUID suspension, List<Retrait> retraits) {

    public OccurrenceDIntervention {
        if (identifiant == null || intervention == null || etablissement == null || equipe == null || jour == null
                || periode == null) {
            throw new RegleMetierViolee("refus.domaine.planification.occurrence-appartient-intervention-jour-periode",
                    "Une occurrence appartient à une intervention, un jour et une période.");
        }
        usager = usager == null ? Optional.empty() : usager;
        participants = participants == null ? List.of() : List.copyOf(participants);
        retraits = retraits == null ? List.of() : List.copyOf(retraits);
    }

    /** Une occurrence sans suspension ni retrait : la forme qu'elle avait avant la continuité (ADR-0040). */
    public OccurrenceDIntervention(UUID identifiant, UUID intervention, IdentifiantEtablissement etablissement,
                                   IdentifiantEquipe equipe, Optional<IdentifiantUsager> usager, LocalDate jour,
                                   Intervalle periode, boolean deplacee, Annulation annulation,
                                   List<Participant> participants) {
        this(identifiant, intervention, etablissement, equipe, usager, jour, periode, deplacee, annulation,
                participants, null, List.of());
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

    public boolean estSuspendue() {
        return suspension != null;
    }

    /** Ni annulée ni suspendue : elle aura lieu, et occupe ses participants. */
    public boolean estPrevue() {
        return estActive() && !estSuspendue();
    }

    public Optional<Annulation> annulationEventuelle() {
        return Optional.ofNullable(annulation);
    }

    public Optional<UUID> suspensionEventuelle() {
        return Optional.ofNullable(suspension);
    }

    public Set<String> intervenants() {
        return participants.stream().map(Participant::intervenant).collect(Collectors.toUnmodifiableSet());
    }

    /** La même occurrence, annulée avec son motif; une seule fois. Suspendue, elle s'annule encore. */
    public OccurrenceDIntervention annuler(Annulation motivee) {
        exigerActive();
        return new OccurrenceDIntervention(identifiant, intervention, etablissement, equipe, usager, jour, periode,
                deplacee, motivee, participants, suspension, retraits);
    }

    /**
     * La même occurrence à une autre période, au jour où celle-ci commence au fuseau de l'établissement. On
     * ne déplace pas une occurrence dans le passé : elle constaterait alors un fait, qui relève de la note
     * d'intervention.
     */
    public OccurrenceDIntervention deplacer(Intervalle nouvelle, ZoneId fuseau, Instant maintenant) {
        exigerPrevue();
        if (nouvelle.debut().isBefore(maintenant)) {
            throw new RegleMetierViolee("refus.domaine.planification.deplace-occurrence-passe",
                    "On ne déplace pas une occurrence dans le passé.");
        }
        return new OccurrenceDIntervention(identifiant, intervention, etablissement, equipe, usager,
                LocalDate.ofInstant(nouvelle.debut(), fuseau), nouvelle, true, annulation, participants, suspension,
                retraits);
    }

    /** La même occurrence, avec ces participants de plus; chacun n'y figure qu'une fois. */
    public OccurrenceDIntervention accueillir(List<Participant> nouveaux) {
        exigerPrevue();
        List<Participant> tous = new ArrayList<>(participants);
        for (Participant participant : nouveaux) {
            exigerNouveau(tous, participant.intervenant());
            tous.add(participant);
        }
        return new OccurrenceDIntervention(identifiant, intervention, etablissement, equipe, usager, jour, periode,
                deplacee, annulation, tous, suspension, retraits);
    }

    /**
     * La même occurrence, où le remplaçant tient la place de l'intervenant retiré (critères 2.7 et 5.5). Le
     * remplaçant arrive avec son assignation — auteur, instant, avertissements acceptés —, contrôlée comme
     * toute autre (critère 5.3); le retrait garde le motif.
     */
    public OccurrenceDIntervention remplacer(Retrait retrait, Participant remplacant) {
        exigerPrevue();
        if (!remplacant.intervenant().equals(retrait.remplacant())) {
            throw new RegleMetierViolee("refus.domaine.planification.remplacant-assigne-celui-nomme-remplacement",
                    "Le remplaçant assigné est celui que nomme le remplacement.");
        }
        if (!intervenants().contains(retrait.intervenant())) {
            throw new RegleMetierViolee("refus.domaine.planification.participe-occurrence",
                    "{{retrait}} ne participe pas à cette occurrence.",
                    ParametreDeRefus.texte("retrait", String.valueOf(retrait.intervenant())));
        }
        List<Participant> restants = new ArrayList<>(participants.stream()
                .filter(participant -> !participant.intervenant().equals(retrait.intervenant())).toList());
        exigerNouveau(restants, remplacant.intervenant());
        restants.add(remplacant);
        List<Retrait> tous = new ArrayList<>(retraits);
        tous.add(retrait);
        return new OccurrenceDIntervention(identifiant, intervention, etablissement, equipe, usager, jour, periode,
                deplacee, annulation, restants, suspension, tous);
    }

    /** La même occurrence, tenue en attente par cette suspension des services de son usager (critère 5.11). */
    public OccurrenceDIntervention suspendre(UUID parLaSuspension) {
        exigerPrevue();
        if (parLaSuspension == null) {
            throw new RegleMetierViolee("refus.domaine.planification.occurrence-suspend-suspension-services-nommee",
                    "Une occurrence se suspend par une suspension des services nommée.");
        }
        return new OccurrenceDIntervention(identifiant, intervention, etablissement, equipe, usager, jour, periode,
                deplacee, annulation, participants, parLaSuspension, retraits);
    }

    /** La même occurrence, reprise telle qu'elle était : seule la suspension qui la tient la reprend. */
    public OccurrenceDIntervention reprendre(UUID laSuspension) {
        exigerActive();
        if (suspension == null || !suspension.equals(laSuspension)) {
            throw new RegleMetierViolee("refus.domaine.planification.occurrence-tenue-suspension",
                    "Cette occurrence n'est pas tenue par cette suspension.");
        }
        return new OccurrenceDIntervention(identifiant, intervention, etablissement, equipe, usager, jour, periode,
                deplacee, annulation, participants, null, retraits);
    }

    /**
     * Un intervenant n'y figure qu'une fois, et ne revient pas après en avoir été retiré : son assignation et
     * son retrait sont des traces, et l'occurrence n'en garde qu'une de chaque.
     */
    private void exigerNouveau(List<Participant> presents, String intervenant) {
        if (presents.stream().anyMatch(present -> present.intervenant().equals(intervenant))) {
            throw new RegleMetierViolee("refus.domaine.planification.participe-deja-occurrence",
                    "{{intervenant}} participe déjà à cette occurrence.",
                    ParametreDeRefus.texte("intervenant", String.valueOf(intervenant)));
        }
        if (retraits.stream().anyMatch(retrait -> retrait.intervenant().equals(intervenant))) {
            throw new RegleMetierViolee("refus.domaine.planification.ete-retire-occurrence-revient-annulez-planifiez-autre",
                    "{{intervenant}} a été retiré de cette occurrence : il n'y revient pas. Annulez-la et planifiez-en une autre.",
                    ParametreDeRefus.texte("intervenant", String.valueOf(intervenant)));
        }
    }

    private void exigerActive() {
        if (!estActive()) {
            throw new RegleMetierViolee("refus.domaine.planification.occurrence-annulee-change-plus",
                    "Cette occurrence est annulée : elle ne change plus.");
        }
    }

    private void exigerPrevue() {
        exigerActive();
        if (estSuspendue()) {
            throw new RegleMetierViolee("refus.domaine.planification.occurrence-suspendue-avec-services-usager",
                    "Cette occurrence est suspendue avec les services de l'usager : reprenez "
                    + "les services d'abord.");
        }
    }
}
