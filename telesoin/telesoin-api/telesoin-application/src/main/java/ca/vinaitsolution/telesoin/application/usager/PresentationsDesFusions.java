package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.usager.PresentationDesFusions;

/** Port : la présentation des dossiers fusionnés que l'établissement a retenue (US-637, ADR-0243). */
@FunctionalInterface
public interface PresentationsDesFusions {

    PresentationDesFusions retenue(IdentifiantEtablissement etablissement);
}
