package ca.vinaitsolution.telesoin.domain.tenant;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/** Port : nombre de comptes actifs d'un établissement qui consomment une licence d'intervenant. */
public interface CompteurDeLicences {

    long consommees(IdentifiantEtablissement etablissement);
}
