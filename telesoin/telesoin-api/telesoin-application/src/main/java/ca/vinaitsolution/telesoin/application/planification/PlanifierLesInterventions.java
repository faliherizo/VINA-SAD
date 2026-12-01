package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueIntervention;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueOccurrence;
import ca.vinaitsolution.telesoin.domain.horaire.Annulation;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.planification.Caracteristiques;
import ca.vinaitsolution.telesoin.domain.planification.FenetreHoraire;
import ca.vinaitsolution.telesoin.domain.planification.FrequenceDeRecurrence;
import ca.vinaitsolution.telesoin.domain.planification.InterventionPlanifiee;
import ca.vinaitsolution.telesoin.domain.planification.InterventionPlanifiee.Rattachement;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.planification.RattachementsDeLUsager;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.planification.RegleDeRecurrence;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.MilieuxDeVieEnVigueur.LieuDeVie;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Planifier une intervention unique ou récurrente (critère 5.2 du Devis, ADR-0040), puis faire exception
 * sur une de ses occurrences : l'annuler avec un motif.
 *
 * <p>L'équipe doit être dans la portée de la personne, et l'usager aussi s'il y en a un. Service, mode,
 * priorité et compétences requises sont des valeurs actives des référentiels de l'établissement; la
 * demande ou le plan auquel l'intervention se rattache doivent être ceux de l'usager. Les occurrences sont
 * toutes matérialisées, au fuseau de l'établissement.
 *
 * <p>Le lieu d'une intervention auprès d'un usager est, par défaut, l'adresse du milieu où il vit au premier jour
 * (addenda 1, Q15; ADR-0172) : le lieu saisi l'emporte, au cas par cas — un rendez-vous au point de service, un appel.
 */
public class PlanifierLesInterventions {

    private final AccesALaPlanification acces;

    public PlanifierLesInterventions(SourcesDeLaPlanification sources) {
        this.acces = new AccesALaPlanification(sources);
    }

    /** Ce que l'intervention exige; heures locales de l'établissement, durée en minutes. */
    public record CommandeIntervention(UUID equipe, UUID usager, UUID service, UUID mode, UUID priorite,
                                       String lieu, Integer dureeMinutes, LocalTime fenetreDebut,
                                       LocalTime fenetreFin, LocalDate premierJour, CommandeRecurrence recurrence,
                                       List<UUID> competences, UUID demande, UUID plan) {
    }

    /**
     * Le lieu d'intervention par défaut d'un usager à un jour : l'adresse de son milieu de vie, ou rien s'il n'en a
     * pas de déclaré ce jour-là.
     *
     * @param milieu le milieu en clair : type, ressource et précision
     * @param depuis le premier jour où l'usager vit dans ce milieu
     */
    public record VueLieuParDefaut(String usager, LocalDate jour, String milieu, String adresse, LocalDate depuis) {
    }

    /** Une règle bornée : une date de fin ou un nombre d'occurrences. */
    public record CommandeRecurrence(FrequenceDeRecurrence frequence, Integer intervalle, Set<DayOfWeek> jours,
                                     LocalDate jusquAu, Integer nombre) {
    }

