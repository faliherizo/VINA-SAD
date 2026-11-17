package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotParametres;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ParametresDuModule;
import java.time.Clock;
import java.time.LocalDate;

/**
 * Lecture typée des paramètres d'un établissement par les cas d'utilisation (DYN-05).
 *
 * <p>La date est celle du calendrier de l'établissement : une valeur fixée « à partir du 1er avril »
 * s'applique à minuit à Québec, non à 20 h la veille en UTC.
 */
public class ParametresDEtablissement {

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
        return charger(etablissement, module).enVigueurLe(aujourdHui());
    }

    public ParametresDuModule charger(IdentifiantEtablissement etablissement, String module) {
        DescripteurDeModule descripteur = catalogue.modules().stream()
                .filter(candidat -> candidat.cle().valeur().equals(module))
                .findFirst()
                .orElseThrow(() -> new RessourceIntrouvable("Aucun module « %s ».".formatted(module)));
        return new ParametresDuModule(descripteur.cle(), descripteur.parametres(),
                depot.historique(etablissement, new CleDeModule(module)));
    }

    public LocalDate aujourdHui() {
        return LocalDate.now(horloge);
    }

    public java.time.Instant maintenant() {
        return horloge.instant();
    }
}
