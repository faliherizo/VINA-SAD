package ca.vinaitsolution.telesoin.application.documentation;

import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.domain.documentation.ArticleDAide;
import ca.vinaitsolution.telesoin.domain.documentation.DepotAide;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.EcranDeNavigation;
import ca.vinaitsolution.telesoin.domain.plateforme.PlanDeNavigation;
import ca.vinaitsolution.telesoin.domain.plateforme.Surface;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

/**
 * FONC-S10 (Contrat 10.15, 0.01.08) — le mode d'emploi servi à une personne : les sections des
 * modules offerts à son établissement, et celles des écrans qu'elle peut ouvrir.
 *
 * <p>La règle est celle du menu, appliquée par les mêmes objets : la garde des modules dit ce qui
 * est offert ce jour-là, le plan de navigation ce que les rôles ouvrent. Un module désactivé
 * disparaît donc du mode d'emploi au même instant que du menu — une aide qui décrit une fonction
 * absente fait chercher un écran introuvable, et conclure à une panne.
 *
 * <p>Contexte {@code documentation}, rattaché au socle {@code plateforme} : il ne relève d'aucun
 * module activable. Le mode d'emploi vivait dans l'assistance, que possède le module d'IA ; l'y
 * laisser aurait privé de mode d'emploi tout établissement sans IA. Le guide qui répond aux
 * questions (assistance) le lit, et non l'inverse.
 */
public class ConsulterLeModeDEmploi {

    private final DepotAide depot;
    private final PlanDeNavigation plan;
    private final GardeDesModules garde;

    public ConsulterLeModeDEmploi(DepotAide depot, PlanDeNavigation plan, GardeDesModules garde) {
        this.depot = depot;
        this.plan = plan;
        this.garde = garde;
    }

    /** Ouvert à toute personne authentifiée : chacun a droit au mode d'emploi de ce qu'il ouvre. */
    public List<ArticleDAide> executer(ContexteAutorisation contexte) {
        Predicate<CleDeModule> offert = garde.modulesOfferts(contexte);
        List<EcranDeNavigation> ouverts = Arrays.stream(Surface.values())
                .flatMap(surface -> plan.ouverts(surface, contexte.roles(), offert).stream())
                .toList();
        return depot.articles().stream()
                .filter(article -> article.rattachement().estServi(offert, ouverts))
                .toList();
    }
}
