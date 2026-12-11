package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.application.rapport.ContratDuDepotDesCiblesDIndicateurs;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.rapport.DepotCiblesDIndicateurs;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Le contrat du port des cibles d'indicateurs, commun au double en mémoire, joué sur SQL Server réel contre le dépôt JPA
 * (ADR-0175, ADR-0229) : chaque appel sous la portée de l'établissement qu'il vise.
 */
@DisplayName("Dépôt JPA des cibles d'indicateurs sur SQL Server : contrat commun aux SGBD")
class DepotCiblesDIndicateursJpaSurSqlServerTest extends ContratJpaSurSqlServer {

    @Autowired private DepotCiblesDIndicateurs depot;

    @Nested
    @DisplayName("Contrat du dépôt des cibles d'indicateurs")
    class Contrat extends ContratDuDepotDesCiblesDIndicateurs {

        @Override
        protected DepotCiblesDIndicateurs depot() {
            return sousLaPortee(DepotCiblesDIndicateurs.class, depot);
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return etablissementNeuf();
        }

        @Override
        protected IdentifiantValeur service(IdentifiantEtablissement etablissement) {
            return valeurDeReferentiel(etablissement, "service-offert", null);
        }
    }
}
