package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Une intervention planifiée, unique ou récurrente (critère 5.2 du Devis, ADR-0040) : l'équipe qui en
 * répond, l'usager s'il y en a un, ce qu'elle exige ({@link Caracteristiques}), son premier jour et, si
 * elle se répète, sa règle de récurrence bornée.
 *
 * <p>L'intervention est la <em>série</em>; on travaille sur ses {@link OccurrenceDIntervention
 * occurrences}, matérialisées à la planification : chacune reçoit ses participants, se déplace ou
 * s'annule seule, sans toucher aux autres. La série, elle, ne change plus — la replanifier, c'est annuler
 * ses occurrences à venir et en planifier une nouvelle.
 *
 * <p>Une rencontre interprofessionnelle ou une activité de coordination peut n'avoir aucun usager (critère
 * 5.8). Une intervention rattachée à une demande ou à un plan d'intervention en a toujours un : c'est le
 * sien.
 */
public record InterventionPlanifiee(UUID identifiant, IdentifiantEtablissement etablissement,
                                    IdentifiantEquipe equipe, Optional<IdentifiantUsager> usager,
                                    Caracteristiques caracteristiques, LocalDate premierJour,
                                    Optional<RegleDeRecurrence> recurrence, Rattachement rattachement,
                                    String creeePar, Instant creeeA) {

    /** Demande de services (lot C1) ou plan d'intervention (lot D1) d'où découle l'intervention. */
    public record Rattachement(Optional<UUID> demande, Optional<UUID> plan) {

        public static final Rattachement AUCUN = new Rattachement(Optional.empty(), Optional.empty());

        public Rattachement {
            demande = demande == null ? Optional.empty() : demande;
            plan = plan == null ? Optional.empty() : plan;
        }

        public boolean estVide() {
            return demande.isEmpty() && plan.isEmpty();
        }
    }

    public InterventionPlanifiee {
        if (identifiant == null || etablissement == null || creeePar == null || creeePar.isBlank()
                || creeeA == null) {
            throw new RegleMetierViolee("refus.domaine.planification.intervention-appartient-etablissement-nomme",
                    "Une intervention appartient à un établissement, et nomme qui l'a planifiée "
                    + "et quand.");
        }
        if (equipe == null) {
            throw new RegleMetierViolee("refus.domaine.planification.intervention-planifiee-equipe-repond",
                    "Une intervention est planifiée pour une équipe, qui en répond.");
        }
        if (caracteristiques == null || premierJour == null) {
            throw new RegleMetierViolee("refus.domaine.planification.intervention-ses-caracteristiques-premier-jour",
                    "Une intervention a ses caractéristiques et un premier jour.");
        }
        usager = usager == null ? Optional.empty() : usager;
        recurrence = recurrence == null ? Optional.empty() : recurrence;
        rattachement = rattachement == null ? Rattachement.AUCUN : rattachement;
        if (usager.isEmpty() && !rattachement.estVide()) {
            throw new RegleMetierViolee("refus.domaine.planification.intervention-rattachee-demande-plan-celle-son",
                    "Une intervention rattachée à une demande ou à un plan est celle de son usager.");
        }
    }

    /** Refuse une intervention qui commencerait avant aujourd'hui : on ne planifie pas dans le passé. */
    public void exigerAVenir(LocalDate aujourdHui) {
        if (premierJour.isBefore(aujourdHui)) {
            throw new RegleMetierViolee("refus.domaine.planification.intervention-planifie-compter-aujourd-hui",
                    "Une intervention se planifie à compter d'aujourd'hui, au calendrier de "
                    + "l'établissement.");
        }
    }

    public boolean estRecurrente() {
        return recurrence.isPresent();
    }

    /** Les jours des occurrences : le premier jour seul, ou ceux de la règle. */
    public List<LocalDate> jours() {
        return recurrence.map(regle -> regle.jours(premierJour)).orElse(List.of(premierJour));
    }

    /**
     * Les occurrences, chacune prévue au début de la fenêtre et pour sa durée, au fuseau de l'établissement :
     * 9 h reste 9 h de part et d'autre d'un changement d'heure.
     */
    public List<OccurrenceDIntervention> occurrences(ZoneId fuseau, Supplier<UUID> identifiants) {
        return jours().stream().map(jour -> {
            Instant debut = jour.atTime(caracteristiques.fenetre().debut()).atZone(fuseau).toInstant();
            return OccurrenceDIntervention.prevoir(identifiants.get(), this, jour,
                    new Intervalle(debut, debut.plus(caracteristiques.duree())));
        }).toList();
    }
}
