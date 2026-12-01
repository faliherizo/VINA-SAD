package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Règle conditionnelle portant sur une réponse : ce que l'équipe doit faire quand l'usager répond
 * ceci plutôt que cela.
 *
 * <p>C'est la seconde moitié de « adapter le parcours selon les réponses » (section 10.3). La
 * première — {@link ConditionAffichage} — adapte ce qu'on demande ; celle-ci adapte ce qui
 * <strong>s'ensuit</strong>. Sans elle, une réponse alarmante était enregistrée puis attendait
 * qu'un intervenant ouvre le dossier et la lise : le questionnaire devenait un formulaire d'archive.
 *
 * <p>Elle produit une <strong>tâche</strong>, non une alerte, et la distinction est clinique. Une
 * alerte constate qu'une valeur mesurée est sortie de bornes personnalisées ; une réponse déclarée
 * n'a ni borne ni instrument. En faire une alerte la mêlerait aux dépassements de seuils dans la
 * même file, avec la même urgence apparente, et diluerait les deux. Une tâche dit ce qu'elle est :
 * quelqu'un doit rappeler cet usager.
 *
 * <p>Comme la condition d'affichage, elle est <strong>versionnée avec le questionnaire</strong> :
 * elle référence des codes d'option que seule cette version définit.
 */
public record RegleReponse(String code, String codeQuestion, Set<String> valeursDeclenchantes,
                           String consigne, Duration delai) {

    /** Délai retenu quand l'auteur n'en fixe pas : un rappel le lendemain, pas dans l'heure. */
    public static final Duration DELAI_PAR_DEFAUT = Duration.ofHours(24);

    public RegleReponse {
        if (code == null || !code.matches("^[A-Z0-9][A-Z0-9_-]{1,63}$")) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.code-regle-reponse-majuscules-chiffres-tirets-soulignes",
                    "Le code d'une règle de réponse est en majuscules, chiffres, tirets ou soulignés — « {{code}} » ne convient pas.",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
        if (codeQuestion == null || codeQuestion.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.regle-reponse-designe-toujours-sa-question",
                    "Une règle de réponse désigne toujours sa question.");
        }
        codeQuestion = codeQuestion.trim();
        valeursDeclenchantes = valeursDeclenchantes == null
                ? Set.of()
                : new LinkedHashSet<>(valeursDeclenchantes.stream().map(String::trim)
                        .filter(valeur -> !valeur.isEmpty()).toList());
        if (valeursDeclenchantes.isEmpty()) {
            throw new RegleMetierViolee(
                    "refus.domaine.questionnaire.regle-reponse-attend-moins-reponse-declenchante", "Une règle de réponse attend au moins une réponse déclenchante : sans cela, "
                            + "elle ne se déclencherait jamais et l'auteur la croirait active.");
        }
        if (consigne == null || consigne.isBlank()) {
            // La tâche produite porte cette phrase : sans elle, l'intervenant reçoit « à faire »
            // sans savoir quoi, et la tâche est fermée sans avoir servi.
            throw new RegleMetierViolee(
                    "refus.domaine.questionnaire.regle-reponse-dit-faut-faire-consigne", "Une règle de réponse dit ce qu'il faut faire : la consigne est obligatoire.");
        }
        consigne = consigne.trim();
        if (consigne.length() > 200) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.consigne-regle-reponse-tient-200-caracteres",
                    "La consigne d'une règle de réponse tient en 200 caractères.");
        }
        delai = delai == null ? DELAI_PAR_DEFAUT : delai;
        if (delai.isNegative() || delai.isZero()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.delai-regle-reponse-strictement-positif",
                    "Le délai d'une règle de réponse est strictement positif.");
        }
        if (delai.compareTo(Duration.ofDays(30)) > 0) {
            // Une échéance à plus d'un mois n'est pas un suivi : c'est un oubli programmé.
            throw new RegleMetierViolee("refus.domaine.questionnaire.delai-regle-reponse-depasse-trente-jours",
                    "Le délai d'une règle de réponse ne dépasse pas trente jours.");
        }
    }

    public static RegleReponse siLaReponseEst(String code, String codeQuestion, String valeur,
                                              String consigne) {
        return new RegleReponse(code, codeQuestion, Set.of(valeur), consigne, DELAI_PAR_DEFAUT);
    }

    public boolean seDeclenchePour(Map<String, String> reponses) {
        String reponse = reponses == null ? null : reponses.get(codeQuestion);
        return reponse != null && valeursDeclenchantes.contains(reponse);
    }
}
