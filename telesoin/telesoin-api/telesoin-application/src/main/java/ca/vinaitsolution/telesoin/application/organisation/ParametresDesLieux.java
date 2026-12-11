package ca.vinaitsolution.telesoin.application.organisation;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.organisation.DepotSurchargesDeParametres;
import ca.vinaitsolution.telesoin.domain.organisation.Localisation;
import ca.vinaitsolution.telesoin.domain.organisation.ParametresLocaux;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Lecture typée des paramètres d'un module en un territoire ou une unité, par les cas d'utilisation
 * (critère 1.3 du Devis, ADR-0024).
 *
 * <p>Pendant de {@link ParametresDEtablissement} : même calendrier — celui de l'établissement —, même
 * historique en ajout seul, un niveau de plus. Un cas d'utilisation qui lit un paramètre pour un lieu
 * passe par ici; celui qui le lit pour tout l'établissement continue de lire l'établissement.
 */
public class ParametresDesLieux {

    private final ParametresDEtablissement parametres;
    private final CatalogueDesModules catalogue;
    private final DepotSurchargesDeParametres surcharges;

    public ParametresDesLieux(ParametresDEtablissement parametres, CatalogueDesModules catalogue,
                              DepotSurchargesDeParametres surcharges) {
        this.parametres = parametres;
        this.catalogue = catalogue;
        this.surcharges = surcharges;
    }

    /** Modules qui déclarent au moins un paramètre surchargeable. */
    public List<DescripteurDeModule> modulesLocalisables() {
        return catalogue.modules().stream().filter(module -> !module.parametresLocalisables().isEmpty()).toList();
    }

    public ParametresLocaux charger(IdentifiantEtablissement etablissement, String module) {
        DescripteurDeModule descripteur = catalogue.modules().stream()
                .filter(candidat -> candidat.cle().valeur().equals(module)).findFirst()
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.organisation.aucun-module",
                        "Aucun module « {{module}} ».",
                        ParametreDeRefus.texte("module", String.valueOf(module))));
        return new ParametresLocaux(parametres.charger(etablissement, module), descripteur.parametresLocalisables(),
                surcharges.historique(etablissement, new CleDeModule(module)));
    }

    /** Les paramètres du module en ce lieu, aujourd'hui au calendrier de l'établissement. */
    public ConfigurationDeModule enVigueur(IdentifiantEtablissement etablissement, String module, Localisation lieu) {
        return charger(etablissement, module).enVigueurLe(aujourdHui(etablissement), lieu);
    }

    /**
     * Les paramètres du module au lieu donné; sans lieu connu — équipe sans unité, usager sans territoire —, ceux de
     * l'établissement (US-613, ADR-0214).
     */
    public ConfigurationDeModule enVigueur(IdentifiantEtablissement etablissement, String module,
                                           Optional<Localisation> lieu) {
        ParametresLocaux locaux = charger(etablissement, module);
        LocalDate jour = aujourdHui(etablissement);
        return lieu.map(trouve -> locaux.enVigueurLe(jour, trouve))
                .orElseGet(() -> locaux.deLEtablissement().enVigueurLe(jour));
    }

    public LocalDate aujourdHui(IdentifiantEtablissement etablissement) {
        return parametres.aujourdHui(etablissement);
    }

    public java.time.Instant maintenant() {
        return parametres.maintenant();
    }
}
