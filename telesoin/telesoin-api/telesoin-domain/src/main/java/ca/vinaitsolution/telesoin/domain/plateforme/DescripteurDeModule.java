package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * Ce qu'un module déclare de lui-même (ADR-0005).
 *
 * <p>Le catalogue n'est saisi par personne : il est la somme de ces déclarations, faites par le code
 * déployé. Un module qui n'existe pas dans le code ne peut donc pas être activé pour un tenant.
 *
 * @param cle          clé stable du module
 * @param version      version de la déclaration, affichée au catalogue
 * @param cleLibelle   clé du libellé traduit — jamais le libellé lui-même (RG-103-6)
 * @param dependances  modules sans lesquels celui-ci ne fonctionne pas
 * @param contextes    contextes métier (paquets {@code domain.*} et {@code application.*}) dont le
 *                     module est propriétaire; un test d'architecture vérifie que le code respecte
 *                     le graphe déclaré
 * @param socle        module toujours actif, qu'aucun tenant ne peut désactiver
 */
public record DescripteurDeModule(CleDeModule cle, String version, String cleLibelle,
                                  SortedSet<CleDeModule> dependances, SortedSet<String> contextes,
                                  boolean socle) {

    public DescripteurDeModule {
        if (cle == null) {
            throw new RegleMetierViolee("Un module déclare sa clé.");
        }
        exigerTexte(version, "sa version", cle);
        exigerTexte(cleLibelle, "la clé de son libellé", cle);
        dependances = dependances == null ? new TreeSet<>() : new TreeSet<>(dependances);
        contextes = contextes == null ? new TreeSet<>() : new TreeSet<>(contextes);
        if (dependances.contains(cle)) {
            throw new DependanceInvalide("Le module « %s » se requiert lui-même.".formatted(cle));
        }
        if (contextes.isEmpty()) {
            throw new RegleMetierViolee(
                    "Le module « %s » ne déclare aucun contexte métier : il ne posséderait rien."
                            .formatted(cle));
        }
    }

    /** Construction lisible pour les déclarations de modules. */
    public static DescripteurDeModule declarer(String cle, String version, Set<String> dependances,
                                               Set<String> contextes, boolean socle) {
        TreeSet<CleDeModule> requis = new TreeSet<>();
        dependances.forEach(dependance -> requis.add(new CleDeModule(dependance)));
        return new DescripteurDeModule(new CleDeModule(cle), version,
                "module." + cle + ".libelle", requis, new TreeSet<>(contextes), socle);
    }

    @Override
    public SortedSet<CleDeModule> dependances() {
        return java.util.Collections.unmodifiableSortedSet(dependances);
    }

    @Override
    public SortedSet<String> contextes() {
        return java.util.Collections.unmodifiableSortedSet(contextes);
    }

    private static void exigerTexte(String valeur, String quoi, CleDeModule cle) {
        if (valeur == null || valeur.isBlank()) {
            throw new RegleMetierViolee("Le module « %s » déclare %s.".formatted(cle, quoi));
        }
    }
}
