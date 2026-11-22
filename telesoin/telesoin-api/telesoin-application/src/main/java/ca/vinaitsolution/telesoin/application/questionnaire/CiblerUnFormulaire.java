package ca.vinaitsolution.telesoin.application.questionnaire;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.profil.ProfilUtilisateur;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.questionnaire.BrouillonQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotRedactionQuestionnaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReferentielsDesFormulaires;
import java.time.Clock;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Règles d'applicabilité d'un formulaire (critère 4.9 du Devis, ADR-0032) : par profession, rôle,
 * service, programme, territoire et contexte d'intervention.
 *
 * <p>Chaque code nommé doit exister dans l'établissement — valeur de référentiel, territoire ou rôle
 * — au moment où la règle est fixée : une faute de frappe produirait un outil que personne ne voit,
 * sans erreur nulle part.
 */
public class CiblerUnFormulaire {

    private final DepotRedactionQuestionnaires depot;
    private final ConsulterLesReferentiels referentiels;
    private final DepotOrganisation organisation;
    private final Clock horloge;

    public CiblerUnFormulaire(DepotRedactionQuestionnaires depot, ConsulterLesReferentiels referentiels,
                              DepotOrganisation organisation, Clock horloge) {
        this.depot = depot;
        this.referentiels = referentiels;
        this.organisation = organisation;
        this.horloge = horloge;
    }

    /** Une valeur qu'une dimension peut nommer, avec ce que l'écran en affiche. */
    public record Option(String code, String libelle, boolean active) {
    }

    /** Les valeurs offertes, par dimension, dans l'ordre des dimensions de la règle. */
    @Journalise(ActeJournalise.CONSULTER_LA_CONCEPTION_D_UN_FORMULAIRE)
    public Map<String, List<Option>> dimensions(ContexteAutorisation contexte) {
        contexte.exigerPermission("questionnaires.questionnaires.configurer", Role.ROLE_TS_PILOTAGE);
        Map<String, List<Option>> dimensions = new LinkedHashMap<>();
        dimensions.put("professions", valeurs(contexte, ProfilUtilisateur.REFERENTIEL_DE_LA_PROFESSION));
        dimensions.put("roles", Arrays.stream(Role.values()).map(role -> new Option(role.name(), role.name(), true))
                .toList());
        dimensions.put("services", valeurs(contexte, ReferentielsDeLOrganisation.SERVICE_OFFERT));
        dimensions.put("programmes", valeurs(contexte, ReferentielsDeLOrganisation.PROGRAMME));
        dimensions.put("territoires", organisation.territoires(contexte).stream()
                .map(territoire -> new Option(territoire.code(), territoire.libelle(), territoire.actif())).toList());
        dimensions.put("contextes", valeurs(contexte, ReferentielsDesFormulaires.CONTEXTE_D_INTERVENTION));
        return dimensions;
    }

    /** Fixe la règle d'applicabilité du brouillon; la prochaine publication en hérite. */
    @Journalise(ActeJournalise.CONFIGURER_QUESTIONNAIRE)
    public void rendreApplicable(ContexteAutorisation contexte, String code, Applicabilite applicabilite) {
        exigerConnue(contexte, applicabilite);
        BrouillonQuestionnaire brouillon = depot.brouillon(contexte, code)
                .orElseThrow(() -> new RessourceIntrouvable("Questionnaire introuvable : " + code));
        brouillon.rendreApplicable(applicabilite, contexte.identifiantUtilisateur(), horloge.instant());
        depot.enregistrerBrouillon(brouillon);
    }

    /**
     * Refuse une règle qui nomme un code inconnu de l'établissement. Partagée avec les gabarits de notes
     * (critère 4.9, ADR-0057), ciblés par les mêmes dimensions.
     */
    public void exigerConnue(ContexteAutorisation contexte, Applicabilite applicabilite) {
        Map<String, List<Option>> offertes = dimensions(contexte);
        applicabilite.dimensions().forEach((dimension, codes) -> exigerOffertes(dimension, codes, offertes));
    }

    private static void exigerOffertes(String dimension, Set<String> codes, Map<String, List<Option>> offertes) {
        List<String> connus = offertes.get(dimension).stream().map(Option::code).toList();
        List<String> inconnus = codes.stream().filter(codeNomme -> !connus.contains(codeNomme)).sorted().toList();
        if (!inconnus.isEmpty()) {
            throw new RegleMetierViolee("Valeur(s) inconnue(s) de l'établissement pour « %s » : %s."
                    .formatted(dimension, String.join(", ", inconnus)));
        }
    }

    private List<Option> valeurs(ContexteAutorisation contexte, String type) {
        return referentiels.referentiel(contexte.etablissement(), type).valeurs().stream()
                .map(valeur -> new Option(valeur.code(), valeur.libelles().francais(), valeur.active()))
                .toList();
    }
}
