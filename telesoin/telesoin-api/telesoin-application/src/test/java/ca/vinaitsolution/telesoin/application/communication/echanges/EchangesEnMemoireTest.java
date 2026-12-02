package ca.vinaitsolution.telesoin.application.communication.echanges;

import ca.vinaitsolution.telesoin.application.doubles.AppelsDeFilEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.EchangesEnMemoire;
import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotAppelsDeFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotEchanges;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Fil;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;

/** Les doubles en mémoire des échanges tiennent le même contrat que leurs adaptateurs PostgreSQL (ADR-0182). */
@DisplayName("Échanges en mémoire : contrats des dépôts (ADR-0182)")
class EchangesEnMemoireTest {

    private static IdentifiantEtablissement neuf() {
        return new IdentifiantEtablissement("M-" + UUID.randomUUID().toString().substring(0, 8));
    }

    @Nested
    @DisplayName("Contrat du dépôt des échanges")
    class Echanges extends ContratDuDepotDesEchanges {

        private final EchangesEnMemoire depot = new EchangesEnMemoire();

        @Override
        protected DepotEchanges depot() {
            return depot;
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return neuf();
        }
    }

    @Nested
    @DisplayName("Contrat du dépôt des appels de fil")
    class Appels extends ContratDuDepotDesAppelsDeFil {

        private final AppelsDeFilEnMemoire depot = new AppelsDeFilEnMemoire();

        @Override
        protected DepotAppelsDeFil depot() {
            return depot;
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return neuf();
        }

        @Override
        protected Fil fil(IdentifiantEtablissement etablissement) {
            return groupe(etablissement);
        }
    }
}
