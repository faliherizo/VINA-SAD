package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import java.util.List;
import java.util.Optional;

/**
 * Port de rédaction et de publication des questionnaires.
 *
 * <p>Distinct de {@link DepotQuestionnaires}, qui sert la lecture datée au moment où l'usager
 * répond. Même raison que pour les protocoles : l'écran de pilotage ne doit pas ouvrir de chemin
 * d'écriture dans la voie empruntée par les usagers plusieurs fois par jour.
 */
public interface DepotRedactionQuestionnaires {

    void enregistrerBrouillon(BrouillonQuestionnaire brouillon);

    Optional<BrouillonQuestionnaire> brouillon(ContexteAutorisation contexte, String code);

    Page<BrouillonQuestionnaire> brouillons(ContexteAutorisation contexte, Pagination pagination);

    /**
     * Efface le brouillon d'un questionnaire qui n'a jamais été publié (US-608). Un brouillon n'est pas une donnée
     * clinique : aucune réponse ne s'y rattache, aucune version n'en garde la trace.
     */
    void abandonnerBrouillon(ContexteAutorisation contexte, String code);

    void publier(ContexteAutorisation contexte, VersionQuestionnaire version);

    int prochainNumeroDeVersion(ContexteAutorisation contexte, String code);

    List<VersionQuestionnaire> versions(ContexteAutorisation contexte, String code);
}
