package ca.vinaitsolution.telesoin.application.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.questionnaire.OrigineDuPreremplissage;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.usager.DepotEvaluationsRsipa;
import ca.vinaitsolution.telesoin.domain.usager.EvaluationRsipa;
import ca.vinaitsolution.telesoin.domain.usager.ScoreSmaf;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Sources tirées de la dernière évaluation du RSIPA versée au dossier (addenda 1, Q13; critère 4.4; ADR-0177) : le
 * profil ISO-SMAF, le score SMAF et le jour de l'évaluation OEMC. Un formulaire qui les nomme se préremplit sans
 * ressaisie, et la provenance dit « RSIPA »; la date de la donnée est le jour de l'évaluation, non celui de l'import.
 */
public class SourcesDuRsipa implements SourcesDuDossier {

    public static final String PROFIL_ISO_SMAF = "RSIPA.PROFIL_ISO_SMAF";
    public static final String SCORE_SMAF = "RSIPA.SCORE_SMAF";
    public static final String DATE_OEMC = "RSIPA.DATE_OEMC";

    private static final Map<String, Function<EvaluationRsipa, Optional<String>>> LECTURES = Map.of(
            PROFIL_ISO_SMAF, evaluation -> Optional.of(Integer.toString(evaluation.contenu().profil().rang())),
            SCORE_SMAF, evaluation -> evaluation.contenu().score().map(ScoreSmaf::valeur).map(BigDecimal::toPlainString),
            DATE_OEMC, evaluation -> Optional.of(evaluation.contenu().evalueeLe().toString()));

    private final DepotEvaluationsRsipa evaluations;

    public SourcesDuRsipa(DepotEvaluationsRsipa evaluations) {
        this.evaluations = evaluations;
    }

    @Override
    public List<SourceDeclaree> declarees() {
        return List.of(
                new SourceDeclaree(PROFIL_ISO_SMAF, "Profil ISO-SMAF (RSIPA, dernière évaluation)", TypeQuestion.NUMERIQUE),
                new SourceDeclaree(SCORE_SMAF, "Score SMAF (RSIPA, dernière évaluation)", TypeQuestion.NUMERIQUE),
                new SourceDeclaree(DATE_OEMC, "Jour de l'évaluation OEMC (RSIPA)", TypeQuestion.DATE));
    }

    @Override
    public Map<String, OrigineDuPreremplissage> lire(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                     Set<String> codes, Instant maintenant) {
        Map<String, OrigineDuPreremplissage> lues = new LinkedHashMap<>();
        Optional<EvaluationRsipa> derniere = codes.stream().anyMatch(LECTURES::containsKey)
                ? evaluations.deLUsager(contexte, usager).stream().findFirst() : Optional.empty();
        derniere.ifPresent(evaluation -> declarees().stream().filter(source -> codes.contains(source.code()))
                .forEach(source -> LECTURES.get(source.code()).apply(evaluation).ifPresent(valeur ->
                        lues.put(source.code(), new OrigineDuPreremplissage(source.code(), source.libelle(), valeur,
                                evaluation.contenu().evalueeLe().atStartOfDay(ZoneOffset.UTC).toInstant())))));
        return lues;
    }
}
