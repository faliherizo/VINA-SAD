package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.application.sante.ContratDuDepotDuSuiviDeLaMedication;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.sante.DepotAdministrationsDeMedicament;
import ca.vinaitsolution.telesoin.domain.sante.DepotObservationsDeLaMedication;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Le contrat des dépôts du suivi de la médication, commun aux doubles en mémoire, joué sur SQL Server réel contre les
 * dépôts JPA (ADR-0176, ADR-0229) : chaque appel sous la portée de l'établissement qu'il vise.
 */
@DisplayName("Dépôts JPA du suivi de la médication sur SQL Server : contrat commun aux SGBD")
class DepotsDuSuiviDeLaMedicationJpaSurSqlServerTest extends ContratJpaSurSqlServer {

    @Autowired private DepotAdministrationsDeMedicament administrations;
    @Autowired private DepotObservationsDeLaMedication observations;

    @Nested
    @DisplayName("Contrat des dépôts du suivi de la médication")
    class Contrat extends ContratDuDepotDuSuiviDeLaMedication {

        @Override
        protected DepotAdministrationsDeMedicament administrations() {
            return sousLaPortee(DepotAdministrationsDeMedicament.class, administrations);
        }

        @Override
        protected DepotObservationsDeLaMedication observations() {
            return sousLaPortee(DepotObservationsDeLaMedication.class, observations);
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
        protected UUID medicament(IdentifiantEtablissement etablissement, IdentifiantUsager usager) {
            return UUID.randomUUID();
        }

        @Override
        protected IdentifiantValeur voie(IdentifiantEtablissement etablissement) {
            return valeurDeReferentiel(etablissement, "voie-d-administration", null);
        }

        @Override
        protected IdentifiantValeur adhesion(IdentifiantEtablissement etablissement) {
            return valeurDeReferentiel(etablissement, "adhesion-a-la-medication", null);
        }
    }
}
