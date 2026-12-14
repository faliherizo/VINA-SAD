package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.application.identite.ContratDesLiaisonsPreparees;
import ca.vinaitsolution.telesoin.domain.identite.DepotLiaisonsPreparees;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Le contrat du port des liaisons préparées, commun au double en mémoire, joué sur SQL Server réel contre le dépôt JPA
 * (ADR-0261, Liquibase 397) : chaque appel sous la portée de l'établissement qu'il vise.
 */
@DisplayName("Dépôt JPA des liaisons préparées sur SQL Server : contrat commun aux SGBD")
class DepotDesLiaisonsPrepareesJpaSurSqlServerTest extends ContratJpaSurSqlServer {

    @Autowired private DepotLiaisonsPreparees preparees;

    @Nested
    @DisplayName("Contrat des liaisons préparées")
    class Contrat extends ContratDesLiaisonsPreparees {

        @Override
        protected DepotLiaisonsPreparees depot() {
            return sousLaPortee(DepotLiaisonsPreparees.class, preparees);
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return etablissementNeuf();
        }
    }
}
