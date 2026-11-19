package ca.vinaitsolution.telesoin.infrastructure.assistance;

import ca.vinaitsolution.telesoin.domain.assistance.AssistantConversationnel;
import ca.vinaitsolution.telesoin.domain.assistance.QuestionDuDomicile;
import ca.vinaitsolution.telesoin.domain.assistance.QuestionDuDomicile.ElementDuDossier;
import ca.vinaitsolution.telesoin.domain.assistance.ReponseAssistant;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

/**
 * Assistant local : aucune donnée ne sort du parc informatique.
 *
 * <p>Implémentation <strong>par défaut</strong>, comme pour l'aide à l'interprétation. Un
 * établissement doit pouvoir offrir cette fonction sans qu'aucun renseignement de santé ne transite
 * par un tiers ; l'assistant distant s'active par configuration, jamais implicitement.
 *
 * <p>Il ne raisonne pas : il reconnaît un petit nombre de questions à leurs mots, et répond depuis
 * le dossier qu'on lui a remis. Deux exécutions sur les mêmes données produisent le même texte — ce
 * qui le rend vérifiable, et ce qu'un modèle de langage ne garantit pas.
 *
 * <p><strong>Son défaut est d'orienter vers l'équipe</strong>, non de tenter une réponse. Un
 * assistant local qui broderait sur ce qu'il n'a pas compris serait plus dangereux qu'utile : ici,
 * ne pas savoir se dit, et la question part à qui saura.
 */
public class AssistantLocal implements AssistantConversationnel {

    static final String SIGNATURE =
            "Assistant local VINA TÉLÉSOIN v1 — aucune donnée transmise hors du parc";

    /**
     * Mots qui font sortir une question du champ de l'assistant.
     *
     * <p>Volontairement large, et assumé comme tel : orienter vers l'équipe une question qu'on
     * aurait pu traiter coûte à la personne une attente ; répondre soi-même à une question
     * clinique lui coûte potentiellement beaucoup plus. Le déséquilibre commande de trop orienter
     * plutôt que trop peu.
     */
    private static final List<String> MOTS_CLINIQUES = List.of(
            "essouffl", "douleur", "mal ", "j'ai mal", "fievre", "fivre", "respir", "etouff",
            "poitrine", "coeur", "palpitation", "vertige", "malaise", "saigne", "gonfl", "oedeme",
            "medicament", "dose", "pilule", "comprime", "arreter mon", "effet secondaire",
            "urgence", "hopital", "ambulance", "inquiet", "inquiete", "peur", "grave", "normal",
            "dois-je", "est-ce que je devrais", "que faire");

    private static final List<String> MOTS_DE_MESURE = List.of(
            "prochaine mesure", "quand", "heure", "a faire", "attendu", "prendre ma",
            "aujourd'hui", "rappel", "en retard", "oublie");

    private static final List<String> MOTS_DE_FICHE = List.of(
            "fiche", "document", "conseil", "explication", "comment faire", "brochure", "lecture");

    @Override
    public String signature() {
        return SIGNATURE;
    }

    @Override
    public boolean transmetHorsDuParc() {
        return false;
    }

    /** Des règles déclarées, relisibles ligne par ligne : pas un modèle appris. */
    @Override
    public boolean estFondeSurUnModele() {
        return false;
    }

    @Override
    public ReponseAssistant repondre(QuestionDuDomicile question) {
        String texte = normaliser(question.question());

        /*
         * Le tri clinique passe en premier, avant même de regarder si l'on saurait répondre.
         *
         * Une question peut porter à la fois sur l'horaire et sur un symptôme — « dois-je quand
         * même prendre ma mesure, je suis essoufflée ? ». Répondre d'abord sur l'horaire ferait
         * passer le symptôme à la trappe, alors que c'est lui qui compte.
         */
        if (contientUnDe(texte, MOTS_CLINIQUES)) {
            return ReponseAssistant.versLEquipe(
                    "Cette question demande l'avis de votre équipe de soins, et je ne peux pas y "
                            + "répondre à sa place. Je peux lui transmettre votre message tout de "
                            + "suite.",
                    "la question porte sur votre état de santé",
                    question.question());
        }

        if (contientUnDe(texte, MOTS_DE_MESURE)) {
            List<ElementDuDossier> mesures = elementsDe(question, "vos mesures attendues");
            if (!mesures.isEmpty()) {
                return ReponseAssistant.appuyee(
                        "Voici ce qui est attendu de vous :\n"
                                + mesures.stream().map(element -> "• " + element.contenu())
                                        .reduce((un, autre) -> un + "\n" + autre).orElse(""),
                        List.of("vos mesures attendues"));
            }
            return ReponseAssistant.appuyee(
                    "Rien n'est attendu de vous pour le moment. Votre équipe vous préviendra "
                            + "lorsqu'une mesure sera à prendre.",
                    List.of("vos mesures attendues"));
        }

        if (contientUnDe(texte, MOTS_DE_FICHE)) {
            List<ElementDuDossier> fiches = question.dossier().stream()
                    .filter(element -> element.source().startsWith("la fiche"))
                    .toList();
            if (!fiches.isEmpty()) {
                ElementDuDossier derniere = fiches.getFirst();
                return ReponseAssistant.appuyee(
                        "La dernière fiche qui vous a été remise est " + derniere.source()
                                + ". Vous la retrouvez dans l'onglet « Mes fiches ».",
                        List.of(derniere.source()));
            }
        }

        // Ne pas savoir se dit. Broder serait le seul vrai défaut de cette implantation.
        return ReponseAssistant.versLEquipe(
                "Je n'ai pas compris votre question, et je préfère vous adresser à votre équipe "
                        + "plutôt que de vous répondre de travers.",
                "la question sort de ce que je sais traiter",
                question.question());
    }

    private static List<ElementDuDossier> elementsDe(QuestionDuDomicile question, String source) {
        return question.dossier().stream()
                .filter(element -> element.source().equals(source))
                .toList();
    }

    /**
     * Met le texte à plat : minuscules, sans accents.
     *
     * <p>Une personne âgée qui écrit au clavier d'un téléphone met rarement les accents, et
     * « essoufflée » sans accent ne doit pas échapper au tri clinique. C'est le genre de détail
     * dont dépend, ici, le fait qu'un symptôme parvienne ou non à l'équipe.
     */
    private static String normaliser(String texte) {
        return Normalizer.normalize(texte.toLowerCase(Locale.FRENCH), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
    }

    private static boolean contientUnDe(String texte, List<String> motifs) {
        return motifs.stream().anyMatch(texte::contains);
    }
}
