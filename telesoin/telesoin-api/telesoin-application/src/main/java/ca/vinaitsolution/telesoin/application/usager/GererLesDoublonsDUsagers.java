package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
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
 */
public class GererLesDoublonsDUsagers {

    static final String GERER = "usager.doublons.gerer";
    static final int LIMITE = 200;

    private final DepotDoublonsDUsagers doublons;
    private final DepotUsagers usagers;
    private final Clock horloge;

    public GererLesDoublonsDUsagers(DepotDoublonsDUsagers doublons, DepotUsagers usagers, Clock horloge) {
        this.doublons = doublons;
        this.usagers = usagers;
        this.horloge = horloge;
    }

    /** Un dossier tel que la file le montre pour décider : qui, NAM, naissance. */
    public record VueDossier(String identifiant, String nom, String nam, String dateDeNaissance) {
    }

    public record VueDecision(String etat, String libelle, String motif, String par, String le) {
    }

    public record VueDoublon(String identifiant, VueDossier conserve, VueDossier verse, String origine,
                             String libelleOrigine, String etat, String libelleEtat, String signaleLe,
                             List<VueDecision> decisions) {
    }

    @Journalise(ActeJournalise.CONSULTER_LES_DOUBLONS_D_USAGERS)
    public List<VueDoublon> doublons(ContexteAutorisation contexte, boolean aDeciderSeulement) {
        exiger(contexte);
        return doublons.recents(contexte, aDeciderSeulement, LIMITE).stream().map(doublon -> vue(contexte, doublon))
                .toList();
    }

    @Journalise(ActeJournalise.DECIDER_UN_DOUBLON_D_USAGERS)
    public VueDoublon fusionner(ContexteAutorisation contexte, UUID identifiant, String motif) {
        return decider(contexte, doublon(contexte, identifiant).fusionner(motif, contexte.identifiantUtilisateur(),
                horloge.instant()));
    }

    @Journalise(ActeJournalise.DECIDER_UN_DOUBLON_D_USAGERS)
    public VueDoublon ecarter(ContexteAutorisation contexte, UUID identifiant, String motif) {
        return decider(contexte, doublon(contexte, identifiant).ecarter(motif, contexte.identifiantUtilisateur(),
                horloge.instant()));
    }

    @Journalise(ActeJournalise.DECIDER_UN_DOUBLON_D_USAGERS)
    public VueDoublon annuler(ContexteAutorisation contexte, UUID identifiant, String motif) {
        return decider(contexte, doublon(contexte, identifiant).annuler(motif, contexte.identifiantUtilisateur(),
                horloge.instant()));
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
        return new VueDoublon(doublon.identifiant().toString(), dossier(contexte, doublon.conserve()),
                dossier(contexte, doublon.verse()), doublon.origine().name(), doublon.origine().enClair(),
                doublon.etat().name(), doublon.etat().enClair(), doublon.signaleLe().toString(),
                doublon.decisions().stream().map(decision -> new VueDecision(decision.etat().name(),
                        decision.etat().enClair(), decision.motif(), decision.par(), decision.le().toString())).toList());
    }

    private VueDossier dossier(ContexteAutorisation contexte, IdentifiantUsager identifiant) {
        return usagers.parIdentifiant(contexte, identifiant).map(usager -> new VueDossier(identifiant.valeur().toString(),
                        usager.nomAffichage(), usager.nam().formate(), usager.dateDeNaissance().toString()))
                .orElse(new VueDossier(identifiant.valeur().toString(), "Dossier introuvable", "", ""));
    }
}
