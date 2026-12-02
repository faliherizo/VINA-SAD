package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueCompetence;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueCompetences;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueEcheance;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueEcheances;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.planification.CompetenceDIntervenant;
import ca.vinaitsolution.telesoin.domain.planification.EcheanceDeCompetence;
import ca.vinaitsolution.telesoin.domain.planification.EcheancesDesCompetences;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * Les compétences et qualifications reconnues aux intervenants (critère 5.3 du Devis, ADR-0040), tirées du
 * référentiel « competence » que l'établissement administre. Seul qui gère la planification les reconnaît
 * ou les retire, dans sa portée : c'est sur elles que l'assignation contrôle une compétence manquante.
 *
 * <p>Une compétence porte une date de validité facultative; la reconnaître de nouveau la renouvelle. Le relevé des
 * échéances dit, à qui gère la planification, ce qui échoit dans l'horizon que l'établissement a fixé, échu compris
 * (US-582, ADR-0185).
 */
public class GererLesCompetences {

    /** Paramètre du module « planification » : l'horizon, en jours, du relevé des échéances. */
    public static final String PARAMETRE_HORIZON = "echeancesDesCompetencesJours";

    private final AccesALaPlanification acces;
    private final Function<IdentifiantEtablissement, Integer> horizon;

    public GererLesCompetences(SourcesDeLaPlanification sources) {
        this(sources, etablissement -> EcheancesDesCompetences.HORIZON_PAR_DEFAUT);
    }

    /** @param horizon l'horizon du relevé que fixe chaque établissement, s'il n'en demande pas d'autre */
    public GererLesCompetences(SourcesDeLaPlanification sources, Function<IdentifiantEtablissement, Integer> horizon) {
        this.acces = new AccesALaPlanification(sources);
        this.horizon = horizon;
    }

    /** L'horizon du relevé que fixe l'établissement (paramètre du module, DYN-05), deux mois à défaut. */
    public static Function<IdentifiantEtablissement, Integer> horizonSelon(ParametresDEtablissement parametres) {
        return etablissement -> parametres.enVigueur(etablissement, RegleDesConflitsDeLEtablissement.MODULE)
                .valeur(PARAMETRE_HORIZON).map(Integer::parseInt).orElse(EcheancesDesCompetences.HORIZON_PAR_DEFAUT);
    }

    @Journalise(ActeJournalise.CONSULTER_LES_COMPETENCES)
    public VueCompetences competencesDe(ContexteAutorisation contexte, String intervenant) {
        AccesALaPlanification.exigerLaGestionDesCompetences(contexte);
        String vise = acces.intervenantCouvert(contexte, intervenant, AccesALaPlanification.COMPETENCES);
        return vue(contexte, vise);
    }

    @Journalise(ActeJournalise.GERER_LES_COMPETENCES)
    public VueCompetences attribuer(ContexteAutorisation contexte, String intervenant, UUID competence) {
        return attribuer(contexte, intervenant, competence, null);
    }

    /**
     * Reconnaît la compétence, ou la renouvelle si elle l'est déjà.
     *
     * @param valideJusquau dernier jour de validité, ou {@code null} : sans échéance
     */
    @Journalise(ActeJournalise.GERER_LES_COMPETENCES)
    public VueCompetences attribuer(ContexteAutorisation contexte, String intervenant, UUID competence,
                                    LocalDate valideJusquau) {
        AccesALaPlanification.exigerLaGestionDesCompetences(contexte);
        String vise = acces.intervenantCouvert(contexte, intervenant, AccesALaPlanification.COMPETENCES);
        ValeurDeReferentiel valeur = acces.sources().referentiels().exigerActive(contexte.etablissement(),
                ReferentielsDeLaPlanification.COMPETENCE, competence);
        acces.sources().competences().attribuer(new CompetenceDIntervenant(contexte.etablissement(), vise,
                valeur.id(), contexte.identifiantUtilisateur(), acces.horloge(contexte).instant(),
                Optional.ofNullable(valideJusquau)));
        return vue(contexte, vise);
    }

    @Journalise(ActeJournalise.GERER_LES_COMPETENCES)
    public VueCompetences retirer(ContexteAutorisation contexte, String intervenant, String competence) {
        AccesALaPlanification.exigerLaGestionDesCompetences(contexte);
        String vise = acces.intervenantCouvert(contexte, intervenant, AccesALaPlanification.COMPETENCES);
        IdentifiantValeur retiree = new IdentifiantValeur(AccesALaPlanification.cle(competence, "Compétence"));
        if (!acces.sources().competences().retirer(contexte, vise, retiree)) {
            throw new RessourceIntrouvable("refus.application.planification.intervenant-detient-competence",
                    "Cet intervenant ne détient pas cette compétence.");
        }
        return vue(contexte, vise);
    }

    /**
     * Le relevé des échéances des intervenants de sa portée (US-582) : ce qui échoit d'ici l'horizon, échu compris.
     *
     * @param jours l'horizon demandé, ou {@code null} pour celui de l'établissement
     */
    @Journalise(ActeJournalise.CONSULTER_LES_COMPETENCES)
    public VueEcheances echeances(ContexteAutorisation contexte, Integer jours) {
        AccesALaPlanification.exigerLaGestionDesCompetences(contexte);
        int retenu = jours == null ? horizon.apply(contexte.etablissement()) : jours;
        LocalDate aujourdHui = acces.aujourdHui(contexte);
        Set<String> couverts = acces.intervenantsCouverts(contexte, AccesALaPlanification.COMPETENCES);
        List<CompetenceDIntervenant> candidates = acces.sources().competences()
                .echeantAuPlusTard(contexte, aujourdHui.plusDays(Math.max(retenu, 0))).stream()
                .filter(competence -> couverts.contains(competence.intervenant())).toList();
        Referentiel competences = referentiel(contexte);
        return new VueEcheances(aujourdHui.toString(), retenu, EcheancesDesCompetences
                .releve(candidates, aujourdHui, retenu).stream().map(echeance -> vue(competences, echeance)).toList());
    }

    private static VueEcheance vue(Referentiel competences, EcheanceDeCompetence echeance) {
        CompetenceDIntervenant competence = echeance.competence();
        ValeurDeReferentiel valeur = competences.valeur(competence.competence());
        return new VueEcheance(competence.intervenant(), competence.competence().valeur().toString(), valeur.code(),
                valeur.libelles().francais(), competence.valideJusquau().map(LocalDate::toString).orElseThrow(),
                echeance.etat().name(), echeance.jours());
    }

    private Referentiel referentiel(ContexteAutorisation contexte) {
        return acces.sources().referentiels().referentiel(contexte.etablissement(),
                ReferentielsDeLaPlanification.COMPETENCE);
    }

    private VueCompetences vue(ContexteAutorisation contexte, String intervenant) {
        Referentiel competences = referentiel(contexte);
        LocalDate aujourdHui = acces.aujourdHui(contexte);
        return new VueCompetences(intervenant, acces.sources().competences().de(contexte, intervenant).stream()
                .map(detenue -> {
                    ValeurDeReferentiel valeur = competences.valeur(detenue.competence());
                    return new VueCompetence(detenue.competence().valeur().toString(), valeur.code(),
                            valeur.libelles().francais(), detenue.attribueePar(), detenue.attribueeA().toString(),
                            detenue.valideJusquau().map(LocalDate::toString).orElse(null),
                            !detenue.estValideLe(aujourdHui));
                }).toList());
    }
}
