package ca.vinaitsolution.telesoin.domain.assistance;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;

/**
 * Ce que l'assistant reçoit : une question, et le dossier de la personne qui la pose.
 *
 * <p>Assemblé par la couche application, jamais lu par l'adaptateur lui-même — même principe que
 * {@code DonneesAInterpreter}. L'adaptateur ne connaît aucun dépôt : il ne peut donc pas aller
 * chercher ce qu'on ne lui a pas donné, et le périmètre de ce qui sort de la plateforme se lit dans
 * ce seul fichier.
 *
 * <p><strong>Aucun identifiant direct.</strong> Ni nom, ni numéro d'assurance maladie, ni
 * identifiant technique : l'assistant répond à « ma prochaine mesure » sans savoir de qui il s'agit.
 * Un modèle distant reçoit donc des renseignements de santé — c'est déjà beaucoup, et c'est ce que
 * le consentement autorise explicitement — mais jamais de quoi les rattacher à une personne.
 */
public record QuestionDuDomicile(String question, String codeProtocole, String roleDuDemandeur,
                                 List<ElementDuDossier> dossier, Instant maintenant) {

    /** Au-delà, ce n'est plus une question mais un récit : l'équipe le lira mieux qu'un modèle. */
    public static final int LONGUEUR_MAXIMALE = 500;

    /**
     * Un élément que la personne a déjà sous les yeux dans l'application.
     *
     * <p>{@code source} est ce que la réponse citera : « votre mesure de ce matin », « la fiche
     * remise le 3 mars ». Elle doit se reconnaître à l'écran, sinon citer ne sert à rien.
     */
    public record ElementDuDossier(String source, String contenu) {

        public ElementDuDossier {
            if (source == null || source.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.assistance.element-dossier-porte-toujours-source",
                        "Un élément du dossier porte toujours sa source.");
            }
            if (contenu == null || contenu.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.assistance.element-dossier-porte-toujours-contenu",
                        "Un élément du dossier porte toujours un contenu.");
            }
        }
    }

    public QuestionDuDomicile {
        if (question == null || question.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.assistance.question-obligatoire",
                    "La question est obligatoire.");
        }
        question = question.trim();
        if (question.length() > LONGUEUR_MAXIMALE) {
            throw new RegleMetierViolee("refus.domaine.assistance.question-depasse-caracteres-adressez-plutot-votre-equipe",
                    "La question dépasse {{longueurMaximale}} caractères : adressez-la plutôt à votre équipe.",
                    ParametreDeRefus.texte("longueurMaximale", String.valueOf(LONGUEUR_MAXIMALE)));
        }
        if (maintenant == null) {
            throw new RegleMetierViolee("refus.domaine.assistance.instant-question-obligatoire",
                    "L'instant de la question est obligatoire.");
        }
        dossier = dossier == null ? List.of() : List.copyOf(dossier);
    }

    @Override
    public List<ElementDuDossier> dossier() {
        return List.copyOf(dossier);
    }
}
