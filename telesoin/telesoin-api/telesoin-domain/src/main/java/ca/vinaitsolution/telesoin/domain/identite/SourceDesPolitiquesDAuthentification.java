package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/** Politique d'authentification en vigueur pour un établissement — port du domaine. */
@FunctionalInterface
public interface SourceDesPolitiquesDAuthentification {

    PolitiqueDAuthentification de(IdentifiantEtablissement etablissement);
}
