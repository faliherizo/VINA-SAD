package ca.vinaitsolution.telesoin.domain.assistance;

import ca.vinaitsolution.telesoin.domain.documentation.SectionDAide;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;

/**
 * Ce que le guide de l'application reçoit : une question sur l'outil, et le mode d'emploi.
 *
 * <p><strong>Aucun dossier, jamais.</strong> Ce n'est pas une consigne mais une propriété de cette
 * structure : elle n'a aucun champ où en mettre. Un guide qui ne peut pas recevoir de renseignement
 * de santé ne peut pas en divulguer, et cela ne dépend d'aucune vigilance à l'exécution.
 *
 * <p>C'est ce qui distingue ce guide de l'assistant du domicile, et ce qui le rend
 * <strong>ouvrable à l'équipe soignante</strong> : « comment escalader une alerte » n'est pas une
 * question clinique, et n'appelle donc ni consentement ni titre d'accès.
 *
 * @param question       ce que la personne demande
 * @param metierDemandeur son métier, qui oriente la réponse sans décider d'un droit
 * @param modeDEmploi    les sections d'aide que le guide peut citer, et rien d'autre
 */
public record QuestionDUsage(String question, String metierDemandeur,
                             List<SectionDAide> modeDEmploi, Instant maintenant) {

    /** Au-delà, ce n'est plus une question sur l'outil : c'est un récit qui appelle une personne. */
    public static final int LONGUEUR_MAXIMALE = 500;

    public QuestionDUsage {
        if (question == null || question.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.assistance.question-obligatoire",
                    "La question est obligatoire.");
        }
        question = question.trim();
        if (question.length() > LONGUEUR_MAXIMALE) {
            throw new RegleMetierViolee("refus.domaine.assistance.question-depasse-caracteres-adressez-plutot-votre-pilote",
                    "La question dépasse {{longueurMaximale}} caractères : adressez-la plutôt à votre pilote.",
                    ParametreDeRefus.texte("longueurMaximale", String.valueOf(LONGUEUR_MAXIMALE)));
        }
        if (maintenant == null) {
            throw new RegleMetierViolee("refus.domaine.assistance.instant-question-obligatoire",
                    "L'instant de la question est obligatoire.");
        }
        modeDEmploi = modeDEmploi == null ? List.of() : List.copyOf(modeDEmploi);
    }
}
