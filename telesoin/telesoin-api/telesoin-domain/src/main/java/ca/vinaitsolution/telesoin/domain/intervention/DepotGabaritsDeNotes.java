package ca.vinaitsolution.telesoin.domain.intervention;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;

/**
 * Port des gabarits de notes (critère 4.9 du Devis, ADR-0057) : des versions en ajout seul, la plus
 * récente de chaque code faisant foi. Aucune méthode de modification ni de suppression.
 */
public interface DepotGabaritsDeNotes {

    /** Ajoute une version; la précédente reste. */
    void definir(GabaritDeNote gabarit);

    /** La version la plus récente de chaque gabarit de l'établissement, actif ou retiré, par code. */
    List<GabaritDeNote> enVigueur(IdentifiantEtablissement etablissement);

    /** La version la plus récente de ce gabarit. */
    Optional<GabaritDeNote> enVigueur(IdentifiantEtablissement etablissement, String code);

    /** Toutes les versions publiées de ce gabarit, la plus récente d'abord (US-615). */
    List<GabaritDeNote> versions(IdentifiantEtablissement etablissement, String code);
}
