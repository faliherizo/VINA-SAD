package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/**
 * Port : le second facteur d'un compte ouvert par activation est-il proposé ou imposé dans cet établissement (US-643,
 * DYN-05, ADR-0244) ? Une population âgée en serait en partie exclue s'il était imposé partout : l'organisme décide.
 */
@FunctionalInterface
public interface SecondFacteurDeLUsager {

    /** Vrai si l'établissement impose l'enrôlement du second facteur à l'activation. */
    boolean impose(IdentifiantEtablissement etablissement);
}
