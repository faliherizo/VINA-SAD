package ca.vinaitsolution.telesoin.domain.plateforme.vhp;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * Ce que le module déclare de lui-même au catalogue de la plateforme VHP (US-639, écart G-2).
 *
 * <p>Les règles sont celles que {@code plateforme-api} applique à l'enregistrement ({@code ModuleCatalogue}) : un seul
 * écart y fait refuser le manifeste entier. Les vérifier ici fait échouer un essai de Télésoin plutôt qu'une
 * publication en production.
 */
public record ManifesteVhp(Identite identite, List<FonctionnaliteVhp> fonctionnalites, SortedSet<String> permissions,
                           List<SectionVhp> sections) {

    private static final Pattern PERMISSION = Pattern.compile("[a-z][a-z0-9]{1,15}(\\.[a-z][a-z0-9_-]{0,39}){2}");

    /** Le module et la version de sa déclaration. */
    public record Identite(String code, String cleNom, String version) {

        private static final Pattern CODE = Pattern.compile("[A-Z][A-Z0-9]{1,15}");
        private static final Pattern VERSION =
                Pattern.compile("(0|[1-9]\\d{0,5})\\.(0|[1-9]\\d{0,5})\\.(0|[1-9]\\d{0,5})");

        public Identite {
            if (code == null || !CODE.matcher(code).matches()) {
                throw new ManifesteVhpInvalide("code de module « " + code + " »");
            }
            if (cleNom == null || cleNom.isBlank()) {
                throw new ManifesteVhpInvalide("module sans clé de libellé");
            }
            if (version == null || !VERSION.matcher(version).matches()) {
                throw new ManifesteVhpInvalide("version « " + version + " », MAJEUR.MINEUR.CORRECTIF attendu");
            }
        }

        /** Sans elle, le module ne paraît pas au portail : {@code sad.module.acceder}. */
        public String permissionDEntree() {
            return prefixeDesPermissions() + "module.acceder";
        }

        String prefixeDesPermissions() {
            return code.toLowerCase(Locale.ROOT) + ".";
        }
    }

    public ManifesteVhp {
        fonctionnalites = List.copyOf(fonctionnalites);
        permissions = java.util.Collections.unmodifiableSortedSet(new TreeSet<>(permissions));
        sections = List.copyOf(sections);
        Set<String> codes = codesUniques(fonctionnalites.stream().map(FonctionnaliteVhp::code).toList());
        codesUniques(sections.stream().map(SectionVhp::code).toList());
        fonctionnalites.forEach(fonctionnalite -> exigerRattachee(identite, fonctionnalite, codes));
        exigerLesPermissions(identite, permissions);
        for (SectionVhp section : sections) {
            exigerOuvrable(section, permissions, codes);
        }
    }

    private static Set<String> codesUniques(List<String> codes) {
        Set<String> vus = new HashSet<>();
        for (String code : codes) {
            if (!vus.add(code)) {
                throw new ManifesteVhpInvalide(code + " déclaré deux fois");
            }
        }
        return vus;
    }

    private static void exigerRattachee(Identite identite, FonctionnaliteVhp fonctionnalite, Set<String> codes) {
        if (!fonctionnalite.code().startsWith(identite.code() + ".")) {
            throw new ManifesteVhpInvalide("fonctionnalité d'un autre module : " + fonctionnalite.code());
        }
        fonctionnalite.parent().filter(parent -> !codes.contains(parent)).ifPresent(parent -> {
            throw new ManifesteVhpInvalide("parent de " + fonctionnalite.code() + " non déclaré");
        });
    }

    private static void exigerLesPermissions(Identite identite, SortedSet<String> permissions) {
        if (!permissions.contains(identite.permissionDEntree())) {
            throw new ManifesteVhpInvalide("permission d'entrée " + identite.permissionDEntree() + " absente");
        }
        for (String permission : permissions) {
            if (!PERMISSION.matcher(permission).matches()
                    || !permission.startsWith(identite.prefixeDesPermissions())) {
                throw new ManifesteVhpInvalide("permission « " + permission + " »");
            }
        }
    }

    private static void exigerOuvrable(SectionVhp section, SortedSet<String> permissions, Set<String> codes) {
        if (!permissions.contains(section.permission())) {
            throw new ManifesteVhpInvalide("section " + section.code() + " ouverte par une permission non déclarée");
        }
        if (section.fonctionnalite().filter(fonctionnalite -> !codes.contains(fonctionnalite)).isPresent()) {
            throw new ManifesteVhpInvalide("section " + section.code() + " liée à une fonctionnalité non déclarée");
        }
    }
}
