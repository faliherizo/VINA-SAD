package ca.vinaitsolution.telesoin.domain.assistance;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;

/**
 * Ce que l'assistant rend à une question posée depuis le domicile.
 *
 * <p>Deux issues, et deux seulement. Soit l'assistant <strong>répond</strong>, et il dit alors sur
 * quoi il s'appuie ; soit il <strong>oriente vers l'équipe</strong>, et il dit pourquoi. Il n'existe
 * pas de troisième forme — pas de « voici ce que je crois », pas de réponse sans source. C'est ce
 * qui distingue un guide d'un avis médical, et cette distinction ne peut pas dépendre de la
 * prudence du texte engendré : elle est portée par le type.
 *
 * <p><strong>L'assistant ne donne aucun conseil clinique.</strong> Il explique à une personne ce
 * qu'elle a déjà dans son dossier — quand est sa prochaine mesure, ce que son équipe lui a écrit,
 * ce que dit la fiche qu'on lui a remise, comment se servir de l'application. Tout ce qui touche à
 * son état, à un symptôme, à un traitement va à l'équipe. Un assistant qui rassurerait une personne
 * essoufflée à trois heures du matin ferait exactement le contraire de ce qu'un télésuivi sert à
 * faire.
 */
public record ReponseAssistant(String texte, List<String> sources, boolean orienteVersLEquipe,
                               String motifDOrientation, String messageProposeALEquipe) {

    /** Longueur au-delà de laquelle une réponse cesse d'être lue par qui la reçoit. */
    public static final int LONGUEUR_MAXIMALE = 1200;

    public ReponseAssistant {
        if (texte == null || texte.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.assistance.reponse-assistant-porte-toujours-texte",
                    "Une réponse d'assistant porte toujours un texte.");
        }
        if (texte.length() > LONGUEUR_MAXIMALE) {
            throw new RegleMetierViolee("refus.domaine.assistance.reponse-depasse-caracteres-serait-lue",
                    "La réponse dépasse {{longueurMaximale}} caractères : elle ne serait pas lue.",
                    ParametreDeRefus.texte("longueurMaximale", String.valueOf(LONGUEUR_MAXIMALE)));
        }
        sources = sources == null ? List.of() : List.copyOf(sources);

        if (orienteVersLEquipe) {
            if (motifDOrientation == null || motifDOrientation.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.assistance.orientation-vers-equipe-dit-toujours-pourquoi-sans",
                        "Une orientation vers l'équipe dit toujours pourquoi : sans motif, la "
                                + "personne croit qu'on l'éconduit.");
            }
        } else {
            /*
             * Répondre sans source est interdit, et c'est la règle centrale de cet objet.
             *
             * Un assistant qui répond de mémoire répond avec ce qu'un modèle a lu ailleurs, sur
             * d'autres personnes. La question posée porte sur *ce* dossier ; la réponse doit venir
             * de *ce* dossier, et pouvoir être retrouvée par qui la relit.
             */
            if (sources.isEmpty()) {
                throw new RegleMetierViolee("refus.domaine.assistance.reponse-sans-source-reponse-doit-nommer-quoi",
                        "Une réponse sans source n'est pas une réponse : elle doit nommer ce sur "
                                + "quoi elle s'appuie, ou orienter vers l'équipe.");
            }
            if (motifDOrientation != null && !motifDOrientation.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.assistance.motif-orientation-sans-orientation-contredit",
                        "Un motif d'orientation sans orientation se contredit.");
            }
        }
    }

    @Override
    public List<String> sources() {
        return List.copyOf(sources);
    }

    /** Réponse appuyée sur le dossier de la personne. */
    public static ReponseAssistant appuyee(String texte, List<String> sources) {
        return new ReponseAssistant(texte, sources, false, null, null);
    }

    /**
     * Orientation vers l'équipe, avec un message déjà rédigé.
     *
     * <p>Le message proposé n'est pas un ornement : une personne qui vient de formuler sa question
     * à l'assistant n'a pas envie de la réécrire pour l'équipe. La lui faire retaper est le moment
     * précis où elle renonce — et une question sur un essoufflement qui ne part jamais est
     * exactement celle qu'il fallait recevoir.
     */
    public static ReponseAssistant versLEquipe(String texte, String motif, String messagePropose) {
        return new ReponseAssistant(texte, List.of(), true, motif, messagePropose);
    }
}
