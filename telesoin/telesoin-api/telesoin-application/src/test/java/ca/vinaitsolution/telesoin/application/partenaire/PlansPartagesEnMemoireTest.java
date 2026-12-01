package ca.vinaitsolution.telesoin.application.partenaire;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.PlansPartagesEnMemoire;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.AccesAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPlansPartages;
import ca.vinaitsolution.telesoin.domain.partenaire.InscriptionAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.PartenaireAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.PlanVise;
import ca.vinaitsolution.telesoin.domain.partenaire.PorteeDeLaLecture;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le double en mémoire tient le contrat du dépôt des plans partagés (ADR-0178). */
@DisplayName("Plans partagés en mémoire — contrat du dépôt")
class PlansPartagesEnMemoireTest extends ContratDuDepotDesPlansPartages {

    private final PlansPartagesEnMemoire depot = new PlansPartagesEnMemoire();
    private final AtomicInteger etablissements = new AtomicInteger();

    @Override
    protected DepotPlansPartages depot() {
        return depot;
    }

    @Override
    protected IdentifiantEtablissement etablissement() {
        return new IdentifiantEtablissement("essai-" + etablissements.incrementAndGet());
    }

    @Override
    protected UUID partenaire(IdentifiantEtablissement etablissement) {
        return UUID.randomUUID();
    }

    @Override
    protected IdentifiantUsager usager(IdentifiantEtablissement etablissement) {
        return new IdentifiantUsager(UUID.randomUUID());
    }

    @Test
    @DisplayName("un retrait de ce qui n'a jamais été inscrit répond faux")
    void retraitInconnu() {
        IdentifiantEtablissement ici = etablissement();
        PartenaireAuPlan jamais = new PartenaireAuPlan(UUID.randomUUID(), ici,
                new PlanVise(UUID.randomUUID(), usager(ici)), new PartenaireAuPlan.Engagement(UUID.randomUUID(),
                "Rôle", Optional.empty()), new InscriptionAuPlan("a", Instant.EPOCH), Optional.empty());
        AccesAuPlan jamaisOuvert = new AccesAuPlan(UUID.randomUUID(), ici, jamais.identifiant(), jamais.vise(),
                jamais.partenaire(), new AccesAuPlan.Lecture(PorteeDeLaLecture.PLAN_COMPLET, LocalDate.EPOCH),
                new InscriptionAuPlan("a", Instant.EPOCH), Optional.empty());

        assertThat(depot.retirer(jamais)).isFalse();
        assertThat(depot.retirer(jamaisOuvert)).isFalse();
    }
}
