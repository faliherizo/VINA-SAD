package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.SituationDeLIa;
import ca.vinaitsolution.telesoin.domain.plateforme.SystemeDIa;
import java.time.LocalDate;
import java.util.List;

/**
 * Ce qui, dans la plateforme déployée, relève de l'intelligence artificielle : les modules soumis à
 * l'autorisation de l'organisme, et la description tenue à jour des systèmes utilisés (Contrat
 * 10.26.04 c).
 *
 * <p>La description est assemblée au démarrage à partir des systèmes en service; un libellé de
 * finalité ou de sources manquant empêche le démarrage, comme pour les modules (RG-103-6) : un
 * registre des usages incomplet ne se découvre pas le jour où l'organisme le demande.
 */
public class PerimetreDeLIa {

    /**
     * Un système décrit pour l'organisme.
     *
     * @param soumisALAutorisation il ne sert pas sans autorisation en vigueur
     * @param assujettissement     pourquoi : son module, son moteur (un modèle), ou rien — des règles
     *                             déterministes, qui ne sont pas un système d'IA au sens de 10.26
     *                             (ADR-0020); le registre le dit plutôt que de le taire
     */
    public record VueSystemeDIa(String cle, String module, String finalite, String sources, String moteur,
                                boolean transmetHorsDuParc, boolean soumisALAutorisation,
                                String assujettissement) {
    }

    private final CatalogueDesModules catalogue;
    private final List<VueSystemeDIa> usages;

    public PerimetreDeLIa(CatalogueDesModules catalogue, List<SystemeDIa> systemes, TraductionDesLibelles traduction) {
        this.catalogue = catalogue;
        this.usages = systemes.stream().map(systeme -> new VueSystemeDIa(systeme.cle(), systeme.module().valeur(),
                        traduire(traduction, systeme.cle(), systeme.cleFinalite()),
                        traduire(traduction, systeme.cle(), systeme.cleSources()), systeme.moteur(),
                        systeme.transmetHorsDuParc(),
                        systeme.estSoumisALAutorisation(catalogue.exigeUneAutorisationIa(systeme.module())),
                        systeme.assujettissement().name()))
                .toList();
    }

    public List<VueSystemeDIa> usages() {
        return usages;
    }

    public SituationDeLIa situation(ModulesDuTenant modules, LocalDate jour) {
        return modules.situationDeLIaLe(jour, catalogue);
    }

    private static String traduire(TraductionDesLibelles traduction, String systeme, String cle) {
        return traduction.traduire(cle).orElseThrow(() -> new LibelleManquant(systeme, cle));
    }
}
