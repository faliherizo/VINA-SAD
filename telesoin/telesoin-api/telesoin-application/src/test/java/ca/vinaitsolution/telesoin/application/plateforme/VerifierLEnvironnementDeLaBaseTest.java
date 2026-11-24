package ca.vinaitsolution.telesoin.application.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.plateforme.BaseDeProductionHorsDeLaProduction;
import ca.vinaitsolution.telesoin.domain.plateforme.BaseHorsProductionEnProduction;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotEmpreinteDEnvironnement;
import ca.vinaitsolution.telesoin.domain.plateforme.EmpreinteDEnvironnement;
import ca.vinaitsolution.telesoin.domain.plateforme.EmpreinteDisparue;
import ca.vinaitsolution.telesoin.domain.plateforme.NatureDEnvironnement;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Vérifier l'environnement de la base au démarrage (Devis 16.12, ADR-0086)")
class VerifierLEnvironnementDeLaBaseTest {

    private static final Instant MAINTENANT = Instant.parse("2027-03-02T17:00:00Z");
    private static final UUID NOUVEL_IDENTIFIANT = new UUID(16, 12);
    private static final UUID AUTRE_IDENTIFIANT = new UUID(86, 1);

    /** Base en mémoire : vide (en attente), estampillée, ou sans plus aucune empreinte. */
    private static final class BaseEnMemoire implements DepotEmpreinteDEnvironnement {
        private Optional<EmpreinteDEnvironnement> empreinte = Optional.empty();
        private boolean disparue;
        private EmpreinteDEnvironnement devancee;

        @Override
        public Optional<EmpreinteDEnvironnement> lire() {
            if (disparue) {
                throw new EmpreinteDisparue();
            }
            return empreinte;
        }

        @Override
        public EmpreinteDEnvironnement estampiller(EmpreinteDEnvironnement proposee) {
            empreinte = Optional.of(devancee == null ? proposee : devancee);
            return empreinte.get();
        }
    }

    private final BaseEnMemoire base = new BaseEnMemoire();
    private final VerifierLEnvironnementDeLaBase verifier = new VerifierLEnvironnementDeLaBase(base,
            Clock.fixed(MAINTENANT, ZoneOffset.UTC), () -> NOUVEL_IDENTIFIANT);

    private static EmpreinteDEnvironnement estampillee(NatureDEnvironnement nature) {
        return new EmpreinteDEnvironnement(nature, AUTRE_IDENTIFIANT, MAINTENANT.minusSeconds(86_400),
                "anonymisation PV-2027-03 par resp.exploitation");
    }

    @Test
    @DisplayName("une base en attente reçoit la nature déclarée au premier démarrage, ce qui n'interdit rien")
    void estampilleUneBaseEnAttente() {
        VerifierLEnvironnementDeLaBase.Verification verification = verifier.executer(NatureDEnvironnement.TEST);

        assertThat(verification.estampillee()).isTrue();
        assertThat(verification.empreinte()).isEqualTo(new EmpreinteDEnvironnement(NatureDEnvironnement.TEST,
                NOUVEL_IDENTIFIANT, MAINTENANT, EmpreinteDEnvironnement.PREMIER_DEMARRAGE));
        assertThat(base.lire()).contains(verification.empreinte());
    }

    @Test
    @DisplayName("une base estampillée de la même nature admet l'instance sans être réécrite")
    void admetSansReecrire() {
        base.empreinte = Optional.of(estampillee(NatureDEnvironnement.FORMATION));

        VerifierLEnvironnementDeLaBase.Verification verification = verifier.executer(NatureDEnvironnement.FORMATION);

        assertThat(verification.estampillee()).isFalse();
        assertThat(verification.empreinte().identifiant()).isEqualTo(AUTRE_IDENTIFIANT);
    }

    @Test
    @DisplayName("une instance de test refuse une base de production restaurée")
    void refuseLaProductionEnTest() {
        base.empreinte = Optional.of(estampillee(NatureDEnvironnement.PRODUCTION));

        assertThatThrownBy(() -> verifier.executer(NatureDEnvironnement.TEST))
                .isInstanceOf(BaseDeProductionHorsDeLaProduction.class);
    }

    @Test
    @DisplayName("une instance de production refuse une base de formation")
    void refuseLaFormationEnProduction() {
        base.empreinte = Optional.of(estampillee(NatureDEnvironnement.FORMATION));

        assertThatThrownBy(() -> verifier.executer(NatureDEnvironnement.PRODUCTION))
                .isInstanceOf(BaseHorsProductionEnProduction.class);
    }

    @Test
    @DisplayName("devancée par une autre instance, la vérification porte sur l'empreinte inscrite la première")
    void devanceeParUneAutreInstance() {
        base.devancee = estampillee(NatureDEnvironnement.PRODUCTION);

        assertThatThrownBy(() -> verifier.executer(NatureDEnvironnement.FORMATION))
                .isInstanceOf(BaseDeProductionHorsDeLaProduction.class);
    }

    @Test
    @DisplayName("une base qui a perdu son empreinte n'est jamais ré-estampillée d'office")
    void disparue() {
        base.disparue = true;

        assertThatThrownBy(() -> verifier.executer(NatureDEnvironnement.TEST)).isInstanceOf(EmpreinteDisparue.class);
    }
}
