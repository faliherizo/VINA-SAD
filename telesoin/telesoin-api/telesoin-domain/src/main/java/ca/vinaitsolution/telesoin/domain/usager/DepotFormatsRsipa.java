package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;

/**
 * Port des versions du format d'import du RSIPA de l'établissement (ADR-0177), en ajout seul. Le gabarit d'hypothèse
 * n'y figure pas : il est livré, non déclaré.
 */
public interface DepotFormatsRsipa {

    /** Les versions déclarées par l'établissement du contexte, de la première à la plus récente. */
    List<FormatDImportRsipa> versions(ContexteAutorisation contexte);

    /** Déclare une version; refusée si l'établissement en tient déjà une de ce numéro. */
    void declarer(ContexteAutorisation contexte, FormatDImportRsipa format);
}
