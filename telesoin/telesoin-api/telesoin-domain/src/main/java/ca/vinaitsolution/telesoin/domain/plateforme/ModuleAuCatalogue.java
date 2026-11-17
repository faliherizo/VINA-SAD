package ca.vinaitsolution.telesoin.domain.plateforme;

import java.time.Instant;
import java.util.Optional;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * Une ligne du catalogue persisté : une déclaration, plus son historique.
 *
 * <p>Une ligne n'est jamais supprimée (RG-103-4) : un module retiré du code garde sa ligne, datée
 * de son retrait, parce que des tenants peuvent l'avoir activé et que leur historique y renvoie.
 */
public record ModuleAuCatalogue(CleDeModule cle, String version, String cleLibelle,
                                SortedSet<CleDeModule> dependances, boolean socle,
                                Instant declareA, Instant retireA) {

    public ModuleAuCatalogue {
        dependances = dependances == null ? new TreeSet<>() : new TreeSet<>(dependances);
    }

    public Optional<Instant> retrait() {
        return Optional.ofNullable(retireA);
    }

    public boolean estRetire() {
        return retireA != null;
    }

    static ModuleAuCatalogue depuis(DescripteurDeModule descripteur, Instant declareA) {
        return new ModuleAuCatalogue(descripteur.cle(), descripteur.version(),
                descripteur.cleLibelle(), descripteur.dependances(), descripteur.socle(), declareA,
                null);
    }

    ModuleAuCatalogue retireLe(Instant instant) {
        return new ModuleAuCatalogue(cle, version, cleLibelle, dependances, socle, declareA, instant);
    }
}
