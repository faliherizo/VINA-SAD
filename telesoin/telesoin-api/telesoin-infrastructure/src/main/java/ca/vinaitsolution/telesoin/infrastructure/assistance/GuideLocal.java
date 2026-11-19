package ca.vinaitsolution.telesoin.infrastructure.assistance;

import ca.vinaitsolution.telesoin.domain.assistance.GuideDeLApplication;
import ca.vinaitsolution.telesoin.domain.assistance.QuestionDUsage;
import ca.vinaitsolution.telesoin.domain.assistance.ReponseDUsage;
import ca.vinaitsolution.telesoin.domain.documentation.SectionDAide;
import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Guide local : le mode d'emploi retrouvé par les mots de la question.
 *
 * <p>Implantation <strong>par défaut</strong>. Elle ne raisonne pas : elle rapproche les mots de la
 * question de ceux des sections, et rend la section la plus proche. Deux exécutions sur la même
 * question produisent le même texte — ce qui la rend vérifiable, et ce qu'un modèle de langage ne
 * garantit pas.
 *
 * <p>Elle ne reformule rien non plus, et c'est délibéré : le mode d'emploi est déjà rédigé pour être
 * lu. Le paraphraser sans le comprendre est le seul moyen de lui faire dire autre chose.
 */
public class GuideLocal implements GuideDeLApplication {

    static final String SIGNATURE =
            "Guide local VINA TÉLÉSOIN v1 — aucune donnée transmise hors du parc";

    /**
     * Mots qui font sortir une question du champ de l'outil.
     *
     * <p>Un professionnel peut poser une question de soin à un guide d'application — c'est même
     * naturel, puisqu'il l'a sous la main. Y répondre depuis un mode d'emploi serait un avis
     * clinique fondé sur rien : ce guide ne connaît ni la personne, ni son protocole, ni ses
     * seuils.
     */
    private static final List<String> MOTS_CLINIQUES = List.of(
            "est-ce grave", "est-ce normal", "dois-je", "faut-il appeler", "diagnostic",
            "traitement", "posologie", "dose", "prescrire", "symptome", "essouffl", "douleur",
            "saturation de", "que faire pour ce patient", "que faire pour cette personne");

    /** Mots vides : ils sont dans toutes les questions, et ne désignent donc aucune section. */
    private static final Set<String> MOTS_VIDES = Set.of(
            "comment", "pour", "avec", "dans", "les", "des", "une", "que", "qui", "quoi", "est",
            "sur", "par", "aux", "ses", "son", "sa", "le", "la", "un", "de", "du", "et", "ou",
            "je", "on", "il", "elle", "faire", "peut", "puis", "quand", "cette", "cet", "ce");

    private static final int LONGUEUR_UTILE = 4;

    @Override
    public String signature() {
        return SIGNATURE;
    }

    @Override
    public boolean transmetHorsDuParc() {
        return false;
    }

    /** Le mode d'emploi retrouvé par les mots de la question : pas un modèle appris. */
    @Override
    public boolean estFondeSurUnModele() {
        return false;
    }

    @Override
    public ReponseDUsage repondre(QuestionDUsage question) {
        String texte = normaliser(question.question());

        // Le tri clinique passe en premier, avant même de chercher si l'on saurait répondre.
        if (MOTS_CLINIQUES.stream().anyMatch(texte::contains)) {
            return ReponseDUsage.horsSujetClinique(
                    "Je réponds sur l'usage de l'application, non sur le soin. Cette question-là "
                            + "revient au jugement clinique : je ne connais ni la personne, ni son "
                            + "protocole, ni ses seuils.");
        }

        Set<String> motsDeLaQuestion = motsUtiles(texte);
        List<SectionDAide> classees = question.modeDEmploi().stream()
                .filter(section -> proximite(section, motsDeLaQuestion) > 0)
                .sorted(Comparator.comparingInt((SectionDAide section) ->
                        proximite(section, motsDeLaQuestion)).reversed())
                .limit(2)
                .toList();

        if (classees.isEmpty()) {
            return ReponseDUsage.introuvable(
                    "Le mode d'emploi ne dit rien là-dessus. Votre pilote clinique ou votre "
                            + "administratrice sauront ; je préfère vous y renvoyer que de "
                            + "répondre de travers.");
        }

        return ReponseDUsage.expliquee(
                classees.stream()
                        .map(section -> section.titre() + "\n" + section.contenu())
                        .collect(Collectors.joining("\n\n")),
                classees.stream().map(SectionDAide::titre).toList());
    }

    /** Nombre de mots de la question que la section emploie. Grossier, et suffisant. */
    private static int proximite(SectionDAide section, Set<String> motsDeLaQuestion) {
        String matiere = normaliser(section.titre() + ' ' + section.contenu());
        return (int) motsDeLaQuestion.stream().filter(matiere::contains).count();
    }

    private static Set<String> motsUtiles(String texte) {
        return java.util.Arrays.stream(texte.split("[^a-z0-9]+"))
                .filter(mot -> mot.length() >= LONGUEUR_UTILE)
                .filter(mot -> !MOTS_VIDES.contains(mot))
                .collect(Collectors.toSet());
    }

    /**
     * Met le texte à plat : minuscules, sans accents.
     *
     * <p>Une question tapée à la hâte entre deux visites porte rarement ses accents, et
     * « échéance » sans accent ne doit pas manquer la section qui l'explique.
     */
    private static String normaliser(String texte) {
        return Normalizer.normalize(texte.toLowerCase(Locale.FRENCH), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
    }
}
