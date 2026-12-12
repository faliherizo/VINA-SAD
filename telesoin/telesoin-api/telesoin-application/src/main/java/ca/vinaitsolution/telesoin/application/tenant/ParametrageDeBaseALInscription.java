package ca.vinaitsolution.telesoin.application.tenant;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/**
 * Ce qu'un module pose de lui-même dans un établissement que l'exploitation vient d'inscrire (US-627, ADR-0237) :
 * le paramétrage de base conforme, que l'établissement modifie ensuite sans livraison.
 *
 * <p>Le registre des établissements appartient au socle; ce qui se pose à l'inscription appartient aux modules
 * qui le possèdent. Ce port laisse la dépendance aller des modules vers le socle, jamais l'inverse.
 */
@FunctionalInterface
public interface ParametrageDeBaseALInscription {

    /** Rien à poser : pour un registre sans module au-dessus de lui. */
    ParametrageDeBaseALInscription AUCUN = etablissement -> { };

    void poser(IdentifiantEtablissement etablissement);
}
