package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.planification.RegleDesConflits;
import java.util.function.Function;

/**
 * La gravité de chaque conflit qui vaut pour une occurrence (critère 5.3, ADR-0040) : celle du lieu de son équipe
 * responsable — unité, puis territoire, puis établissement (US-613, ADR-0214).
 */
@FunctionalInterface
public interface RegleDesConflitsEnVigueur {

    RegleDesConflits pour(ContexteAutorisation contexte, IdentifiantEquipe equipe);

    /** La même règle pour toutes les équipes d'un établissement. */
    static RegleDesConflitsEnVigueur partout(Function<IdentifiantEtablissement, RegleDesConflits> regles) {
        return (contexte, equipe) -> regles.apply(contexte.etablissement());
    }
}
