package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Map;
import java.util.UUID;

/**
 * Les sceaux électroniques des actes de signature (Liquibase 134, ADR-0093), conservés à côté de l'acte, en ajout seul.
 * Chaque lecture est bornée à l'établissement.
 */
public interface DepotSceauxDeSignature {

    /** Conserve le sceau du dernier acte du dossier. */
    void apposer(DossierDeSignature dossier, SceauElectronique sceau);

    /** Les sceaux des actes d'un dossier, par identifiant d'acte; un acte antérieur à l'ADR-0093 n'en a pas. */
    Map<UUID, SceauElectronique> sceaux(IdentifiantEtablissement etablissement, UUID dossier);
}
