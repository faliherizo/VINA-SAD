package ca.vinaitsolution.telesoin.domain.cyclevie;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;

/** Versions publiées des cycles de vie, en ajout seul, par établissement (DYN-08). */
public interface DepotCyclesDeVie {

    /** Toutes les versions d'un objet, la plus récente d'abord. */
    List<DefinitionDeCycleDeVie> versions(IdentifiantEtablissement etablissement, String objet);

    Optional<DefinitionDeCycleDeVie> version(IdentifiantEtablissement etablissement, String objet, int version);

    /**
     * Inscrit une version.
     *
     * @return faux si ce numéro existe déjà — deux publications simultanées, ou deux premières
     *         lectures qui sèment en même temps; rien n'est alors écrit
     */
    boolean publier(IdentifiantEtablissement etablissement, DefinitionDeCycleDeVie definition);
}