    @Journalise(ActeJournalise.PLANIFIER_UNE_INTERVENTION)
    public VueIntervention planifier(ContexteAutorisation contexte, CommandeIntervention commande) {
        AccesALaPlanification.exigerLaPlanification(contexte);
        if (commande == null || commande.equipe() == null) {
            throw new RegleMetierViolee("refus.application.planification.intervention-planifiee-equipe-choisissez",
                    "Une intervention est planifiée pour une équipe : choisissez-la.");
        }
        Equipe equipe = acces.equipe(contexte, commande.equipe(), AccesALaPlanification.PLANIFIER);
        Optional<IdentifiantUsager> usager = Optional.ofNullable(commande.usager()).map(IdentifiantUsager::new);
        usager.ifPresent(vise -> acces.exigerLUsager(contexte, vise, AccesALaPlanification.PLANIFIER));
        Rattachement rattachement = rattachement(contexte, commande, usager);
        InterventionPlanifiee intervention = new InterventionPlanifiee(acces.nouvelIdentifiant(),
                contexte.etablissement(), equipe.identifiant(), usager,
                caracteristiques(contexte, commande, lieu(contexte, commande, usager)),
                commande.premierJour(), Optional.ofNullable(commande.recurrence()).map(PlanifierLesInterventions::regle),
                rattachement, contexte.identifiantUtilisateur(), acces.horloge(contexte).instant());
        intervention.exigerAVenir(acces.aujourdHui(contexte));
        List<OccurrenceDIntervention> occurrences = intervention.occurrences(acces.fuseau(contexte),
                acces::nouvelIdentifiant);
        acces.sources().interventions().planifier(intervention, occurrences);
        LectureDeLAgenda lecture = LectureDeLAgenda.pour(acces, contexte, occurrences);
        return new VueIntervention(intervention.identifiant().toString(),
                intervention.recurrence().map(LectureDeLAgenda::recurrenceEnClair).orElse("Intervention unique"),
                intervention.recurrence().map(RegleDeRecurrence::rfc5545).orElse(null), lecture.vues(occurrences));
    }

    /**
     * Le lieu par défaut d'une intervention auprès de cet usager, au jour donné — aujourd'hui s'il n'est pas dit —,
     * pour que l'écran de planification le propose avant qu'on le modifie au besoin.
     */
    @Journalise(ActeJournalise.CONSULTER_LE_MILIEU_DE_VIE)
    public VueLieuParDefaut lieuParDefaut(ContexteAutorisation contexte, UUID usager, LocalDate jour) {
        AccesALaPlanification.exigerLaPlanification(contexte);
        IdentifiantUsager vise = new IdentifiantUsager(usager);
        acces.exigerLUsager(contexte, vise, AccesALaPlanification.PLANIFIER);
        LocalDate leJour = jour == null ? acces.aujourdHui(contexte) : jour;
        Optional<LieuDeVie> lieu = acces.sources().dossiers().milieux().le(contexte, vise, leJour);
        if (lieu.isEmpty()) {
            return new VueLieuParDefaut(vise.toString(), leJour, null, null, null);
        }
        return new VueLieuParDefaut(vise.toString(), leJour, lieu.get().milieu(), lieu.get().adresse(),
                lieu.get().depuis());
    }

    /** Annule une occurrence, avec son motif; les autres occurrences de la série restent. */
    @Journalise(ActeJournalise.ANNULER_UNE_OCCURRENCE)
    public VueOccurrence annuler(ContexteAutorisation contexte, String occurrence, String motif) {
        AccesALaPlanification.exigerLaPlanification(contexte);
        OccurrenceDIntervention trouvee = occurrence(acces, contexte, occurrence);
        acces.exigerLEquipeCouverte(contexte, trouvee.equipe(), AccesALaPlanification.PLANIFIER);
        OccurrenceDIntervention annulee = trouvee.annuler(new Annulation(contexte.identifiantUtilisateur(),
                acces.horloge(contexte).instant(), motif));
        acces.sources().interventions().enregistrer(annulee);
        return LectureDeLAgenda.pour(acces, contexte, List.of(annulee)).vue(annulee);
    }

    static OccurrenceDIntervention occurrence(AccesALaPlanification acces, ContexteAutorisation contexte,
                                              String identifiant) {
        OccurrenceDIntervention trouvee = acces.sources().interventions()
                .occurrence(contexte, AccesALaPlanification.cle(identifiant, "Occurrence"))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.planification.occurrence-introuvable",
                        "Occurrence introuvable : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
        contexte.exigerMemeEtablissement(trouvee.etablissement());
        return trouvee;
    }

