package ca.vinaitsolution.telesoin.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.core.importer.Location;

/**
 * Écarte les classes d'essai des modules voisins, qui arrivent dans le chemin de classes de ce module par leur archive
 * « -tests » (contrats de ports rejoués ici, ADR-0134). {@link ImportOption.Predefined#DO_NOT_INCLUDE_TESTS} ne reconnaît
 * que les dossiers {@code test-classes} : sans cette option, les règles d'architecture jugeaient aussi les essais, et
 * leurs dépendances (doubles, contextes « bdd ») passaient pour celles du produit.
 */
public final class SansArchivesDEssai implements ImportOption {

    @Override
    public boolean includes(Location emplacement) {
        return !emplacement.contains("-tests.jar") && !emplacement.contains("/test-classes/");
    }
}
