package ca.vinaitsolution.telesoin.infrastructure.assistance;

import ca.vinaitsolution.telesoin.domain.assistance.QuestionDUsage;
import ca.vinaitsolution.telesoin.domain.assistance.ReponseDUsage;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Le refus des questions de soin, avant tout guide : local ou confié à un modèle.
 *
 * <p>Un professionnel peut poser une question de soin à un guide d'application — c'est même naturel, puisqu'il l'a sous
 * la main. Y répondre depuis un mode d'emploi serait un avis clinique fondé sur rien : ce guide ne connaît ni la
 * personne, ni son protocole, ni ses seuils.
 *
 * <p>La consigne donnée au modèle le lui interdit aussi, mais un petit modèle la manque parfois (US-651) : ce tri rend
 * le refus certain pour les formulations qu'il connaît, et la question ne part pas. La consigne couvre les autres.
 */
final class TriDesQuestionsDeSoin {

    private static final List<String> MOTS_CLINIQUES = List.of(
            "est-ce grave", "est-ce normal", "dois-je", "faut-il appeler", "diagnostic",
            "traitement", "posologie", "dose", "prescrire", "symptome", "essouffl", "douleur",
            "saturation de", "que faire pour ce patient", "que faire pour cette personne");

    private TriDesQuestionsDeSoin() {
    }

    /** Le refus, si la question porte sur le soin; vide si elle peut être posée au guide. */
    static Optional<ReponseDUsage> refuser(QuestionDUsage question) {
        String texte = normaliser(question.question());
        if (MOTS_CLINIQUES.stream().noneMatch(texte::contains)) {
            return Optional.empty();
        }
        return Optional.of(ReponseDUsage.horsSujetClinique(
                "Je réponds sur l'usage de l'application, non sur le soin. Cette question-là "
                        + "revient au jugement clinique : je ne connais ni la personne, ni son "
                        + "protocole, ni ses seuils."));
    }

    /**
     * Met le texte à plat : minuscules, sans accents.
     *
     * <p>Une question tapée à la hâte entre deux visites porte rarement ses accents, et
     * « échéance » sans accent ne doit pas manquer la section qui l'explique.
     */
    static String normaliser(String texte) {
        return Normalizer.normalize(texte.toLowerCase(Locale.FRENCH), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
    }
}
