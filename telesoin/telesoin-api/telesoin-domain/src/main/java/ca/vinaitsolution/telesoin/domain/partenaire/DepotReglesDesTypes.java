package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.List;
import java.util.Optional;

/** Les versions des règles par type de prestataire (critère 8.3, ADR-0141), en ajout seul, cloisonnées. */
public interface DepotReglesDesTypes {

    /** La version en vigueur des règles de ce type : la plus récente. */
    Optional<VersionDesReglesDuType> enVigueur(ContexteAutorisation contexte, IdentifiantValeur type);

    /** La version en vigueur de chaque type réglé de l'établissement. */
    List<VersionDesReglesDuType> enVigueurDeLEtablissement(ContexteAutorisation contexte);

    /** Toutes les versions de ce type, de la plus récente à la plus ancienne. */
    List<VersionDesReglesDuType> versions(ContexteAutorisation contexte, IdentifiantValeur type);

    /** Publie la version; faux si une autre version de ce numéro vient d'être publiée. */
    boolean publier(VersionDesReglesDuType version);
}
