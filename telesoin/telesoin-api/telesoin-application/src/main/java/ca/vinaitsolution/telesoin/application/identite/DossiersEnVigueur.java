package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/**
 * Port de lecture : le dossier qui demeure pour celui-ci, après les fusions (critère 19.7, US-647, ADR-0243). C'est
 * lui que la session d'un usager ouvre, et lui que chaque requête vérifie encore : un dossier versé mène au dernier
 * dossier conservé, et une fusion annulée rend à chacun le sien.
 *
 * <p>Sans contexte d'autorisation, comme {@code ComptesEnVigueur} : l'ouverture de session précède le contexte.
 * L'établissement est celui du compte, jamais celui de l'appelant.
 */
public interface DossiersEnVigueur {

    /** Aucune fusion n'est lue : chaque dossier demeure lui-même. */
    DossiersEnVigueur AUCUNE_FUSION = (etablissement, dossier) -> dossier;

    /**
     * Le dossier en vigueur pour cette identité métier : elle-même si elle n'a été versée dans aucun autre, ou si
     * elle ne désigne pas un dossier.
     */
    String enVigueur(IdentifiantEtablissement etablissement, String dossier);
}
