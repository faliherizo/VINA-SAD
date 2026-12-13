package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.planification.DepotAnomaliesRelevees;
import ca.vinaitsolution.telesoin.domain.planification.DepotInterventionsPlanifiees;
import ca.vinaitsolution.telesoin.infrastructure.persistance.ContratDesAnomaliesRelevees;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Contrat des dépôts JPA de la planification, sur SQL Server réel (US-609-h5, ADR-0229) : interventions planifiées et
 * leurs occurrences; anomalies relevées, aussi par leur contrat commun au double en mémoire, chaque appel sous la
 * portée de l'établissement qu'il vise.
 */
@DisplayName("Dépôts JPA de la planification sur SQL Server : contrat commun aux SGBD")
class DepotsDeLaPlanificationJpaSurSqlServerTest extends ContratJpaSurSqlServer
        implements ContratDeLaPlanificationDesInterventions {

    @Autowired private DepotInterventionsPlanifiees interventions;
    @Autowired private DepotAnomaliesRelevees anomalies;

    @Override
    public DepotInterventionsPlanifiees depotDesInterventions() {
        return interventions;
    }

    @Override
    public DepotAnomaliesRelevees depotDesAnomalies() {
        return anomalies;
    }

    @Nested
    @DisplayName("Contrat des anomalies relevées")
    class AnomaliesRelevees extends ContratDesAnomaliesRelevees {

        private IdentifiantEtablissement chezNous;

        private IdentifiantEtablissement chezNous() {
            if (chezNous == null) {
                chezNous = etablissementNeuf();
            }
            return chezNous;
        }

        @Override
        protected DepotAnomaliesRelevees depot() {
            return sousLaPortee(DepotAnomaliesRelevees.class, anomalies);
        }

        @Override
        protected ContexteAutorisation contexte() {
            return DocumentationCliniqueDuContratJpa.dans(chezNous());
        }

        @Override
        protected IdentifiantEquipe equipe() {
            return DepotsDeLaPlanificationJpaSurSqlServerTest.this.equipe(chezNous());
        }
    }
}
