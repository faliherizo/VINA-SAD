package ca.vinaitsolution.telesoin.domain.tenant;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Optional;

/** Port des contrats d'établissement. */
public interface DepotContrats {

    Optional<ContratDeLicence> de(IdentifiantEtablissement etablissement);

    void enregistrer(ContratDeLicence contrat);
}
