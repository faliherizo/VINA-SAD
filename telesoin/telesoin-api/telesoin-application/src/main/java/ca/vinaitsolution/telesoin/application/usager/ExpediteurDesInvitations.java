package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Optional;

/** L'adresse d'expédition des courriels d'invitation d'un établissement (US-644); absente, celle de la plateforme. */
@FunctionalInterface
public interface ExpediteurDesInvitations {

    Optional<String> de(IdentifiantEtablissement etablissement);
}
