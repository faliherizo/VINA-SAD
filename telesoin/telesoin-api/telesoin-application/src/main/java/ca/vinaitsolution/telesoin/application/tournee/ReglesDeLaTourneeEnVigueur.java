package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.tournee.ReglesDeLaTournee;
import java.util.function.Function;

/**
 * Les règles du paquet de tournée d'une intervenante (critère 6.8, ADR-0050) : jours emportés et durée hors ligne,
 * celle-ci lue au port d'attache de l'intervenante — unité, puis territoire, puis établissement (US-613, ADR-0214).
 */
@FunctionalInterface
public interface ReglesDeLaTourneeEnVigueur {

    ReglesDeLaTournee pour(ContexteAutorisation contexte, String intervenant);

    /** Les mêmes règles pour toutes les intervenantes d'un établissement. */
    static ReglesDeLaTourneeEnVigueur partout(Function<IdentifiantEtablissement, ReglesDeLaTournee> regles) {
        return (contexte, intervenant) -> regles.apply(contexte.etablissement());
    }
}
