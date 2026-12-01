package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.doubles.RsipaEnMemoire;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.usager.DepotEvaluationsRsipa;
import ca.vinaitsolution.telesoin.domain.usager.DepotFormatsRsipa;
import ca.vinaitsolution.telesoin.domain.usager.RepertoireRsipaDesUsagers;
import ca.vinaitsolution.telesoin.domain.usager.UsagerApparie;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;

/** Les doubles en mémoire de l'import du RSIPA tiennent les contrats de leurs ports (ADR-0177). */
@DisplayName("Import du RSIPA en mémoire — contrats des ports")
class RsipaEnMemoireTest {

    private static final AtomicInteger ETABLISSEMENTS = new AtomicInteger();
    private static final List<String> NAMS = List.of("TREL48031201", "GAGM52061505", "COTR41092102", "BOUJ37110506",
            "LAVS45520801", "PELA39070400", "ROYD44011701", "FORG50083001");

    private static IdentifiantEtablissement nouveau() {
        return new IdentifiantEtablissement("essai-" + ETABLISSEMENTS.incrementAndGet());
    }

    @Nested
    @DisplayName("évaluations")
    class Evaluations extends ContratDuDepotDesEvaluationsRsipa {

        private final RsipaEnMemoire.Evaluations depot = new RsipaEnMemoire.Evaluations();

        @Override
        protected DepotEvaluationsRsipa depot() {
            return depot;
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return nouveau();
        }

        @Override
        protected IdentifiantUsager usager(IdentifiantEtablissement etablissement) {
            return new IdentifiantUsager(UUID.randomUUID());
        }
    }

    @Nested
    @DisplayName("formats")
    class Formats extends ContratDuDepotDesFormatsRsipa {

        private final RsipaEnMemoire.Formats depot = new RsipaEnMemoire.Formats();

        @Override
        protected DepotFormatsRsipa depot() {
            return depot;
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return nouveau();
        }
    }

    @Nested
    @DisplayName("répertoire")
    class Repertoire extends ContratDuRepertoireRsipaDesUsagers {

        private final RsipaEnMemoire.Repertoire repertoire = new RsipaEnMemoire.Repertoire();
        private final AtomicInteger rang = new AtomicInteger();

        @Override
        protected RepertoireRsipaDesUsagers repertoire() {
            return repertoire;
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return nouveau();
        }

        @Override
        protected UsagerApparie inscrire(IdentifiantEtablissement etablissement, String nom, String prenom,
                                         NumeroAssuranceMaladie nam, Map<String, String> identifiants) {
            return repertoire.inscrire(etablissement, new UsagerApparie(new IdentifiantUsager(UUID.randomUUID()), nom,
                    prenom, naissance()), nam, identifiants);
        }

        @Override
        protected NumeroAssuranceMaladie nam() {
            return new NumeroAssuranceMaladie(NAMS.get(rang.getAndIncrement() % NAMS.size()));
        }
    }
}
