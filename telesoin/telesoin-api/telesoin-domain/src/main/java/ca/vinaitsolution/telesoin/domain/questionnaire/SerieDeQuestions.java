package ca.vinaitsolution.telesoin.domain.questionnaire;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Séries de questions prêtes à l'emploi, proposées au pilote clinique comme point de départ.
 *
 * <p>L'avis exige la configuration « sans programmation ». Un éditeur vide la permet en théorie et
 * la décourage en pratique : devant une page blanche, un pilote clinique recopie le questionnaire
 * papier du service, avec ses ambiguïtés, et deux établissements produisent deux questionnaires que
 * l'évaluation ne pourra pas comparer. Un catalogue de séries donne une base commune que chacun
 * ajuste, ce qui est très différent d'une base imposée.
 *
 * <p>Le modèle reprend celui du <em>filtre d'orientation</em> du socle existant : une question
 * courte, un texte d'aide facultatif, et des options en couple code/libellé — le code part à
 * l'analyse, le libellé s'adresse à l'usager. Les séries ci-dessous couvrent les clientèles visées
 * par l'avis : maladie pulmonaire obstructive chronique, insuffisance cardiaque, suivi post-hospitalisation,
 * douleur et santé mentale.
 *
 * <p>Ces séries sont un <strong>point de départ, pas un instrument validé</strong>. Elles ne portent
 * ni score, ni seuil, ni interprétation automatique : présenter comme validé ce qui ne l'est pas
 * ferait fonder des décisions cliniques sur une apparence de rigueur.
 */
public enum SerieDeQuestions {

    MPOC_SYMPTOMES("MPOC-SYMPTOMES", "Suivi quotidien — maladie pulmonaire obstructive chronique",
            "Trois questions courtes, posées chaque matin. Elles cherchent le changement par "
                    + "rapport à l'ordinaire de l'usager, non une valeur absolue : c'est l'écart qui "
                    + "annonce l'exacerbation.",
            List.of(
                    new Question("ESSOUFFLEMENT", "Votre essoufflement aujourd'hui",
                            "Comparez à une journée habituelle pour vous, non à ce que vous pouviez "
                                    + "faire il y a un an.",
                            TypeQuestion.ECHELLE,
                            List.of(new Choix("HABITUEL", "Comme d'habitude"),
                                    new Choix("UN_PEU_PLUS", "Un peu plus"),
                                    new Choix("BEAUCOUP_PLUS", "Beaucoup plus")),
                            true),
                    new Question("SECRETIONS", "Vos sécrétions ont-elles changé de couleur ?",
                            "Un passage au jaune ou au vert est ce qui nous intéresse.",
                            TypeQuestion.OUI_NON, List.of(), true),
                    new Question("EFFORT", "Avez-vous dû réduire vos activités aujourd'hui ?",
                            null, TypeQuestion.OUI_NON, List.of(), true))),

    INSUFFISANCE_CARDIAQUE("IC-SYMPTOMES", "Suivi quotidien — insuffisance cardiaque",
            "Quatre questions ciblant la rétention d'eau et la tolérance à l'effort, qui précèdent "
                    + "de plusieurs jours une décompensation.",
            List.of(
                    new Question("OEDEME", "Vos jambes ou vos chevilles sont-elles plus enflées ?",
                            "Regardez la marque laissée par vos chaussettes en fin de journée.",
                            TypeQuestion.OUI_NON, List.of(), true),
                    new Question("ESSOUFFLEMENT_COUCHE",
                            "Avez-vous eu besoin de plus d'oreillers pour dormir ?",
                            "Un oreiller de plus que d'habitude compte.",
                            TypeQuestion.OUI_NON, List.of(), true),
                    new Question("FATIGUE", "Votre fatigue aujourd'hui", null, TypeQuestion.ECHELLE,
                            List.of(new Choix("HABITUELLE", "Comme d'habitude"),
                                    new Choix("PLUS_MARQUEE", "Plus marquée"),
                                    new Choix("EPUISEMENT", "Épuisement")),
                            true),
                    new Question("MEDICAMENTS", "Avez-vous pris tous vos médicaments hier ?",
                            "Répondez « non » même s'il n'en manquait qu'un : c'est utile à savoir, "
                                    + "et cela ne vous sera pas reproché.",
                            TypeQuestion.OUI_NON, List.of(), true))),

