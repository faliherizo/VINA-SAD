package ca.vinaitsolution.telesoin.domain.cles;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/**
 * Port de l'effacement cryptographique d'un établissement (Devis 22.4, ADR-0060) : la destruction de fin de contrat
 * détruit sa clé maîtresse, ce qui rend illisible tout ce qu'elle enveloppait, copies de sauvegarde comprises.
 */
@FunctionalInterface
public interface EffacementCryptographique {

    /** Aucun effacement cryptographique : pour qui n'a pas de service de clés. */
    EffacementCryptographique AUCUN = (etablissement, executant) -> { };

    void effacer(IdentifiantEtablissement etablissement, String executant);
}