    static InterventionPlanifiee intervention(AccesALaPlanification acces, ContexteAutorisation contexte,
                                              OccurrenceDIntervention occurrence) {
        return acces.sources().interventions().intervention(contexte, occurrence.intervention())
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.planification.intervention-introuvable",
                        "Intervention introuvable : {{occurrence}}",
                        ParametreDeRefus.texte("occurrence", String.valueOf(occurrence.intervention()))));
    }

    /** Le lieu saisi; sinon, pour un usager, l'adresse de son milieu de vie au premier jour (ADR-0172). */
    private String lieu(ContexteAutorisation contexte, CommandeIntervention commande,
                        Optional<IdentifiantUsager> usager) {
        boolean saisi = commande.lieu() != null && !commande.lieu().isBlank();
        if (saisi || usager.isEmpty() || commande.premierJour() == null) {
            return commande.lieu();
        }
        Optional<LieuDeVie> milieu = acces.sources().dossiers().milieux().le(contexte, usager.get(),
                commande.premierJour());
        return milieu.isPresent() ? milieu.get().adresse() : commande.lieu();
    }

    private Caracteristiques caracteristiques(ContexteAutorisation contexte, CommandeIntervention commande,
                                              String lieu) {
        if (commande.fenetreDebut() == null || commande.fenetreFin() == null || commande.dureeMinutes() == null) {
            throw new RegleMetierViolee("refus.application.planification.intervention-fenetre-horaire-duree",
                    "Une intervention a une fenêtre horaire et une durée.");
        }
        Set<IdentifiantValeur> competences = commande.competences() == null ? Set.of()
                : commande.competences().stream().map(id -> active(contexte, ReferentielsDeLaPlanification.COMPETENCE, id))
                        .collect(Collectors.toSet());
        return new Caracteristiques(active(contexte, ReferentielsDeLOrganisation.SERVICE_OFFERT, commande.service()),
                active(contexte, ReferentielsDeLaPlanification.MODE, commande.mode()),
                active(contexte, ReferentielsDeLaPlanification.PRIORITE, commande.priorite()), lieu,
                Duration.ofMinutes(commande.dureeMinutes()),
                new FenetreHoraire(commande.fenetreDebut(), commande.fenetreFin()), competences);
    }

    private IdentifiantValeur active(ContexteAutorisation contexte, String type, UUID id) {
        return acces.sources().referentiels().exigerActive(contexte.etablissement(), type, id).id();
    }

    private static RegleDeRecurrence regle(CommandeRecurrence commande) {
        return new RegleDeRecurrence(commande.frequence(), commande.intervalle() == null ? 1 : commande.intervalle(),
                commande.jours(), commande.jusquAu(), commande.nombre());
    }

    /** La demande ou le plan doivent exister dans l'établissement, et être ceux de l'usager de l'intervention. */
    private Rattachement rattachement(ContexteAutorisation contexte, CommandeIntervention commande,
                                      Optional<IdentifiantUsager> usager) {
        Optional<UUID> demande = Optional.ofNullable(commande.demande());
        Optional<UUID> plan = Optional.ofNullable(commande.plan());
        if (usager.isEmpty()) {
            return new Rattachement(demande, plan);
        }
        RattachementsDeLUsager rattachements = acces.sources().dossiers().rattachements();
        if (demande.isPresent() && !rattachements.demandeDe(contexte, demande.get(), usager.get())) {
            throw new RessourceIntrouvable("refus.application.planification.demande-introuvable-usager",
                    "Demande introuvable pour cet usager : {{demande}}",
                    ParametreDeRefus.texte("demande", String.valueOf(demande.get())));
        }
        if (plan.isPresent() && !rattachements.planDe(contexte, plan.get(), usager.get())) {
            throw new RessourceIntrouvable("refus.application.planification.plan-intervention-introuvable-usager",
                    "Plan d'intervention introuvable pour cet usager : {{plan}}",
                    ParametreDeRefus.texte("plan", String.valueOf(plan.get())));
        }
        return new Rattachement(demande, plan);
    }
}
