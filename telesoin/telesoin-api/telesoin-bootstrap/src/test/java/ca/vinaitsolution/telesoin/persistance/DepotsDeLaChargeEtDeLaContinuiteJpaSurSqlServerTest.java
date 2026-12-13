package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.application.usager.ContratDuDepotDesHeuresAutorisees;
import ca.vinaitsolution.telesoin.domain.charge.DepotAttributionsDeCas;
import ca.vinaitsolution.telesoin.domain.continuite.DepotContinuite;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.DepotAutorisationsDHeures;
import ca.vinaitsolution.telesoin.domain.usager.DepotRattachementsDesUsagers;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Contrat des dépôts JPA de la charge et de la continuité, sur SQL Server réel (US-609-h4, ADR-0229) : attributions de
 * cas, suspensions et transferts, rattachements; heures autorisées par leur contrat commun au double en mémoire, chaque
 * appel sous la portée de l'établissement qu'il vise.
 */
@DisplayName("Dépôts JPA de la charge et de la continuité sur SQL Server : contrat commun aux SGBD")
class DepotsDeLaChargeEtDeLaContinuiteJpaSurSqlServerTest extends ContratJpaSurSqlServer
        implements ContratDeLaChargeEtDeLaContinuite {

    @Autowired private DepotAttributionsDeCas attributions;
    @Autowired private DepotContinuite continuite;
    @Autowired private DepotRattachementsDesUsagers rattachements;
    @Autowired private DepotAutorisationsDHeures heures;

    @Override
    public DepotAttributionsDeCas depotDesAttributions() {
        return attributions;
    }

    @Override
    public DepotContinuite depotDeLaContinuite() {
        return continuite;
    }

    @Override
    public DepotRattachementsDesUsagers depotDesRattachements() {
        return rattachements;
    }

    @Nested
    @DisplayName("Contrat du dépôt des heures autorisées")
    class HeuresAutorisees extends ContratDuDepotDesHeuresAutorisees {

        @Override
        protected DepotAutorisationsDHeures depot() {
            return sousLaPortee(DepotAutorisationsDHeures.class, heures);
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return etablissementNeuf();
        }

        @Override
        protected IdentifiantUsager usager(IdentifiantEtablissement etablissement) {
            return new IdentifiantUsager(UUID.randomUUID());
        }

        @Override
        protected IdentifiantValeur service(IdentifiantEtablissement etablissement) {
            return valeur(etablissement, "service");
        }
    }
}
