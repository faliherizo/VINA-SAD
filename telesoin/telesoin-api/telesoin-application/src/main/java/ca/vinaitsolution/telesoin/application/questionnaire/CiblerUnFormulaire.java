package ca.vinaitsolution.telesoin.application.questionnaire;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.questionnaire.BrouillonQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotRedactionQuestionnaires;
import java.time.Clock;
import java.util.List;
import java.util.Map;

/**
 * Règles d'applicabilité d'un formulaire (critère 4.9 du Devis, ADR-0032) : par profession, rôle,
 * service, programme, territoire et contexte d'intervention.
 *
 * <p>Chaque code nommé doit exister dans l'établissement — valeur de référentiel, territoire ou rôle
 * — au moment où la règle est fixée ({@link DimensionsDeCiblage}, partagé avec les types de plan).
 */
public class CiblerUnFormulaire {

    private final DepotRedactionQuestionnaires depot;
    private final DimensionsDeCiblage dimensions;
    private final Clock horloge;

    public CiblerUnFormulaire(DepotRedactionQuestionnaires depot, ConsulterLesReferentiels referentiels,
                              DepotOrganisation organisation, Clock horloge) {
        this.depot = depot;
        this.dimensions = new DimensionsDeCiblage(referentiels, organisation);
        this.horloge = horloge;
    }

    /** Les valeurs offertes, par dimension, dans l'ordre des dimensions de la règle. */
    @Journalise(ActeJournalise.CONSULTER_LA_CONCEPTION_D_UN_FORMULAIRE)
    public Map<String, List<DimensionsDeCiblage.Option>> dimensions(ContexteAutorisation contexte) {
        exigerLaConfiguration(contexte);
        return dimensions.offertes(contexte);
    }

    /** Fixe la règle d'applicabilité du brouillon; la prochaine publication en hérite. */
    @Journalise(ActeJournalise.CONFIGURER_QUESTIONNAIRE)
    public void rendreApplicable(ContexteAutorisation contexte, String code, Applicabilite applicabilite) {
        exigerConnue(contexte, applicabilite);
        BrouillonQuestionnaire brouillon = depot.brouillon(contexte, code)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.questionnaire.questionnaire-introuvable",
                        "Questionnaire introuvable : {{code}}",
                        ParametreDeRefus.texte("code", String.valueOf(code))));
        brouillon.rendreApplicable(applicabilite, contexte.identifiantUtilisateur(), horloge.instant());
        depot.enregistrerBrouillon(brouillon);
    }

    /**
     * Refuse une règle qui nomme un code inconnu de l'établissement, sous la permission de configurer. Partagée
     * avec les gabarits de notes (critère 4.9, ADR-0057), ciblés par les mêmes dimensions.
     */
    public void exigerConnue(ContexteAutorisation contexte, Applicabilite applicabilite) {
        exigerLaConfiguration(contexte);
        dimensions.exigerConnues(contexte, applicabilite);
    }

    private static void exigerLaConfiguration(ContexteAutorisation contexte) {
        contexte.exigerPermission("questionnaires.questionnaires.configurer", Role.ROLE_TS_PILOTAGE);
    }
}
