package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.usager.DelaiDesDemandesDAcces;

/** Port (US-650, DYN-05) : combien de temps une demande d'accès reste dans la file de cet établissement. */
@FunctionalInterface
public interface DelaisDesDemandesDAcces {

    DelaiDesDemandesDAcces retenu(IdentifiantEtablissement etablissement);
}
