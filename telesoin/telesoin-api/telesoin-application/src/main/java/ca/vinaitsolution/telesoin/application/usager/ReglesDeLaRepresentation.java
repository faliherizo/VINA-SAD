package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.usager.PolitiqueDeRepresentation;

/** La politique de représentation que retient chaque établissement (US-646, DYN-05). */
@FunctionalInterface
public interface ReglesDeLaRepresentation {

    PolitiqueDeRepresentation retenue(IdentifiantEtablissement etablissement);
}
