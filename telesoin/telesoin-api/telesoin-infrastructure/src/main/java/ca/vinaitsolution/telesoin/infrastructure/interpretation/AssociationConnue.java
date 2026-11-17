package ca.vinaitsolution.telesoin.infrastructure.interpretation;

import java.util.List;

/**
 * Table déclarée des rapprochements que le rédacteur local sait faire.
 *
 * <p>Le rédacteur local ne raisonne pas : il applique cette table, et rien d'autre. La rendre
 * explicite est ce qui la distingue d'une génération de texte — chaque piste qu'il propose est
 * traçable jusqu'à une ligne d'énumération, relisable par le pilotage clinique, et modifiable par un
 * changement de code revu et testé. Une piste qui n'y figure pas ne sera jamais produite.
 *
 * <p>La certitude déclarée est volontairement faible : deux signes concordants sur quatorze jours
 * évoquent, ils n'établissent pas. Les éléments à vérifier sont ceux qu'un examen clinique tranche.
 */
enum AssociationConnue {

    EXACERBATION_RESPIRATOIRE(
            "Piste d'exacerbation respiratoire",
            "Saturation en oxygène",
            List.of("essouffl", "dyspn", "souffle"),
            "Des relevés de saturation sous le plancher du protocole coïncident avec un "
                    + "essoufflement déclaré au questionnaire sur la même période.",
            List.of("auscultation pulmonaire",
                    "couleur et volume des expectorations",
                    "température corporelle",
                    "recours récent à la médication de secours")),

    RETENTION_HYDRIQUE(
            "Piste de rétention hydrique",
            "Poids",
            List.of("enfl", "œdèm", "oedem", "jambe", "cheville"),
            "Une hausse de poids sur quelques jours coïncide avec un gonflement déclaré au "
                    + "questionnaire.",
            List.of("recherche d'œdème des membres inférieurs",
                    "tension artérielle couchée et debout",
                    "observance du traitement diurétique",
                    "apport hydrique et sodé des derniers jours")),

    DESEQUILIBRE_GLYCEMIQUE(
            "Piste de déséquilibre glycémique",
            "Glycémie capillaire",
            List.of("soif", "urin", "fatigue", "vision"),
            "Des glycémies hors des bornes du protocole coïncident avec un symptôme déclaré au "
                    + "questionnaire sur la même période.",
            List.of("horaire réel des prises alimentaires",
                    "observance et technique d'injection",
                    "recherche de cétones si la glycémie demeure élevée"));

    private final String intitule;
    private final String parametre;
    private final List<String> motsDesSymptomes;
    private final String raisonnement;
    private final List<String> elementsAVerifier;

    AssociationConnue(String intitule, String parametre, List<String> motsDesSymptomes,
                      String raisonnement, List<String> elementsAVerifier) {
        this.intitule = intitule;
        this.parametre = parametre;
        this.motsDesSymptomes = List.copyOf(motsDesSymptomes);
        this.raisonnement = raisonnement;
        this.elementsAVerifier = List.copyOf(elementsAVerifier);
    }

    String intitule() {
        return intitule;
    }

    String parametre() {
        return parametre;
    }

    String raisonnement() {
        return raisonnement;
    }

    List<String> elementsAVerifier() {
        return elementsAVerifier;
    }

    /**
     * Le texte d'une question ou d'une réponse évoque-t-il le symptôme attendu ?
     *
     * <p>Comparaison sur des racines et sans accent : « essoufflé », « essoufflement » et
     * « Essouffle-t-elle » doivent se reconnaître, sans qu'il faille énumérer les formes. La
     * grossièreté du procédé est assumée — c'est un repli, et il est signé comme tel.
     */
    boolean evoqueLeSymptome(String texte) {
        String normalise = normaliser(texte);
        return motsDesSymptomes.stream().anyMatch(mot -> normalise.contains(normaliser(mot)));
    }

    private static String normaliser(String texte) {
        if (texte == null) {
            return "";
        }
        return java.text.Normalizer.normalize(texte.toLowerCase(java.util.Locale.FRENCH),
                        java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
    }
}
