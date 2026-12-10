package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.MotifDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Résultat de l'évaluation d'une saisie contre une version de formulaire (lot A3, ADR-0032) :
 * ce qui est posé, ce qui est retenu — calculs compris —, et ce qui ne va pas.
 *
 * <p>L'écran calcule la même chose, avec le même algorithme, pour guider la saisie; le serveur la
 * refait toujours, et c'est la sienne qui fait foi.
 *
 * @param retenues    réponses conservées : les réponses posées, nettoyées, et les valeurs calculées
 * @param posees      clés posées dans l'ordre de présentation ({@code CODE}, ou {@code CODE[n]} dans
 *                    un groupe répétable)
 * @param occurrences nombre d'occurrences de chaque section répétable
 * @param anomalies   ce qui empêche d'enregistrer la saisie comme fiche
 */
public record EvaluationDuFormulaire(Map<String, String> retenues, List<String> posees,
                                     Map<String, Integer> occurrences, List<Anomalie> anomalies) {

    public static final String MANQUANTE = "MANQUANTE";
    public static final String IRRECEVABLE = "IRRECEVABLE";
    public static final String HORS_PARCOURS = "HORS_PARCOURS";
    public static final String INCONNUE = "INCONNUE";
    public static final String VALIDATION = "VALIDATION";

    public EvaluationDuFormulaire {
        retenues = Map.copyOf(retenues);
        posees = List.copyOf(posees);
        occurrences = Map.copyOf(occurrences);
        anomalies = List.copyOf(anomalies);
    }

    /**
     * Ce qui empêche d'enregistrer, rattaché à une clé de réponse : c'est sous ce champ que l'écran
     * affiche le message, relié par {@code aria-describedby}.
     *
     * @param nature  {@link #MANQUANTE}, {@link #IRRECEVABLE}, {@link #HORS_PARCOURS}, {@link #INCONNUE}
     *                ou {@link #VALIDATION}
     * @param code    code de la validation croisée en cause, ou code de la question
     * @param motif   ce qu'il faut corriger, sous une forme traduisible (critère 1.2, ADR-0123, US-604) : le
     *                refus d'une fiche le cite dans la langue de la requête
     */
    public record Anomalie(String cle, String nature, String code, MotifDeRefus motif) {

        /** Le message d'une validation croisée, tel que l'administration l'a saisi : il ne se traduit pas. */
        public static Anomalie deValidation(String cle, String code, String message) {
            return new Anomalie(cle, VALIDATION, code, MotifDeRefus.de("refus.domaine.questionnaire.anomalie.validation",
                    "{{message}}", ParametreDeRefus.texte("message", message)));
        }

        /** Ce qu'il faut corriger, en français. */
        public String message() {
            return motif.enFrancais();
        }
    }

    public boolean estValide() {
        return anomalies.isEmpty();
    }

    /**
     * Refuse une saisie qui n'est pas complète et cohérente.
     *
     * <p>Les obligations manquantes sont regroupées dans la phrase que le moteur d'origine emploie
     * déjà; les autres anomalies suivent, chacune avec son message. Ces messages-là, rédigés par
     * l'évaluateur pour s'afficher sous leur champ, sont cités en paramètre {@code {{anomalies}}} avec
     * leur propre clé : la frontière traduit la phrase qui les encadre et chacun d'eux (ADR-0123, US-604);
     * seul le message d'une validation croisée, saisi par l'administration, reste tel quel.
     */
    public void exigerValide() {
        if (estValide()) {
            return;
        }
        String manquantes = anomalies.stream().filter(anomalie -> anomalie.nature().equals(MANQUANTE))
                .map(Anomalie::cle).collect(Collectors.joining(", "));
        List<MotifDeRefus> autres = anomalies.stream().filter(anomalie -> !anomalie.nature().equals(MANQUANTE))
                .map(Anomalie::motif).toList();
        if (manquantes.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.saisie-incoherente", "{{anomalies}}",
                    ParametreDeRefus.motifs("anomalies", autres));
        }
        if (autres.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.reponses-obligatoires-manquantes",
                    "Réponse incomplète : question(s) obligatoire(s) sans réponse — {{manquantes}}.",
                    ParametreDeRefus.texte("manquantes", manquantes));
        }
        throw new RegleMetierViolee("refus.domaine.questionnaire.reponses-obligatoires-manquantes-et-incoherences",
                "Réponse incomplète : question(s) obligatoire(s) sans réponse — {{manquantes}}. {{anomalies}}",
                ParametreDeRefus.texte("manquantes", manquantes), ParametreDeRefus.motifs("anomalies", autres));
    }
}
