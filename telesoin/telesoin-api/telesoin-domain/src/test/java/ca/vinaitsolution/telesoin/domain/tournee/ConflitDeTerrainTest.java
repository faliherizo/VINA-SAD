package ca.vinaitsolution.telesoin.domain.tournee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.tournee.DecisionDeReconciliation.Sens;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue.Emetteur;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue.Issue;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Critère 6.9 du Devis (ADR-0084) : une saisie de terrain en conflit s'applique ou s'écarte, une fois. */
@DisplayName("Réconciliation d'une saisie de terrain en conflit (critère 6.9)")
class ConflitDeTerrainTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("ICI");
    private static final IdentifiantUsager JEANNE = new IdentifiantUsager(UUID.randomUUID());
    private static final Instant MAINTENANT = Instant.parse("2027-03-02T15:00:00Z");
    private static final Emetteur EMETTEUR = new Emetteur(ICI, "inf.terrain");

    private static OperationRecue recue(NatureDOperation nature, Issue issue, Optional<IdentifiantUsager> usager) {
        return new OperationRecue(UUID.randomUUID(), EMETTEUR, new OperationDeTerrain(UUID.randomUUID(), nature,
                UUID.randomUUID(), 0, MAINTENANT.minusSeconds(86_400)), usager, issue, MAINTENANT.minusSeconds(3_600));
    }

    private static OperationRecue enConflit(NatureDOperation nature) {
        return recue(nature, Issue.enConflit("Version changée", Optional.of(UUID.randomUUID()), "Confirmation : …",
                "statut=x"), Optional.of(JEANNE));
    }

    @Nested
    @DisplayName("Le conflit")
    class Conflit {

        @Test
        @DisplayName("n'existe que pour une saisie en conflit qui vise un usager")
        void enConflitSeulement() {
            assertThatThrownBy(() -> new ConflitDeTerrain(null, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ConflitDeTerrain(recue(NatureDOperation.NOTE_D_INTERVENTION,
                    Issue.appliquee(), Optional.of(JEANNE)), Optional.empty())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ConflitDeTerrain(recue(NatureDOperation.NOTE_D_INTERVENTION,
                    Issue.enConflit("Règle", Optional.empty(), "Note"), Optional.empty()), Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("usager");

            ConflitDeTerrain conflit = new ConflitDeTerrain(enConflit(NatureDOperation.NOTE_D_INTERVENTION), null);

            assertThat(conflit.estDecide()).isFalse();
            assertThat(conflit.usager()).isEqualTo(JEANNE);
            assertThat(conflit.recue().issue().rejouable()).contains("statut=x");
        }

        @Test
        @DisplayName("ne porte que la décision de sa propre saisie")
        void saPropreDecision() {
            OperationRecue recue = enConflit(NatureDOperation.NOTE_D_INTERVENTION);
            DecisionDeReconciliation ailleurs = new ConflitDeTerrain(enConflit(NatureDOperation.NOTE_D_INTERVENTION),
                    Optional.empty()).ecarter("pil", MAINTENANT, "Doublon");
            DecisionDeReconciliation sienne = new ConflitDeTerrain(recue, Optional.empty())
                    .ecarter("pil", MAINTENANT, "Doublon");

            assertThatThrownBy(() -> new ConflitDeTerrain(recue, Optional.of(ailleurs)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("autre saisie");
            assertThat(new ConflitDeTerrain(recue, Optional.of(sienne)).estDecide()).isTrue();
        }
    }

    @Nested
    @DisplayName("Appliquer")
    class Appliquer {

        @Test
        @DisplayName("une confirmation s'applique sous la version lue, qui est celle de la décision")
        void sousLaVersionLue() {
            ConflitDeTerrain conflit = new ConflitDeTerrain(enConflit(NatureDOperation.CONFIRMATION_DE_SERVICE),
                    Optional.empty());

            DecisionDeReconciliation decision = conflit.appliquer("pil", MAINTENANT, 1, 1);

            assertThat(decision.sens()).isEqualTo(Sens.APPLIQUEE);
            assertThat(decision.versionDuService()).contains(1);
            assertThat(decision.motif()).isEmpty();
            assertThat(decision.reception()).isEqualTo(conflit.recue().identifiant());
            assertThat(decision.etablissement()).isEqualTo(ICI);
            assertThat(decision.usager()).isEqualTo(JEANNE);
        }

        @Test
        @DisplayName("une confirmation dont le service a encore changé n'est pas appliquée")
        void etatChange() {
            ConflitDeTerrain conflit = new ConflitDeTerrain(enConflit(NatureDOperation.CONFIRMATION_DE_SERVICE),
                    Optional.empty());

            assertThatThrownBy(() -> conflit.appliquer("pil", MAINTENANT, 1, 2))
                    .isInstanceOf(EtatChangeDepuisLaLecture.class).hasMessageContaining("version 1 lue, 2 maintenant");
        }

        @Test
        @DisplayName("une note ne remplace rien : elle s'applique quelle que soit la version")
        void noteSansVersion() {
            ConflitDeTerrain conflit = new ConflitDeTerrain(enConflit(NatureDOperation.NOTE_D_INTERVENTION),
                    Optional.empty());

            assertThat(conflit.appliquer("pil", MAINTENANT, 0, 3).versionDuService()).contains(3);
        }

        @Test
        @DisplayName("une saisie déjà décidée ne se décide plus")
        void uneFois() {
            OperationRecue recue = enConflit(NatureDOperation.NOTE_D_INTERVENTION);
            DecisionDeReconciliation prise = new ConflitDeTerrain(recue, Optional.empty())
                    .appliquer("pil", MAINTENANT, 0, 0);
            ConflitDeTerrain decide = new ConflitDeTerrain(recue, Optional.of(prise));

            assertThatThrownBy(() -> decide.appliquer("pil", MAINTENANT, 0, 0)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("déjà été appliquée ou écartée");
            assertThatThrownBy(() -> decide.ecarter("pil", MAINTENANT, "Doublon"))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Écarter, et la décision elle-même")
    class Ecarter {

        @Test
        @DisplayName("écarter exige un motif, borné, sans version")
        void motif() {
            ConflitDeTerrain conflit = new ConflitDeTerrain(enConflit(NatureDOperation.CONFIRMATION_DE_SERVICE),
                    Optional.empty());

            assertThat(conflit.ecarter("pil", MAINTENANT, "  Visite annulée  ").motif()).contains("Visite annulée");
            assertThatThrownBy(() -> conflit.ecarter("pil", MAINTENANT, null)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("exige un motif");
            assertThatThrownBy(() -> conflit.ecarter("pil", MAINTENANT, "  ")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> conflit.ecarter("pil", MAINTENANT, "x".repeat(1001)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("1000");
            assertThat(conflit.ecarter("pil", MAINTENANT, "x".repeat(1000)).motif()).isPresent();
        }

        @Test
        @DisplayName("une décision nomme tout ce qu'elle tranche, et son sens dit ce qu'elle porte")
        void complete() {
            UUID saisie = UUID.randomUUID();
            Optional<Integer> une = Optional.of(1);
            Optional<String> motif = Optional.of("Doublon");

            assertThat(new DecisionDeReconciliation(saisie, ICI, JEANNE, Sens.APPLIQUEE, une, null, "pil", MAINTENANT)
                    .motif()).isEmpty();
            assertThat(new DecisionDeReconciliation(saisie, ICI, JEANNE, Sens.ECARTEE, null, motif, "pil",
                    MAINTENANT).versionDuService()).isEmpty();
            assertThatThrownBy(() -> new DecisionDeReconciliation(null, ICI, JEANNE, Sens.ECARTEE, null, motif, "pil",
                    MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DecisionDeReconciliation(saisie, null, JEANNE, Sens.ECARTEE, null, motif,
                    "pil", MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DecisionDeReconciliation(saisie, ICI, null, Sens.ECARTEE, null, motif, "pil",
                    MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DecisionDeReconciliation(saisie, ICI, JEANNE, null, null, motif, "pil",
                    MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DecisionDeReconciliation(saisie, ICI, JEANNE, Sens.ECARTEE, null, motif,
                    null, MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DecisionDeReconciliation(saisie, ICI, JEANNE, Sens.ECARTEE, null, motif,
                    " ", MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DecisionDeReconciliation(saisie, ICI, JEANNE, Sens.ECARTEE, null, motif,
                    "pil", null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DecisionDeReconciliation(saisie, ICI, JEANNE, Sens.APPLIQUEE, une, motif,
                    "pil", MAINTENANT)).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("sans motif");
            assertThatThrownBy(() -> new DecisionDeReconciliation(saisie, ICI, JEANNE, Sens.APPLIQUEE, null, null,
                    "pil", MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DecisionDeReconciliation(saisie, ICI, JEANNE, Sens.ECARTEE, une, motif,
                    "pil", MAINTENANT)).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("aucune version");
            assertThat(new EtatChangeDepuisLaLecture("changé")).hasMessage("changé");
        }
    }
}
