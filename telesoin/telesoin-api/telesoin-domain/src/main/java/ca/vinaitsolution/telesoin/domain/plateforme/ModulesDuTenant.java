package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Les modules offerts à un tenant (US-104), et les règles qui les gouvernent.
 *
 * <p>Immuable : chaque changement rend un nouvel état, que le dépôt enregistre. Désactiver ne
 * touche à aucune donnée métier (RG-104-4) — l'objet ne connaît que des périodes d'activation.
 */
public final class ModulesDuTenant {

    private final IdentifiantEtablissement etablissement;
    private final Map<CleDeModule, ActivationDeModule> activations;

    public ModulesDuTenant(IdentifiantEtablissement etablissement,
                           Map<CleDeModule, ActivationDeModule> activations) {
        if (etablissement == null) {
            throw new RegleMetierViolee("Les modules d'un tenant sont ceux d'un établissement.");
        }
        this.etablissement = etablissement;
        this.activations = new TreeMap<>(activations == null ? Map.of() : activations);
    }

    public static ModulesDuTenant aucun(IdentifiantEtablissement etablissement) {
        return new ModulesDuTenant(etablissement, Map.of());
    }

    public IdentifiantEtablissement etablissement() {
        return etablissement;
    }

    public Map<CleDeModule, ActivationDeModule> activations() {
        return java.util.Collections.unmodifiableMap(activations);
    }

    public Optional<ActivationDeModule> activationDe(CleDeModule cle) {
        return Optional.ofNullable(activations.get(cle));
    }

    /** RG-104-3 et RG-104-8 : un socle est toujours actif; les autres, selon leur période. */
    public boolean estActif(CleDeModule cle, LocalDate jour, CatalogueDesModules catalogue) {
        return catalogue.estSocle(cle) || activationDe(cle).filter(a -> a.estActiveLe(jour)).isPresent();
    }

    public SortedSet<CleDeModule> actifsLe(LocalDate jour, CatalogueDesModules catalogue) {
        SortedSet<CleDeModule> actifs = new TreeSet<>();
        catalogue.modules().forEach(module -> {
            if (estActif(module.cle(), jour, catalogue)) {
                actifs.add(module.cle());
            }
        });
        return actifs;
    }

    /** RG-104-1 — chaque dépendance doit être active à la date d'effet. */
    public ModulesDuTenant activer(CleDeModule cle, LocalDate du, CatalogueDesModules catalogue) {
        exigerNonSocle(cle, catalogue);
        if (activationDe(cle).filter(a -> !a.du().isAfter(du) && a.fin().isEmpty()).isPresent()) {
            throw new RegleMetierViolee("Le module « %s » est déjà actif au %s.".formatted(cle, du));
        }
        for (CleDeModule requis : catalogue.descripteur(cle).dependances()) {
            if (!estActif(requis, du, catalogue)) {
                throw new DependanceInactive(("Le module « %s » requiert « %s », inactif au %s : "
                        + "activez-le d'abord.").formatted(cle, requis, du));
            }
        }
        Map<CleDeModule, ActivationDeModule> suivantes = new TreeMap<>(activations);
        suivantes.put(cle, new ActivationDeModule(cle, du, null));
        return new ModulesDuTenant(etablissement, suivantes);
    }

    /**
     * RG-104-2 — refusé si un module actif à cette date, ou après, le requiert.
     *
     * <p>Une désactivation antérieure ou égale au début annule l'activation, qui n'aura jamais eu
     * lieu; sinon la période se ferme à {@code aPartirDu}.
     */
    public ModulesDuTenant desactiver(CleDeModule cle, LocalDate aPartirDu,
                                      CatalogueDesModules catalogue) {
        exigerNonSocle(cle, catalogue);
        ActivationDeModule activation = activationDe(cle)
                .filter(a -> a.estActiveDepuis(aPartirDu))
                .orElseThrow(() -> new RegleMetierViolee(
                        "Le module « %s » n'est pas actif au %s.".formatted(cle, aPartirDu)));
        for (DescripteurDeModule autre : catalogue.modules()) {
            boolean requiert = autre.dependances().contains(cle);
            boolean actifEnsuite = activationDe(autre.cle())
                    .filter(a -> a.estActiveDepuis(aPartirDu)).isPresent();
            if (requiert && actifEnsuite) {
                throw new ModuleRequisParUnAutre(("« %s » est requis par « %s », actif : "
                        + "désactivez « %s » d'abord.").formatted(cle, autre.cle(), autre.cle()));
            }
        }
        Map<CleDeModule, ActivationDeModule> suivantes = new TreeMap<>(activations);
        if (aPartirDu.isAfter(activation.du())) {
            suivantes.put(cle, new ActivationDeModule(cle, activation.du(), aPartirDu));
        } else {
            suivantes.remove(cle);
        }
        return new ModulesDuTenant(etablissement, suivantes);
    }

    private static void exigerNonSocle(CleDeModule cle, CatalogueDesModules catalogue) {
        if (catalogue.estSocle(cle)) {
            throw new ModuleSocle("« %s » est un module socle : il est toujours actif.".formatted(cle));
        }
    }
}
