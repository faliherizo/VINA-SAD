package ca.vinaitsolution.telesoin.persistance;

import java.util.Arrays;
import java.util.Locale;
import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Les essais sur Oracle ne s'exécutent que <strong>sur demande</strong> (US-609-i-1, ADR-0260) : la ligne de commande
 * nomme le groupe {@value SurOracleReel#MARQUE} dans {@code -Dtelesoin.essais.groupes}. Demandés sans Docker, ils
 * échouent au lieu d'être ignorés : une étape qui les demande ne doit pas passer sans les avoir exécutés.
 *
 * <p>Une extension et non {@code @EnabledIf} : {@code @ExtendWith} s'hérite, {@code @EnabledIf} non (JUnit ne la
 * cherche pas sur la classe mère). Sans cette condition, les tranches d'intégration de PostgreSQL, qui sélectionnent la
 * marque {@code integration} en n'écartant que {@code sqlserver}, lanceraient les essais Oracle et téléchargeraient
 * une image de plusieurs gigaoctets. La condition n'emploie pas Testcontainers : son essai reste unitaire.
 */
public final class OracleSurDemande implements ExecutionCondition {

    static final String PROPRIETE = "telesoin.essais.groupes";

    @Override
    public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext contexte) {
        return demande(System.getProperty(PROPRIETE)) ? ConditionEvaluationResult.enabled("essais Oracle demandés")
                : ConditionEvaluationResult.disabled("essais Oracle non demandés (-D" + PROPRIETE + "="
                        + SurOracleReel.MARQUE + ")");
    }

    /** Vrai si la liste des groupes, séparés par des virgules, nomme celui d'Oracle (casse et blancs ignorés). */
    static boolean demande(String groupes) {
        return groupes != null && Arrays.stream(groupes.split(","))
                .anyMatch(groupe -> groupe.trim().toLowerCase(Locale.ROOT).equals(SurOracleReel.MARQUE));
    }
}
