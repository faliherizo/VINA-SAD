package ca.vinaitsolution.telesoin.essais;

import java.util.Optional;
import org.junit.platform.engine.FilterResult;
import org.junit.platform.engine.TestDescriptor;
import org.junit.platform.engine.TestSource;
import org.junit.platform.engine.support.descriptor.ClassSource;
import org.junit.platform.engine.support.descriptor.MethodSource;
import org.junit.platform.launcher.PostDiscoveryFilter;

/**
 * Répartit les classes d'essai en tranches, pour que la chaîne de livraison exécute les essais d'intégration en
 * parallèle (ADR-0183). Inactive sans les propriétés {@code telesoin.essais.tranche} (rang, à partir de 1) et
 * {@code telesoin.essais.tranches} (nombre) : la construction locale exécute tout.
 *
 * <p>La tranche d'une classe se déduit de son seul nom (empreinte modulo le nombre de tranches) : chaque classe
 * appartient à exactement une tranche, quelle que soit la machine — aucune ne peut tomber entre deux. Les méthodes
 * suivent leur classe; un nœud sans classe (moteur, conteneur de scénarios) est gardé, ses enfants décident.
 *
 * <p>Inscrite par {@code META-INF/services/org.junit.platform.launcher.PostDiscoveryFilter}.
 */
public final class TrancheDEssais implements PostDiscoveryFilter {

    static final String RANG = "telesoin.essais.tranche";
    static final String NOMBRE = "telesoin.essais.tranches";

    private final Optional<Repartition> repartition;

    public TrancheDEssais() {
        this(System.getProperty(RANG), System.getProperty(NOMBRE));
    }

    TrancheDEssais(String rang, String nombre) {
        this.repartition = Repartition.depuis(rang, nombre);
    }

    @Override
    public FilterResult apply(TestDescriptor descripteur) {
        if (repartition.isEmpty()) {
            return FilterResult.included("toutes les tranches");
        }
        Optional<String> classe = descripteur.getSource().flatMap(TrancheDEssais::classeDe);
        if (classe.isEmpty()) {
            return FilterResult.included("sans classe : ses enfants décident");
        }
        int sienne = trancheDe(classe.get(), repartition.get().nombre());
        return sienne == repartition.get().rang()
                ? FilterResult.included("tranche " + sienne)
                : FilterResult.excluded("tranche " + sienne + ", non " + repartition.get().rang());
    }

    /** Rang (à partir de 1) de la tranche d'une classe; une classe imbriquée suit sa classe englobante. */
    static int trancheDe(String classe, int nombre) {
        int dollar = classe.indexOf('$');
        String englobante = dollar < 0 ? classe : classe.substring(0, dollar);
        return Math.floorMod(englobante.hashCode(), nombre) + 1;
    }

    private static Optional<String> classeDe(TestSource source) {
        if (source instanceof ClassSource classe) {
            return Optional.of(classe.getClassName());
        }
        if (source instanceof MethodSource methode) {
            return Optional.of(methode.getClassName());
        }
        return Optional.empty();
    }

    record Repartition(int rang, int nombre) {

        Repartition {
            if (nombre < 1 || rang < 1 || rang > nombre) {
                throw new IllegalArgumentException("Tranche %d sur %d : le rang va de 1 au nombre de tranches."
                        .formatted(rang, nombre));
            }
        }

        static Optional<Repartition> depuis(String rang, String nombre) {
            boolean sansRang = rang == null || rang.isBlank();
            boolean sansNombre = nombre == null || nombre.isBlank();
            if (sansRang && sansNombre) {
                return Optional.empty();
            }
            if (sansRang || sansNombre) {
                // Une seule des deux propriétés : une faute de la chaîne, qui exécuterait tout dans chaque tranche.
                throw new IllegalArgumentException("%s et %s vont ensemble.".formatted(RANG, NOMBRE));
            }
            return Optional.of(new Repartition(Integer.parseInt(rang.strip()), Integer.parseInt(nombre.strip())));
        }
    }
}
