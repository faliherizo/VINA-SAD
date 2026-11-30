package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.volumetrie.CompteursFacultatifs;
import ca.vinaitsolution.telesoin.domain.alerte.DepotAlertes;
import ca.vinaitsolution.telesoin.domain.parc.DepotParc;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import java.util.Optional;

/**
 * Les compteurs de la volumétrie lus dans la télésurveillance et les objets connectés, seulement si l'établissement les
 * a (ADR-0166). Ici, à la composition, parce que la volumétrie ne doit dépendre d'aucun des deux modules.
 */
final class CompteursDesModulesFacultatifs implements CompteursFacultatifs {

    private static final CleDeModule TELESURVEILLANCE = new CleDeModule("telesurveillance");
    private static final CleDeModule OBJETS_CONNECTES = new CleDeModule("objets-connectes");

    private final GardeDesModules garde;
    private final DepotAlertes alertes;
    private final DepotParc parc;

    CompteursDesModulesFacultatifs(GardeDesModules garde, DepotAlertes alertes, DepotParc parc) {
        this.garde = garde;
        this.alertes = alertes;
        this.parc = parc;
    }

    @Override
    public Optional<Alertes> alertes(ContexteAutorisation contexte) {
        if (!garde.estActif(contexte, TELESURVEILLANCE)) {
            return Optional.empty();
        }
        DepotAlertes.CompteursAlertes lus = alertes.compteurs(contexte, PorteeDeLecture.toutLEtablissement());
        return Optional.of(new Alertes(lus.ouvertes(), lus.prioritaires()));
    }

    @Override
    public Optional<Parc> parc(ContexteAutorisation contexte) {
        if (!garde.estActif(contexte, OBJETS_CONNECTES)) {
            return Optional.empty();
        }
        DepotParc.CompteursParc lus = parc.compteurs(contexte);
        return Optional.of(new Parc(lus.total(), lus.actifs(), lus.enReserve(), lus.reattributions(),
                lus.enDefautOuPerdus()));
    }
}
