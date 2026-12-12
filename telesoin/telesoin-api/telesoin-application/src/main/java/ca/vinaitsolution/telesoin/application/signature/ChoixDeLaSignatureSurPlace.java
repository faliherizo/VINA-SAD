package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Optional;

/**
 * Le fournisseur qui recueille la signature de l'usager sur place (critère 7.6, ADR-0209, US-636) : aucun, l'usager
 * signe sur l'appareil (ADR-0103).
 */
@FunctionalInterface
public interface ChoixDeLaSignatureSurPlace {

    Optional<String> fournisseurDe(IdentifiantEtablissement etablissement);
}
