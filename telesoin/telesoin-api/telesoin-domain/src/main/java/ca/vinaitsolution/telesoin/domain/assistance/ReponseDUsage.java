package ca.vinaitsolution.telesoin.domain.assistance;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;

/**
 * Réponse du guide de l'application. Trois issues, et trois seulement.
 *
 * <p>La troisième est celle qui compte, et elle n'existe pas dans l'assistant du domicile :
 * <strong>refuser une question de soin</strong>. Un professionnel qui demande « 88 % de saturation,
 * est-ce grave ? » pose une question légitime à laquelle ce guide n'a pas à répondre — il ne
 * connaît ni la personne, ni son protocole, ni ses seuils. Y répondre depuis un mode d'emploi
 * serait un avis clinique fondé sur rien.
 *
 * <p>Comme pour l'assistant du domicile, une réponse <strong>sans source est refusée à la
 * construction</strong> : il n'existe aucun état du programme où le guide puisse en produire une.
 * Ce qu'il ne peut pas rendre ne se corrige pas en aval — il ne se rend pas.
 */
public record ReponseDUsage(String texte, List<String> sources, Issue issue) {

    public enum Issue {
        /** Le mode d'emploi répond, et la réponse cite les sections dont elle est tirée. */
        EXPLIQUEE,
        /** Le mode d'emploi ne dit rien là-dessus. Ne pas savoir se dit. */
        INTROUVABLE,
        /** La question relève du soin, non de l'outil. */
        HORS_SUJET_CLINIQUE,
    }

    public ReponseDUsage {
        if (texte == null || texte.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.assistance.reponse-vide-reponse",
                    "Une réponse vide n'est pas une réponse.");
        }
        sources = sources == null ? List.of() : List.copyOf(sources);
        if (issue == Issue.EXPLIQUEE && sources.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.assistance.explication-cite-sections-mode-emploi-dont-tiree",
                    "Une explication cite les sections du mode d'emploi dont elle est tirée. Sans "
                            + "source, elle est tirée d'ailleurs — c'est-à-dire de rien.");
        }
    }

    public static ReponseDUsage expliquee(String texte, List<String> sources) {
        return new ReponseDUsage(texte, sources, Issue.EXPLIQUEE);
    }

    public static ReponseDUsage introuvable(String texte) {
        return new ReponseDUsage(texte, List.of(), Issue.INTROUVABLE);
    }

    public static ReponseDUsage horsSujetClinique(String texte) {
        return new ReponseDUsage(texte, List.of(), Issue.HORS_SUJET_CLINIQUE);
    }
}
