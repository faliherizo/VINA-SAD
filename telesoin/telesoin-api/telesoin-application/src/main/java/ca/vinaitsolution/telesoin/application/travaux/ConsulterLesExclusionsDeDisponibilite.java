package ca.vinaitsolution.telesoin.application.travaux;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.travaux.DepotFenetresDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.EnvironnementDesTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.ExclusionsDuMois;
import ca.vinaitsolution.telesoin.domain.travaux.PolitiqueDesTravaux;
import java.time.YearMonth;

/**
 * Devis 17.1 et 13.8 (ADR-0187) — la rubrique du rapport de disponibilité que la plateforme sait déjà fournir : les
 * minutes de maintenance que le calcul du mois exclut, fenêtre par fenêtre. Le rapport lui-même attend la mesure en
 * service (sondes synthétiques, ADR-0133); il lira cette source sans la recalculer.
 */
public class ConsulterLesExclusionsDeDisponibilite {

    private final DepotFenetresDeTravaux depot;
    private final PolitiqueDesTravaux politique;

    public ConsulterLesExclusionsDeDisponibilite(DepotFenetresDeTravaux depot, PolitiqueDesTravaux politique) {
        this.depot = depot;
        this.politique = politique;
    }

    public ExclusionsDuMois consulter(ContexteAutorisation contexte, EnvironnementDesTravaux environnement,
                                      YearMonth mois) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        return politique.exclusions(environnement, mois, depot.toutes());
    }
}