    RETOUR_A_DOMICILE("RETOUR-DOMICILE", "Suivi de retour à domicile",
            "Posée les premiers jours après une hospitalisation, cette série cherche ce qui fait "
                    + "revenir un usager à l'urgence : un médicament mal compris, un rendez-vous "
                    + "manqué, une aide qui n'est pas venue.",
            List.of(
                    new Question("MEDICAMENTS_COMPRIS",
                            "Comprenez-vous à quoi servent vos nouveaux médicaments ?",
                            null, TypeQuestion.OUI_NON, List.of(), true),
                    new Question("RENDEZ_VOUS", "Avez-vous un rendez-vous de suivi prévu ?",
                            null, TypeQuestion.OUI_NON, List.of(), true),
                    new Question("AIDE_A_DOMICILE",
                            "L'aide prévue à domicile est-elle venue comme convenu ?",
                            "Répondez « non » si personne n'est venu, ou si l'aide n'a pas pu faire "
                                    + "ce qui était prévu.",
                            TypeQuestion.OUI_NON, List.of(), true),
                    new Question("INQUIETUDE", "Qu'est-ce qui vous inquiète le plus aujourd'hui ?",
                            "Facultatif. Écrivez-le dans vos mots.",
                            TypeQuestion.TEXTE, List.of(), false))),

    DOULEUR("DOULEUR", "Suivi de la douleur",
            "Intensité, retentissement et soulagement. Trois questions plutôt qu'une seule note : "
                    + "une douleur à 7 qui n'empêche rien et une douleur à 5 qui empêche de dormir "
                    + "n'appellent pas la même réponse.",
            List.of(
                    new Question("INTENSITE", "Votre douleur en ce moment, de 0 à 10",
                            "0 signifie aucune douleur, 10 la pire douleur imaginable.",
                            TypeQuestion.NUMERIQUE, List.of(), true),
                    new Question("RETENTISSEMENT",
                            "Votre douleur vous a-t-elle empêché de faire quelque chose aujourd'hui ?",
                            null, TypeQuestion.ECHELLE,
                            List.of(new Choix("AUCUN", "Pas du tout"),
                                    new Choix("PARTIEL", "Un peu"),
                                    new Choix("MAJEUR", "Beaucoup")),
                            true),
                    new Question("SOULAGEMENT", "Vos médicaments contre la douleur vous soulagent-ils ?",
                            null, TypeQuestion.ECHELLE,
                            List.of(new Choix("BIEN", "Bien"),
                                    new Choix("PARTIELLEMENT", "Partiellement"),
                                    new Choix("PAS_DU_TOUT", "Pas du tout"),
                                    new Choix("SANS_OBJET", "Je n'en prends pas")),
                            true))),

    HUMEUR_ET_ISOLEMENT("HUMEUR", "Humeur et isolement",
            "Deux questions sur le moral et une sur l'entourage. L'isolement est un facteur de "
                    + "réhospitalisation aussi net que bien des paramètres physiologiques, et il ne "
                    + "se mesure par aucun appareil.",
            List.of(
                    new Question("MORAL", "Comment vous sentez-vous ces jours-ci ?",
                            null, TypeQuestion.ECHELLE,
                            List.of(new Choix("BIEN", "Plutôt bien"),
                                    new Choix("MOYEN", "Ni bien ni mal"),
                                    new Choix("DIFFICILE", "Plutôt difficile")),
                            true),
                    new Question("INTERET",
                            "Avez-vous encore du plaisir à faire ce que vous aimez ?",
                            null, TypeQuestion.OUI_NON, List.of(), true),
                    new Question("CONTACT", "Avez-vous parlé à quelqu'un hier ?",
                            "Un appel téléphonique compte.",
                            TypeQuestion.OUI_NON, List.of(), true)));

    private final String codeSuggere;
    private final String titre;
    private final String intention;
    private final List<Question> questions;

    SerieDeQuestions(String codeSuggere, String titre, String intention, List<Question> questions) {
        this.codeSuggere = codeSuggere;
        this.titre = titre;
        this.intention = intention;
        this.questions = List.copyOf(questions);
    }

    public String codeSuggere() {
        return codeSuggere;
    }

    public String titre() {
        return titre;
    }

    /** Ce que la série cherche à repérer — la seule chose qui permette de choisir entre deux séries. */
    public String intention() {
        return intention;
    }

    public List<Question> questions() {
        return questions;
    }

    public static Optional<SerieDeQuestions> parCode(String code) {
        return Arrays.stream(values())
                .filter(serie -> serie.codeSuggere.equalsIgnoreCase(code))
                .findFirst();
    }
}
