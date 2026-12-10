package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Écrans que la version déployée sait proposer, chacun rattaché à son module (US-105).
 *
 * <p>Constitué au démarrage, comme le catalogue : un écran rattaché à un module inconnu, ou déclaré
 * deux fois, empêche le démarrage — l'erreur se voit à la livraison, non devant une intervenante.
 */
public final class PlanDeNavigation {

    private final List<EcranDeNavigation> ecrans;

    private PlanDeNavigation(List<EcranDeNavigation> ecrans) {
        this.ecrans = ecrans;
    }

    public static PlanDeNavigation constituer(CatalogueDesModules catalogue,
                                              Collection<EcranDeNavigation> ecrans) {
        Set<CleDeModule> connus = catalogue.modules().stream()
                .map(DescripteurDeModule::cle)
                .collect(Collectors.toSet());
        Set<String> vus = new HashSet<>();
        for (EcranDeNavigation ecran : ecrans) {
            if (!connus.contains(ecran.module())) {
                throw new EcranInvalide("refus.domaine.plateforme.ecran-appartient-module-inconnu",
                        "L'écran « {{chemin}} » appartient au module inconnu « {{valeur}} ».",
                        ParametreDeRefus.texte("chemin", String.valueOf(ecran.chemin())),
                        ParametreDeRefus.texte("valeur", String.valueOf(ecran.module().valeur())));
            }
            if (!vus.add(ecran.surface() + ecran.chemin())) {
                throw new EcranInvalide("refus.domaine.plateforme.ecran-declare-deux-fois",
                        "L'écran « {{chemin}} » est déclaré deux fois.",
                        ParametreDeRefus.texte("chemin", String.valueOf(ecran.chemin())));
            }
        }
        return new PlanDeNavigation(List.copyOf(ecrans));
    }

    /** Écrans d'une surface ouverts à ces rôles, parmi ceux dont le module est offert. */
    public List<EcranDeNavigation> ouverts(Surface surface, Set<Role> roles,
                                           Predicate<CleDeModule> moduleOffert) {
        return ecrans.stream()
                .filter(ecran -> ecran.surface() == surface)
                .filter(ecran -> ecran.estOuvertA(roles))
                .filter(ecran -> moduleOffert.test(ecran.module()))
                .toList();
    }

    /**
     * Écrans d'une surface ouverts à cette personne — par ses permissions là où l'écran en déclare
     * (DYN-09, incrément 2) —, parmi ceux dont le module est offert.
     */
    public List<EcranDeNavigation> ouverts(Surface surface, ContexteAutorisation contexte,
                                           Predicate<CleDeModule> moduleOffert) {
        return ecrans.stream()
                .filter(ecran -> ecran.surface() == surface)
                .filter(ecran -> ecran.estOuvertA(contexte))
                .filter(ecran -> moduleOffert.test(ecran.module()))
                .toList();
    }
}
