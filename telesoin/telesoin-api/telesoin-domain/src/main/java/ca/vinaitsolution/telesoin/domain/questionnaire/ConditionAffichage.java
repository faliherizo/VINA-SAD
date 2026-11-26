package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Condition d'affichage d'une question : elle n'est posée que si une réponse antérieure l'appelle.
 *
 * <p>C'est ce que la section 10.3 de l'avis nomme <em>adapter le parcours selon les réponses</em>.
 * L'enjeu n'est pas la commodité : un questionnaire qui pose les mêmes vingt questions à tout le
 * monde n'est pas rempli. Pour un usager âgé, chaque question sans objet est une occasion
 * d'abandonner, et une question sans objet à laquelle il répond quand même est une donnée fausse.
 *
 * <p>La condition est <strong>déclarative</strong> et porte sur des <strong>codes d'option</strong>,
 * jamais sur des libellés : reformuler « Beaucoup plus » en « Nettement plus » ne doit pas rompre le
 * parcours. Elle est en outre <strong>versionnée avec le questionnaire</strong>, puisqu'elle
 * référence des codes que seule cette version définit.
 *
 * <p>Un seul sens de dépendance est admis : vers l'<strong>amont</strong>. Une question qui
 * dépendrait d'une réponse ultérieure ne pourrait jamais être affichée ; la validation le refuse à
 * l'écriture plutôt que de laisser découvrir, en production, un questionnaire dont une partie ne
 * s'affiche jamais.
 */
public record ConditionAffichage(String codeQuestion, Set<String> valeursAttendues) {

    public ConditionAffichage {
        if (codeQuestion == null || codeQuestion.isBlank()) {
            throw new RegleMetierViolee(
                    "refus.domaine.questionnaire.condition-affichage-designe-toujours-question", "Une condition d'affichage désigne toujours la question dont elle dépend.");
        }
        codeQuestion = codeQuestion.trim();
        valeursAttendues = valeursAttendues == null
                ? Set.of()
                : new LinkedHashSet<>(valeursAttendues.stream().map(String::trim)
                        .filter(valeur -> !valeur.isEmpty()).toList());
        if (valeursAttendues.isEmpty()) {
            // Une condition sans valeur attendue ne serait jamais satisfaite : la question ne
            // s'afficherait jamais, et l'auteur croirait l'avoir ajoutée.
            throw new RegleMetierViolee(
                    "refus.domaine.questionnaire.condition-affichage-attend-moins-reponse", "Une condition d'affichage attend au moins une réponse déclenchante.");
        }
    }

    /** Condition sur une réponse unique — la forme courante. */
    public static ConditionAffichage siLaReponseEst(String codeQuestion, String valeur) {
        return new ConditionAffichage(codeQuestion, Set.of(valeur));
    }

    /**
     * La question doit-elle être posée, au vu de ce qui a déjà été répondu ?
     *
     * <p>Une réponse absente ne satisfait pas la condition : tant que la question dont elle dépend
     * n'a pas reçu de réponse, la suivante ne se montre pas.
     */
    public boolean estSatisfaitePar(Map<String, String> reponses) {
        String reponse = reponses == null ? null : reponses.get(codeQuestion);
        return reponse != null && valeursAttendues.contains(reponse);
    }

    /** Phrase lisible, présentée à l'auteur du questionnaire et à l'analyse. */
    public String description() {
        return "posée si « %s » vaut %s".formatted(codeQuestion, String.join(" ou ", valeursAttendues));
    }
}
