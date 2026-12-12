package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.usager.DureeDeLInvitation;

/** Port : la durée de vie d'une invitation au portail que l'établissement a retenue (US-642, ADR-0244). */
@FunctionalInterface
public interface DureesDesInvitations {

    DureeDeLInvitation retenue(IdentifiantEtablissement etablissement);
}
