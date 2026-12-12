package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.application.plan.ContratDuDepotDesGabaritsDePlan;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plan.DepotGabaritsDePlan;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Le contrat du port des gabarits de plan, commun au double en mémoire, joué sur SQL Server réel contre le dépôt JPA
 * (ADR-0142, US-609-h2, ADR-0229) : chaque appel sous la portée de l'établissement qu'il vise.
 */
@DisplayName("Dépôt JPA des gabarits de plan sur SQL Server : contrat commun aux SGBD")
class DepotGabaritsDePlanJpaSurSqlServerTest extends ContratJpaSurSqlServer {

    @Autowired private DepotGabaritsDePlan depot;

    @Nested
    @DisplayName("Contrat du dépôt des gabarits de plan")
    class Contrat extends ContratDuDepotDesGabaritsDePlan {

        @Override
        protected DepotGabaritsDePlan depot() {
            return sousLaPortee(DepotGabaritsDePlan.class, depot);
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return etablissementNeuf();
        }

        @Override
        protected IdentifiantValeur typeDePlan(IdentifiantEtablissement etablissement) {
            return valeurDeReferentiel(etablissement, "type-de-plan", null);
        }
    }
}
