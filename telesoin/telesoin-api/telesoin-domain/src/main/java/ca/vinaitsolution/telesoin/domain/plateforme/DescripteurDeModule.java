package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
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
            throw new RegleMetierViolee("refus.domaine.plateforme.module-declare-cle", "Un module déclare sa clé.");
        }
        exigerTexte(version, "sa version", cle);
        exigerTexte(cleLibelle, "la clé de son libellé", cle);
        dependances = dependances == null ? new TreeSet<>() : new TreeSet<>(dependances);
        contextes = contextes == null ? new TreeSet<>() : new TreeSet<>(contextes);
        if (dependances.contains(cle)) {
            throw new DependanceInvalide("refus.domaine.plateforme.module-requiert",
                    "Le module « {{cle}} » se requiert lui-même.",
                    ParametreDeRefus.texte("cle", String.valueOf(cle)));
        }
        permissions = permissions == null ? new TreeSet<>() : new TreeSet<>(permissions);
        referentiels = referentiels == null ? new TreeSet<>() : new TreeSet<>(referentiels);
        configuration = configuration == null ? SchemaDeConfiguration.vide() : configuration;
        parametres = parametres == null ? SchemaDeConfiguration.vide() : parametres;
        exigerDesFonctionnalitesOffertesParDefaut(cle, configuration);
        for (String permission : permissions) {
            if (!permission.startsWith(cle.valeur() + ".") || permission.length() <= cle.valeur().length() + 1) {
                throw new RegleMetierViolee("refus.domaine.plateforme.permission-doit-etre-prefixee",
                        "La permission « {{permission}} » doit être préfixée de « {{cle}}. ».",
                        ParametreDeRefus.texte("permission", String.valueOf(permission)),
                        ParametreDeRefus.texte("cle", String.valueOf(cle.valeur())));
            }
        }
        parametresLocalisables = parametresLocalisables == null ? new TreeSet<>()
                : new TreeSet<>(parametresLocalisables);
        for (String localisable : parametresLocalisables) {
            exigerLocalisable(cle, parametres, localisable);
        }
        if (contextes.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.plateforme.module-declare-aucun-contexte-metier-possederait-rien",
                    "Le module « {{cle}} » ne déclare aucun contexte métier : il ne posséderait rien.",
                    ParametreDeRefus.texte("cle", String.valueOf(cle)));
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

    /** Ajoute des réglages, fixés par l'exploitation, à ceux déjà déclarés (fonctionnalités comprises). */
    public DescripteurDeModule avecConfiguration(ChampDeConfiguration... champs) {
        java.util.List<ChampDeConfiguration> tous = new java.util.ArrayList<>(configuration.champs());
        tous.addAll(java.util.List.of(champs));
        return new DescripteurDeModule(cle, version, cleLibelle, dependances, contextes, socle,
                permissions, referentiels, new SchemaDeConfiguration(tous), parametres,
                requiertAutorisationIa, parametresLocalisables);
    }

    /**
     * Déclare des fonctionnalités que l'exploitation peut retirer à un établissement sans retirer le module (US-567,
     * ADR-0167). Chacune devient un réglage booléen, vrai par défaut : rien ne change pour qui ne la retire pas.
     */
    public DescripteurDeModule avecFonctionnalites(String... noms) {
        ChampDeConfiguration[] champs = java.util.Arrays.stream(noms)
                .map(nom -> ChampDeConfiguration.booleen(new CleDeFonctionnalite(cle, nom).reglage(), true))
                .toArray(ChampDeConfiguration[]::new);
        return avecConfiguration(champs);
    }

    /** Les fonctionnalités que le module déclare, dans l'ordre de leurs clés. */
    public SortedSet<CleDeFonctionnalite> fonctionnalites() {
        TreeSet<CleDeFonctionnalite> toutes = new TreeSet<>();
        configuration.champs().forEach(champ -> CleDeFonctionnalite.duReglage(cle, champ).ifPresent(toutes::add));
        return java.util.Collections.unmodifiableSortedSet(toutes);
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
            throw new RegleMetierViolee("refus.domaine.plateforme.module-rend-surchargeable-declare-comme-parametre-avec",
                    "Le module « {{cle}} » rend surchargeable « {{localisable}} », qu'il ne déclare pas comme paramètre avec une valeur par défaut.",
                    ParametreDeRefus.texte("cle", String.valueOf(cle)),
                    ParametreDeRefus.texte("localisable", String.valueOf(localisable)));
        }
    }

    /*
     * Un réglage nommé comme une fonctionnalité en est une : booléen, et offert par défaut. Sinon, déclarer une
     * fonctionnalité la retirerait à tous les établissements d'un coup, et un réglage d'un autre type passerait pour
     * une fonctionnalité à l'écran de l'exploitation.
     */
    private static void exigerDesFonctionnalitesOffertesParDefaut(CleDeModule cle, SchemaDeConfiguration configuration) {
        for (ChampDeConfiguration champ : configuration.champs()) {
            boolean offerteParDefaut = champ.type() == TypeDeChamp.BOOLEEN && "true".equals(champ.defaut());
            if (CleDeFonctionnalite.duReglage(cle, champ).isPresent() && !offerteParDefaut) {
                throw new RegleMetierViolee("refus.domaine.plateforme.fonctionnalite-offerte-par-defaut",
                        "Le réglage « {{reglage}} » du module « {{module}} » porte une fonctionnalité : il est booléen "
                                + "et vrai par défaut.",
                        ParametreDeRefus.texte("reglage", champ.cle()), ParametreDeRefus.texte("module", cle.valeur()));
            }
        }
    }

    private static void exigerTexte(String valeur, String quoi, CleDeModule cle) {
        if (valeur == null || valeur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.plateforme.module-declare",
                    "Le module « {{cle}} » déclare {{quoi}}.",
                    ParametreDeRefus.texte("cle", String.valueOf(cle)),
                    ParametreDeRefus.texte("quoi", String.valueOf(quoi)));
        }
    }
}
