package ca.vinaitsolution.telesoin.documentation;

import ca.vinaitsolution.telesoin.ConfigurationGuide;
import ca.vinaitsolution.telesoin.ConfigurationModules;
import ca.vinaitsolution.telesoin.ConfigurationNavigation;
import ca.vinaitsolution.telesoin.domain.documentation.ArticleDAide;
import ca.vinaitsolution.telesoin.domain.documentation.DepotAide;
import ca.vinaitsolution.telesoin.domain.libelle.CatalogueDesLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.EcranDeNavigation;
import ca.vinaitsolution.telesoin.domain.plateforme.PlanDeNavigation;
import ca.vinaitsolution.telesoin.domain.plateforme.Surface;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.SortedSet;

/**
 * Le mode d'emploi et le plan de navigation <strong>tels que l'application les assemble</strong> :
 * mêmes classes de configuration, même catalogue, mêmes fichiers. Un essai qui reconstruirait sa
 * propre liste d'écrans vérifierait sa liste, non celle qu'on livre.
 */
final class ModeDEmploiLivre {

    final CatalogueDesModules catalogue;
    final PlanDeNavigation plan;
    final List<ArticleDAide> articles;
    final DepotAide depot;
    final SortedSet<LangueDeLibelle> langues;

    private ModeDEmploiLivre() throws Exception {
        this.catalogue = CatalogueDesModules.constituer(declarations());
        this.plan = new ConfigurationNavigation().planDeNavigation(catalogue);
        CatalogueDesLibelles libelles = new ConfigurationModules().catalogueDesLibelles();
        this.langues = libelles.langues();
        this.depot = new ConfigurationGuide().depotAide(JsonMapper.builderWithJackson2Defaults().build(), catalogue, libelles);
        this.articles = depot.articles();
    }

    static ModeDEmploiLivre charger() throws Exception {
        return new ModeDEmploiLivre();
    }

    /** Les articles servis dans cette langue (critère 1.2, ADR-0122). */
    List<ArticleDAide> articles(LangueDeLibelle langue) {
        return depot.articles(langue);
    }

    /** Tous les écrans du plan, toutes surfaces, tous rôles, tous modules. */
    List<EcranDeNavigation> ecrans() {
        return Arrays.stream(Surface.values())
                .flatMap(surface -> plan.ouverts(surface, EnumSet.allOf(Role.class), cle -> true)
                        .stream())
                .toList();
    }

    private static List<DescripteurDeModule> declarations() throws Exception {
        ConfigurationModules configuration = new ConfigurationModules();
        List<DescripteurDeModule> declarations = new ArrayList<>();
        for (Method methode : ConfigurationModules.class.getDeclaredMethods()) {
            if (methode.getReturnType() == DescripteurDeModule.class) {
                declarations.add((DescripteurDeModule) methode.invoke(configuration));
            }
        }
        return declarations;
    }
}
