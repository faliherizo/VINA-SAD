package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotParametres;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ParametresDuModule;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

/**
 * Lecture typée des paramètres d'un établissement par les cas d'utilisation (DYN-05).
 *
 * <p>La date est celle du calendrier de l'établissement : une valeur fixée « à partir du 1er avril »
 * s'applique à minuit à l'heure de l'établissement, non à 20 h la veille en UTC. Ce calendrier est
 * lui-même un paramètre (DYN-05) : le fuseau horaire que fixe l'établissement, celui de la plateforme
 * à défaut. C'est donc ici que se lit le {@link CalendrierDesEtablissements} de toute la plateforme.
 */
public class ParametresDEtablissement implements CalendrierDesEtablissements {

    static final String MODULE_DU_FUSEAU = "plateforme";
    static final String FUSEAU = "fuseauHoraire";

    private final CatalogueDesModules catalogue;
    private final DepotParametres depot;
    private final Clock horloge;

    public ParametresDEtablissement(CatalogueDesModules catalogue, DepotParametres depot, Clock horloge) {
        this.catalogue = catalogue;
        this.depot = depot;
        this.horloge = horloge;
    }

    /** Modules qui déclarent des paramètres, quel que soit l'établissement. */
    public java.util.List<DescripteurDeModule> modulesParametres() {
        return catalogue.modules().stream().filter(module -> !module.parametres().champs().isEmpty()).toList();
    }

    public ConfigurationDeModule enVigueur(IdentifiantEtablissement etablissement, String module) {
        return charger(etablissement, module).enVigueurLe(aujourdHui(etablissement));
    }

    public ParametresDuModule charger(IdentifiantEtablissement etablissement, String module) {
        DescripteurDeModule descripteur = descripteur(module)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.plateforme.aucun-module",
                        "Aucun module « {{module}} ».",
                        ParametreDeRefus.texte("module", String.valueOf(module))));
        return new ParametresDuModule(descripteur.cle(), descripteur.parametres(),
                depot.historique(etablissement, new CleDeModule(module)));
    }

    /**
     * Le fuseau horaire de l'établissement, ou celui de la plateforme si aucun module ne le déclare.
     *
     * <p>La date d'effet du fuseau lui-même se lit au calendrier de la plateforme : il faut bien un
     * calendrier pour savoir lequel vaut, et c'est le seul qui ne dépende pas de la réponse.
     */
    public ZoneId fuseau(IdentifiantEtablissement etablissement) {
        boolean declare = descripteur(MODULE_DU_FUSEAU)
                .filter(module -> module.parametres().champ(FUSEAU).isPresent())
                .isPresent();
        if (!declare) {
            return horloge.getZone();
        }
        return charger(etablissement, MODULE_DU_FUSEAU).enVigueurLe(LocalDate.now(horloge)).fuseau(FUSEAU);
    }

    @Override
    public Clock horlogeDe(IdentifiantEtablissement etablissement) {
        return horloge.withZone(fuseau(etablissement));
    }

    private Optional<DescripteurDeModule> descripteur(String module) {
        return catalogue.modules().stream().filter(candidat -> candidat.cle().valeur().equals(module)).findFirst();
    }

    public java.time.Instant maintenant() {
        return horloge.instant();
    }
}
