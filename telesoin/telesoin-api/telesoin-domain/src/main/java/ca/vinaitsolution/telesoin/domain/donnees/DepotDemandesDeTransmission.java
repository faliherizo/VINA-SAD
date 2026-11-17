package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Registre des demandes de transmission, cloisonné par établissement. */
public interface DepotDemandesDeTransmission {

    void enregistrer(DemandeDeTransmission demande);

    Optional<DemandeDeTransmission> trouver(IdentifiantEtablissement etablissement, UUID identifiant);

    /** Les plus récemment reçues d'abord. */
    List<DemandeDeTransmission> lister(IdentifiantEtablissement etablissement);
}
