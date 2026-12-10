package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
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
 *
 * <p>Un module d'IA (Contrat 10.26) n'est offert que si, en plus d'être activé, le registre des
 * autorisations de l'établissement le permet : c'est ici, et non dans chaque appelant, que se décide
 * « actif », pour que la garde des modules, le menu et l'écran de l'exploitation disent la même chose.
 */
public final class ModulesDuTenant {

    private final IdentifiantEtablissement etablissement;
    private final Map<CleDeModule, ActivationDeModule> activations;
    private final RegistreDesAutorisationsIa autorisations;

    public ModulesDuTenant(IdentifiantEtablissement etablissement,
                           Map<CleDeModule, ActivationDeModule> activations) {
        this(etablissement, activations, null);
    }

    /** @param autorisations registre des autorisations d'IA; vide s'il est absent */
    public ModulesDuTenant(IdentifiantEtablissement etablissement,
                           Map<CleDeModule, ActivationDeModule> activations,
                           RegistreDesAutorisationsIa autorisations) {
        if (etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.plateforme.modules-tenant-ceux-etablissement",
                    "Les modules d'un tenant sont ceux d'un établissement.");
        }
        if (autorisations != null && !autorisations.etablissement().equals(etablissement)) {
            throw new RegleMetierViolee("refus.domaine.plateforme.registre-autorisations-ia-celui-autre-etablissement",
                    "Le registre des autorisations d'IA est celui d'un autre établissement.");
        }
        this.etablissement = etablissement;
        this.activations = new TreeMap<>(activations == null ? Map.of() : activations);
        this.autorisations = autorisations == null ? RegistreDesAutorisationsIa.vide(etablissement) : autorisations;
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

    public RegistreDesAutorisationsIa autorisations() {
        return autorisations;
    }

    /**
     * RG-104-3 et RG-104-8 : un socle est toujours actif; les autres, selon leur période — et, pour un
     * module d'IA, selon le registre des autorisations (10.26).
     */
    public boolean estActif(CleDeModule cle, LocalDate jour, CatalogueDesModules catalogue) {
        if (catalogue.estSocle(cle)) {
            return true;
        }
        return estActive(cle, jour)
                && (!catalogue.exigeUneAutorisationIa(cle) || autorisations.permetLUsageLe(jour));
    }

    /** Activé ce jour-là par l'exploitation, que son usage soit permis ou non. */
    public boolean estActive(CleDeModule cle, LocalDate jour) {
        return activationDe(cle).filter(a -> a.estActiveLe(jour)).isPresent();
    }

    /** Situation de l'établissement au regard de l'autorisation d'IA, ce jour-là. */
    public SituationDeLIa situationDeLIaLe(LocalDate jour, CatalogueDesModules catalogue) {
        boolean moduleActive = activations.keySet().stream()
                .anyMatch(cle -> catalogue.exigeUneAutorisationIa(cle) && estActive(cle, jour));
        return autorisations.situationLe(jour, moduleActive);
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
            throw new RegleMetierViolee("refus.domaine.plateforme.module-deja-actif",
                    "Le module « {{cle}} » est déjà actif au {{du}}.",
                    ParametreDeRefus.texte("cle", String.valueOf(cle)),
                    ParametreDeRefus.texte("du", String.valueOf(du)));
        }
        for (CleDeModule requis : catalogue.descripteur(cle).dependances()) {
            if (!estActif(requis, du, catalogue)) {
                throw new DependanceInactive("refus.domaine.plateforme.module-requiert-inactif-activez-abord",
                        "Le module « {{cle}} » requiert « {{requis}} », inactif au {{du}} : activez-le d'abord.",
                        ParametreDeRefus.texte("cle", String.valueOf(cle)),
                        ParametreDeRefus.texte("requis", String.valueOf(requis)),
                        ParametreDeRefus.texte("du", String.valueOf(du)));
            }
        }
        if (catalogue.exigeUneAutorisationIa(cle)) {
            autorisations.exigerEnVigueurLe(du);
        }
        Map<CleDeModule, ActivationDeModule> suivantes = new TreeMap<>(activations);
        suivantes.put(cle, new ActivationDeModule(cle, du, null));
        return new ModulesDuTenant(etablissement, suivantes, autorisations);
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
                .orElseThrow(() -> new RegleMetierViolee("refus.domaine.plateforme.module-actif",
                        "Le module « {{cle}} » n'est pas actif au {{aPartirDu}}.",
                        ParametreDeRefus.texte("cle", String.valueOf(cle)),
                        ParametreDeRefus.texte("aPartirDu", String.valueOf(aPartirDu))));
        for (DescripteurDeModule autre : catalogue.modules()) {
            boolean requiert = autre.dependances().contains(cle);
            boolean actifEnsuite = activationDe(autre.cle())
                    .filter(a -> a.estActiveDepuis(aPartirDu)).isPresent();
            if (requiert && actifEnsuite) {
                throw new ModuleRequisParUnAutre("refus.domaine.plateforme.requis-actif-desactivez-abord",
                        "« {{cle}} » est requis par « {{autre}} », actif : désactivez « {{autre}} » d'abord.",
                        ParametreDeRefus.texte("cle", String.valueOf(cle)),
                        ParametreDeRefus.texte("autre", String.valueOf(autre.cle())));
            }
        }
        Map<CleDeModule, ActivationDeModule> suivantes = new TreeMap<>(activations);
        if (aPartirDu.isAfter(activation.du())) {
            suivantes.put(cle, new ActivationDeModule(cle, activation.du(), aPartirDu));
        } else {
            suivantes.remove(cle);
        }
        return new ModulesDuTenant(etablissement, suivantes, autorisations);
    }

    private static void exigerNonSocle(CleDeModule cle, CatalogueDesModules catalogue) {
        if (catalogue.estSocle(cle)) {
            throw new ModuleSocle("refus.domaine.plateforme.module-socle-toujours-actif",
                    "« {{cle}} » est un module socle : il est toujours actif.",
                    ParametreDeRefus.texte("cle", String.valueOf(cle)));
        }
    }
}
