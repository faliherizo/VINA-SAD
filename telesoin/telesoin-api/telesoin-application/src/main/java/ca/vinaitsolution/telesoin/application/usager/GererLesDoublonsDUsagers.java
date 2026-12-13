package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.journal.PrecisionAuJournal;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.DepotDoublonsDUsagers;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.DoublonDUsagers;
import java.time.Clock;
import java.util.List;
import java.util.UUID;

/**
 * La file des doublons d'usagers (critère 19.7, ADR-0065) : chaque doublon signalé par l'index patient ou par un
 * rapprochement contradictoire se décide par une personne — fusionner, ou écarter parce que ce sont deux personnes —,
 * et une fusion s'annule. Chaque geste est motivé et journalisé; aucun dossier n'est effacé ni déplacé.
 *
 * <p>Une fusion et son annulation emportent leurs conséquences sur les accès de la personne (US-647) — comptes
 * d'usager, consentements à ses proches — dans la même transaction que la décision : l'une sans l'autre laisserait un
 * compte suspendu sans fusion, ou une fusion dont le compte du versé ouvrirait encore l'autre dossier.
 */
public class GererLesDoublonsDUsagers {

    static final String GERER = "usager.doublons.gerer";
    static final int LIMITE = 200;

    private final DepotDoublonsDUsagers doublons;
    private final DepotUsagers usagers;
    private final Clock horloge;
    private final Suites suites;

    /** Ce qui suit une décision : ses conséquences sur les accès, et la transaction qui les tient ensemble. */
    public record Suites(ConsequencesDeLaFusion consequences, DecisionEnUnBloc transaction) {
    }

    public GererLesDoublonsDUsagers(DepotDoublonsDUsagers doublons, DepotUsagers usagers, Clock horloge,
                                    Suites suites) {
        this.doublons = doublons;
        this.usagers = usagers;
        this.horloge = horloge;
        this.suites = suites;
    }

    /** Un dossier tel que la file le montre pour décider : qui, NAM, naissance. */
    public record VueDossier(String identifiant, String nom, String nam, String dateDeNaissance) {
    }

    public record VueDecision(String etat, String libelle, String motif, String par, String le) {
    }

    /**
     * L'effet de la fusion sur les accès (US-647) : sur les comptes d'usager ({@code AUCUN}, {@code REDIRIGE},
     * {@code SUSPENDU}, {@code RETABLI}), le nombre de consentements à des tiers reportés au dossier conservé, et
     * celui des avis partis par courriel aux comptes suspendus — connu au geste seulement, nul dans la file.
     */
    public record VueEffet(String surLesComptes, int consentementsReportes, int courrielsRemis) {
    }

    public record VueDoublon(String identifiant, VueDossier conserve, VueDossier verse, String origine,
                             String libelleOrigine, String etat, String libelleEtat, String signaleLe,
                             List<VueDecision> decisions, VueEffet effet) implements PrecisionAuJournal {

        /** Au journal, l'effet sur les accès, jamais un nom ni un NAM. */
        @Override
        public String precisionAuJournal() {
            return "comptes : " + effet.surLesComptes() + "; consentements reportés : "
                    + effet.consentementsReportes() + "; avis par courriel : " + effet.courrielsRemis();
        }
    }

    @Journalise(ActeJournalise.CONSULTER_LES_DOUBLONS_D_USAGERS)
    public List<VueDoublon> doublons(ContexteAutorisation contexte, boolean aDeciderSeulement) {
        exiger(contexte);
        return doublons.recents(contexte, aDeciderSeulement, LIMITE).stream().map(doublon -> vue(contexte, doublon))
                .toList();
    }

    @Journalise(ActeJournalise.DECIDER_UN_DOUBLON_D_USAGERS)
    public VueDoublon fusionner(ContexteAutorisation contexte, UUID identifiant, String motif) {
        DoublonDUsagers fusionne = doublon(contexte, identifiant).fusionner(motif, contexte.identifiantUtilisateur(),
                horloge.instant());
        return suites.transaction().executer(() -> {
            doublons.decider(fusionne);
            return vue(contexte, fusionne, suites.consequences().fusionner(contexte, fusionne));
        });
    }

    @Journalise(ActeJournalise.DECIDER_UN_DOUBLON_D_USAGERS)
    public VueDoublon ecarter(ContexteAutorisation contexte, UUID identifiant, String motif) {
        return decider(contexte, doublon(contexte, identifiant).ecarter(motif, contexte.identifiantUtilisateur(),
                horloge.instant()));
    }

    @Journalise(ActeJournalise.DECIDER_UN_DOUBLON_D_USAGERS)
    public VueDoublon annuler(ContexteAutorisation contexte, UUID identifiant, String motif) {
        DoublonDUsagers annule = doublon(contexte, identifiant).annuler(motif, contexte.identifiantUtilisateur(),
                horloge.instant());
        return suites.transaction().executer(() -> {
            doublons.decider(annule);
            return vue(contexte, annule, suites.consequences().annuler(contexte, annule));
        });
    }

    private static void exiger(ContexteAutorisation contexte) {
        contexte.exigerPermission(GERER, Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_PILOTAGE);
    }

    private DoublonDUsagers doublon(ContexteAutorisation contexte, UUID identifiant) {
        exiger(contexte);
        return doublons.parIdentifiant(contexte, identifiant)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.usager.doublon-introuvable",
                        "Doublon introuvable."));
    }

    private VueDoublon decider(ContexteAutorisation contexte, DoublonDUsagers decide) {
        doublons.decider(decide);
        return vue(contexte, decide);
    }

    private VueDoublon vue(ContexteAutorisation contexte, DoublonDUsagers doublon) {
        return vue(contexte, doublon, suites.consequences().constatee(contexte, doublon));
    }

    private VueDoublon vue(ContexteAutorisation contexte, DoublonDUsagers doublon,
                           ConsequencesDeLaFusion.Effet effet) {
        return new VueDoublon(doublon.identifiant().toString(), dossier(contexte, doublon.conserve()),
                dossier(contexte, doublon.verse()), doublon.origine().name(), doublon.origine().enClair(),
                doublon.etat().name(), doublon.etat().enClair(), doublon.signaleLe().toString(),
                doublon.decisions().stream().map(decision -> new VueDecision(decision.etat().name(),
                        decision.etat().enClair(), decision.motif(), decision.par(), decision.le().toString())).toList(),
                new VueEffet(effet.comptes().name(), effet.consentementsReportes(), effet.courrielsRemis()));
    }

    private VueDossier dossier(ContexteAutorisation contexte, IdentifiantUsager identifiant) {
        return usagers.parIdentifiant(contexte, identifiant).map(usager -> new VueDossier(identifiant.valeur().toString(),
                        usager.nomAffichage(), usager.nam().formate(), usager.dateDeNaissance().toString()))
                .orElse(new VueDossier(identifiant.valeur().toString(), "Dossier introuvable", "", ""));
    }
}
