package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.identite.DepotQuestionsDeRecuperation;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.identite.QuestionsDeRecuperation;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.util.List;

/**
 * Questions de récupération : les rédiger pour soi, s'en servir pour vérifier l'identité d'autrui.
 *
 * <p>Ces deux usages sont volontairement asymétriques. <strong>Chacun rédige les siennes</strong> —
 * personne ne peut écrire les questions d'un autre, ce qui reviendrait à choisir le gage qu'on
 * vérifiera ensuite soi-même. En revanche, l'administration peut <strong>vérifier</strong> les
 * réponses de quelqu'un : c'est tout l'objet du dispositif.
 *
 * <p>Et la vérification ne déverrouille rien. Elle rend un verdict, qui est <strong>journalisé</strong> :
 * la trace montre si l'identité a été vérifiée avant qu'un mot de passe soit réinitialisé ou qu'un
 * second facteur soit désarmé. C'est ce qui distingue une récupération assistée d'une remise à zéro
 * sur simple appel téléphonique.
 */
public class GererLesQuestionsDeRecuperation {

    private final DepotQuestionsDeRecuperation depotQuestions;
    private final EmpreinteMotDePasse empreintes;
    private final Clock horloge;

    public GererLesQuestionsDeRecuperation(DepotQuestionsDeRecuperation depotQuestions,
                                            EmpreinteMotDePasse empreintes, Clock horloge) {
        this.depotQuestions = depotQuestions;
        this.empreintes = empreintes;
        this.horloge = horloge;
    }

    public record EtatDesQuestions(boolean definies, int nombre) {
    }

    /** Ce que l'administration voit : les énoncés, jamais un indice sur les réponses. */
    public record EnoncesDuCompte(String identifiantCompte, List<String> enonces) {
    }

    public EtatDesQuestions etat(ContexteAutorisation contexte) {
        return depotQuestions.parCompte(contexte.identifiantUtilisateur())
                .map(questions -> new EtatDesQuestions(true, questions.enonces().size()))
                .orElseGet(() -> new EtatDesQuestions(false, 0));
    }

    /**
     * Rédige — ou remplace — ses propres questions.
     *
     * <p>Remplace en bloc : redéfinir veut dire repartir de zéro. Une fusion laisserait subsister
     * une question dont on croit s'être débarrassé, et dont on ne se rappelle plus la réponse.
     */
    @Journalise(ActeJournalise.DEFINIR_LES_QUESTIONS_DE_RECUPERATION)
    public void definir(ContexteAutorisation contexte,
                        List<QuestionsDeRecuperation.Redaction> redactions) {
        depotQuestions.enregistrer(QuestionsDeRecuperation.definir(
                contexte.identifiantUtilisateur(), redactions, empreintes));
    }

    @Journalise(ActeJournalise.DEFINIR_LES_QUESTIONS_DE_RECUPERATION)
    public void retirer(ContexteAutorisation contexte) {
        depotQuestions.retirer(contexte.identifiantUtilisateur());
    }

    /**
     * Les énoncés d'un compte, pour l'administration qui traite une demande.
     *
     * <p>Les énoncés seuls. Ils sont d'ailleurs écrits par la personne, donc parfois révélateurs
     * — « le prénom de ma sœur » —, ce qui suffit à justifier qu'ils ne sortent pas de
     * l'administration de l'établissement.
     */
    public EnoncesDuCompte enoncesPour(ContexteAutorisation contexte, String identifiantCompte) {
        exigerLAdministrationDesComptes(contexte);
        QuestionsDeRecuperation questions = depotQuestions.parCompte(identifiantCompte)
                .orElseThrow(() -> new AccesRefuse(
                        "refus.application.identite.personne-redige-questions-recuperation", "Cette personne n'a pas rédigé de questions de récupération."));
        return new EnoncesDuCompte(identifiantCompte, questions.enonces());
    }

    /**
     * Vérifie les réponses données par la personne, généralement au téléphone.
     *
     * <p>Rend un verdict et rien d'autre : aucun mot de passe n'est réinitialisé ici, aucun second
     * facteur n'est désarmé. Ces gestes restent ceux de l'administration, et c'est voulu — une
     * connaissance partagée ne doit jamais suffire à ouvrir un compte. Ce qu'elle apporte est une
     * <strong>trace</strong> : le journal dira si l'identité avait été vérifiée avant le geste.
     */
    @Journalise(ActeJournalise.VERIFIER_L_IDENTITE_PAR_QUESTIONS)
    public boolean verifier(ContexteAutorisation contexte, String identifiantCompte,
                            List<String> reponses) {
        exigerLAdministrationDesComptes(contexte);
        QuestionsDeRecuperation questions = depotQuestions.parCompte(identifiantCompte)
                .orElseThrow(() -> new AccesRefuse(
                        "refus.application.identite.personne-redige-questions-recuperation", "Cette personne n'a pas rédigé de questions de récupération."));

        boolean concordent = questions.concordent(reponses, empreintes, horloge.instant());
        // Le compteur de tentatives est enregistré dans les deux cas : sans cela, le verrou ne
        // compterait que les échecs de la session en cours, et n'en serait pas un.
        depotQuestions.enregistrer(questions);
        return concordent;
    }

    /**
     * L'exploitation agit hors de tout rôle d'établissement (ADR-0007) : ses permissions ne sont
     * jamais résolues, elle décide donc par son rôle codé. Pour un établissement, c'est la
     * permission de gérer les comptes qui ouvre ce geste — un rôle personnalisé peut la porter.
     */
    private static void exigerLAdministrationDesComptes(ContexteAutorisation contexte) {
        if (!contexte.possede(Role.ROLE_TS_SUPER_ADMIN)) {
            contexte.exigerPermission("identite.comptes.gerer", Role.ROLE_TS_ADMINISTRATION);
        }
    }
}
