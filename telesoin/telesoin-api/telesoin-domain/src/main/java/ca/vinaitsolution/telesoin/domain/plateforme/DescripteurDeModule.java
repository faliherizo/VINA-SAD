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
 * @param permissions  permissions que le module offre, préfixées de sa clé (DYN-SA-04); les rôles
 *                     dynamiques (US-204) se composent de celles-ci
 * @param referentiels types de référentiels que le module fournit (DYN-SA-04, US-201)
 * @param configuration schéma de ses réglages par établissement, fixés par l'exploitation (DYN-SA-05)
 * @param parametres    schéma de ses paramètres, fixés par l'établissement lui-même, datés (DYN-05)
 * @param requiertAutorisationIa module d'intelligence artificielle : ne s'active, ni ne sert, sans
 *                     autorisation écrite de l'organisme en vigueur (Contrat 10.26, ADR-0016)
 * @param parametresLocalisables paramètres qu'un territoire ou une unité administrative peut fixer
 *                     autrement que l'établissement (critère 1.3 du Devis, ADR-0024) : seulement ceux
 *                     que le code lit pour un territoire ou une unité — les autres valent pour tout
 *                     l'établissement, et les surcharger ne changerait rien
 */
public record DescripteurDeModule(CleDeModule cle, String version, String cleLibelle,
                                  SortedSet<CleDeModule> dependances, SortedSet<String> contextes,
                                  boolean socle, SortedSet<String> permissions,
                                  SortedSet<String> referentiels,
                                  SchemaDeConfiguration configuration,
                                  SchemaDeConfiguration parametres, boolean requiertAutorisationIa,
                                  SortedSet<String> parametresLocalisables) {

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
        permissions = permissions == null ? new TreeSet<>() : new TreeSet<>(permissions);
        referentiels = referentiels == null ? new TreeSet<>() : new TreeSet<>(referentiels);
        configuration = configuration == null ? SchemaDeConfiguration.vide() : configuration;
        parametres = parametres == null ? SchemaDeConfiguration.vide() : parametres;
        for (String permission : permissions) {
            if (!permission.startsWith(cle.valeur() + ".") || permission.length() <= cle.valeur().length() + 1) {
                throw new RegleMetierViolee("La permission « %s » doit être préfixée de « %s. »."
                        .formatted(permission, cle.valeur()));
            }
        }
        parametresLocalisables = parametresLocalisables == null ? new TreeSet<>()
                : new TreeSet<>(parametresLocalisables);
        for (String localisable : parametresLocalisables) {
            exigerLocalisable(cle, parametres, localisable);
        }
        if (contextes.isEmpty()) {
            throw new RegleMetierViolee(
                    "Le module « %s » ne déclare aucun contexte métier : il ne posséderait rien."
                            .formatted(cle));
        }
    }

    /** Déclaration sans permissions, référentiels ni réglages. */
    public DescripteurDeModule(CleDeModule cle, String version, String cleLibelle,
                               SortedSet<CleDeModule> dependances, SortedSet<String> contextes,
                               boolean socle) {
        this(cle, version, cleLibelle, dependances, contextes, socle, null, null, null, null, false, null);
    }

    /** Ajoute des permissions, nommées sans le préfixe du module : « alertes.traiter ». */
    public DescripteurDeModule avecPermissions(String... actions) {
        TreeSet<String> toutes = new TreeSet<>(permissions);
        for (String action : actions) {
            toutes.add(cle.valeur() + "." + action);
        }
        return new DescripteurDeModule(cle, version, cleLibelle, dependances, contextes, socle, toutes,
                referentiels, configuration, parametres, requiertAutorisationIa, parametresLocalisables);
    }

    public DescripteurDeModule avecReferentiels(String... types) {
        TreeSet<String> tous = new TreeSet<>(referentiels);
        tous.addAll(java.util.List.of(types));
        return new DescripteurDeModule(cle, version, cleLibelle, dependances, contextes, socle,
                permissions, tous, configuration, parametres, requiertAutorisationIa, parametresLocalisables);
    }

    public DescripteurDeModule avecConfiguration(ChampDeConfiguration... champs) {
        return new DescripteurDeModule(cle, version, cleLibelle, dependances, contextes, socle,
                permissions, referentiels, new SchemaDeConfiguration(java.util.List.of(champs)), parametres,
                requiertAutorisationIa, parametresLocalisables);
    }

    /** Paramètres que l'établissement fixe lui-même, avec une date d'effet (DYN-05). */
    public DescripteurDeModule avecParametres(ChampDeConfiguration... champs) {
        return new DescripteurDeModule(cle, version, cleLibelle, dependances, contextes, socle,
                permissions, referentiels, configuration, new SchemaDeConfiguration(java.util.List.of(champs)),
                requiertAutorisationIa, parametresLocalisables);
    }

    /** Module d'intelligence artificielle, soumis à l'autorisation écrite de l'organisme (10.26). */
    public DescripteurDeModule soumisALAutorisationIa() {
        return new DescripteurDeModule(cle, version, cleLibelle, dependances, contextes, socle,
                permissions, referentiels, configuration, parametres, true, parametresLocalisables);
    }

    /**
     * Rend surchargeables, par territoire ou par unité administrative, des paramètres déjà déclarés
     * par {@link #avecParametres} (ADR-0024).
     */
    public DescripteurDeModule localisables(String... cles) {
        TreeSet<String> toutes = new TreeSet<>(parametresLocalisables);
        toutes.addAll(java.util.List.of(cles));
        return new DescripteurDeModule(cle, version, cleLibelle, dependances, contextes, socle,
                permissions, referentiels, configuration, parametres, requiertAutorisationIa, toutes);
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

    @Override
    public SortedSet<String> permissions() {
        return java.util.Collections.unmodifiableSortedSet(permissions);
    }

    @Override
    public SortedSet<String> referentiels() {
        return java.util.Collections.unmodifiableSortedSet(referentiels);
    }

    @Override
    public SortedSet<String> parametresLocalisables() {
        return java.util.Collections.unmodifiableSortedSet(parametresLocalisables);
    }

    /*
     * Un paramètre surchargeable a toujours une valeur par défaut : un territoire qui revient à la
     * valeur héritée doit en retrouver une, quel que soit ce que l'établissement a fixé.
     */
    private static void exigerLocalisable(CleDeModule cle, SchemaDeConfiguration parametres, String localisable) {
        boolean avecDefaut = parametres.champ(localisable).map(champ -> champ.defaut() != null).orElse(false);
        if (!avecDefaut) {
            throw new RegleMetierViolee(("Le module « %s » rend surchargeable « %s », qu'il ne déclare pas "
                    + "comme paramètre avec une valeur par défaut.").formatted(cle, localisable));
        }
    }

    private static void exigerTexte(String valeur, String quoi, CleDeModule cle) {
        if (valeur == null || valeur.isBlank()) {
            throw new RegleMetierViolee("Le module « %s » déclare %s.".formatted(cle, quoi));
        }
    }
}
