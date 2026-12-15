package ca.vinaitsolution.telesoin.application.plateforme.vhp;

import ca.vinaitsolution.telesoin.domain.identite.CatalogueDesPermissions;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeFonctionnalite;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.EcranDeNavigation;
import ca.vinaitsolution.telesoin.domain.plateforme.PlanDeNavigation;
import ca.vinaitsolution.telesoin.domain.plateforme.SourceDeLaVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.Surface;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.FonctionnaliteVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.ManifesteVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.SectionVhp;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * Le manifeste du module SAD, dérivé de ce que Télésoin déclare déjà de lui-même (US-639, écart G-2) : rien n'y est
 * saisi à la main, il ne peut donc pas annoncer une fonction que le code n'a pas.
 *
 * <ul>
 *   <li><strong>Fonctionnalités</strong> : les modules qu'un établissement peut avoir ou non, et les fonctionnalités
 *       qu'on peut leur retirer. Le socle, toujours actif, n'y figure pas : l'offrir à l'activation promettrait une
 *       coupure qui n'aurait pas lieu;</li>
 *   <li><strong>permissions</strong> : celles qu'un rôle d'établissement peut porter, à la forme de VHP
 *       ({@code sad.<module>-<ressource>.<action>}); celles de l'exploitation de la plateforme restent dehors;</li>
 *   <li><strong>sections</strong> : les écrans web de l'administration, ouverts à elle seule ou avec le pilotage.</li>
 * </ul>
 */
public class ComposerLeManifesteVhp {

    private static final Set<Role> ADMINISTRATION = Set.of(Role.ROLE_TS_ADMINISTRATION, Role.ROLE_TS_PILOTAGE);

    /** Ce que le code déployé déclare : ses modules, ses permissions attribuables, ses écrans, sa version. */
    public record Declarations(CatalogueDesModules modules, CatalogueDesPermissions permissions,
                               PlanDeNavigation navigation, SourceDeLaVersion version) {
    }

    private final String module;
    private final String prefixe;
    private final Declarations declarations;

    /** @param module le code du module au catalogue VHP : {@code SAD} */
    public ComposerLeManifesteVhp(String module, Declarations declarations) {
        this.module = module;
        this.prefixe = module.toLowerCase(Locale.ROOT) + ".";
        this.declarations = declarations;
    }

    public ManifesteVhp composer() {
        // La plateforme n'admet que MAJEUR.MINEUR.CORRECTIF : « 0.1.0-SNAPSHOT » y serait refusé.
        String version = declarations.version().versionServie().numero().split("[-+]", 2)[0];
        ManifesteVhp.Identite identite = new ManifesteVhp.Identite(module,
                "module." + prefixe + "nom", version);
        TreeSet<String> permissions = new TreeSet<>(Set.of(identite.permissionDEntree()));
        declarations.permissions().composables().forEach(permission -> permissions.add(permission(permission)));
        return new ManifesteVhp(identite, fonctionnalites(), permissions, sections());
    }

    private List<FonctionnaliteVhp> fonctionnalites() {
        return declarations.modules().modules().stream().filter(declare -> !declare.socle())
                .flatMap(this::fonctionnalitesDe).toList();
    }

    /*
     * « Active par défaut » dit ce que Télésoin fait déjà : un module facultatif attend son activation; une
     * fonctionnalité d'un module est offerte tant qu'on ne la retire pas (ADR-0167).
     */
    private Stream<FonctionnaliteVhp> fonctionnalitesDe(DescripteurDeModule declare) {
        Stream<FonctionnaliteVhp> fines = declare.fonctionnalites().stream()
                .map(fine -> new FonctionnaliteVhp(code(fine), cleDeLibelle(fine), false, true));
        return Stream.concat(Stream.of(new FonctionnaliteVhp(code(declare.cle()), declare.cleLibelle(), false, false)),
                fines);
    }

    private List<SectionVhp> sections() {
        return declarations.navigation().ouverts(Surface.WEB, Set.of(Role.ROLE_TS_ADMINISTRATION), tout -> true)
                .stream().filter(ecran -> ADMINISTRATION.containsAll(ecran.roles()))
                .flatMap(ecran -> section(ecran).stream()).toList();
    }

    /** Vide pour un écran sans permission attribuable : VHP n'ouvre une section que par une permission déclarée. */
    private Optional<SectionVhp> section(EcranDeNavigation ecran) {
        String code = ecran.chemin().substring(1).replace('/', '-');
        Optional<String> fonctionnalite = declarations.modules().estSocle(ecran.module()) ? Optional.empty()
                : Optional.of(code(ecran.module()));
        return ecran.permissions().stream().filter(declarations.permissions().composables()::contains).sorted()
                .findFirst().map(permission -> new SectionVhp(code,
                        prefixe + "section." + code, ecran.chemin(), permission(permission),
                        fonctionnalite));
    }

    /** {@code dossier-sante.plans.configurer} devient {@code sad.dossier-sante-plans.configurer} : trois segments. */
    private String permission(String permission) {
        int action = permission.lastIndexOf('.');
        return prefixe + permission.substring(0, action).replace('.', '-') + permission.substring(action);
    }

    private String code(CleDeModule cle) {
        return module + "." + cle.valeur().replace('-', '_').toUpperCase(Locale.ROOT);
    }

    private String code(CleDeFonctionnalite fine) {
        return code(fine.module()) + "." + fine.nom().replaceAll("([A-Z])", "_$1").toUpperCase(Locale.ROOT);
    }

    private static String cleDeLibelle(CleDeFonctionnalite fine) {
        return "fonctionnalite." + fine.valeur() + ".libelle";
    }
}
