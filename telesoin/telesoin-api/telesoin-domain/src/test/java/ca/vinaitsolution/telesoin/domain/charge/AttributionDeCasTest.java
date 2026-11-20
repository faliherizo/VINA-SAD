package ca.vinaitsolution.telesoin.domain.charge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Critère 5.10 (ADR-0045) : attribuer un usager, terminer l'attribution, en ajout seul. */
@DisplayName("Attribution de cas (critère 5.10)")
class AttributionDeCasTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final LocalDate AUJOURD_HUI = LocalDate.of(2027, 3, 15);
    private static final Instant MAINTENANT = Instant.parse("2027-03-15T14:00:00Z");
    private static final Trace PILOTE = new Trace("pilote", MAINTENANT);
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(new UUID(1, 1));
    private static final IdentifiantUsager MARCEL = new IdentifiantUsager(new UUID(1, 2));
    private static final RoleAupresDeLUsager PIVOT = new RoleAupresDeLUsager(new IdentifiantValeur(new UUID(2, 1)), true);
    private static final RoleAupresDeLUsager PROFESSIONNEL =
            new RoleAupresDeLUsager(new IdentifiantValeur(new UUID(2, 2)), false);

    private static AttributionDeCas attribuer(IdentifiantUsager usager, String intervenant, RoleAupresDeLUsager role,
                                              LocalDate debut) {
        return AttributionDeCas.attribuer(UUID.randomUUID(), ICI,
                new AttributionDeCas.Attribution(usager, intervenant, role, debut, PILOTE), AUJOURD_HUI);
    }

    private static AttributionDeCas.Fin fin(LocalDate le) {
        return new AttributionDeCas.Fin(le, " Départ de l'intervenante ", PILOTE);
    }

    @Nested
    @DisplayName("attribuer")
    class Attribuer {

        @Test
        @DisplayName("une attribution d'hier ou d'aujourd'hui est acceptée, l'intervenant épuré, sans fin")
        void accepte() {
            AttributionDeCas attribution = attribuer(LOUISE, "  inf.a ", PIVOT, AUJOURD_HUI.minusDays(1));

            assertThat(attribution.intervenant()).isEqualTo("inf.a");
            assertThat(attribution.fin()).isEmpty();
            assertThat(attribution.estActiveLe(AUJOURD_HUI)).isTrue();
            assertThat(attribution.estActiveLe(AUJOURD_HUI.minusDays(2))).isFalse();
            assertThat(attribuer(LOUISE, "inf.a", PIVOT, AUJOURD_HUI).debut()).isEqualTo(AUJOURD_HUI);
        }

        @Test
        @DisplayName("une attribution à venir est refusée")
        void aVenir() {
            assertThatThrownBy(() -> attribuer(LOUISE, "inf.a", PIVOT, AUJOURD_HUI.plusDays(1)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("au plus tard aujourd'hui");
        }

        @Test
        @DisplayName("l'intervenant, le premier jour et l'usager sont obligatoires")
        void obligatoires() {
            assertThatThrownBy(() -> attribuer(LOUISE, " ", PIVOT, AUJOURD_HUI)).hasMessageContaining("quel intervenant");
            assertThatThrownBy(() -> attribuer(LOUISE, null, PIVOT, AUJOURD_HUI)).hasMessageContaining("quel intervenant");
            assertThatThrownBy(() -> attribuer(LOUISE, "x".repeat(129), PIVOT, AUJOURD_HUI))
                    .hasMessageContaining("128 caractères");
            assertThatThrownBy(() -> attribuer(LOUISE, "inf.a", PIVOT, null)).hasMessageContaining("à compter de quel jour");
            assertThatThrownBy(() -> attribuer(null, "inf.a", PIVOT, AUJOURD_HUI)).hasMessageContaining("nomme son usager");
            assertThatThrownBy(() -> new AttributionDeCas(null, ICI, LOUISE, "inf.a", PIVOT, AUJOURD_HUI, PILOTE, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AttributionDeCas(UUID.randomUUID(), null, LOUISE, "inf.a", PIVOT, AUJOURD_HUI,
                    PILOTE, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AttributionDeCas(UUID.randomUUID(), ICI, LOUISE, "inf.a", null, AUJOURD_HUI,
                    PILOTE, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AttributionDeCas(UUID.randomUUID(), ICI, LOUISE, "inf.a", PIVOT, AUJOURD_HUI,
                    null, null)).isInstanceOf(RegleMetierViolee.class);
            assertThat(new AttributionDeCas(UUID.randomUUID(), ICI, LOUISE, "inf.a", PIVOT, AUJOURD_HUI, PILOTE, null)
                    .fin()).isEmpty();
        }

        @Test
        @DisplayName("le rôle et la trace sont obligatoires")
        void roleEtTrace() {
            assertThatThrownBy(() -> new RoleAupresDeLUsager(null, true)).hasMessageContaining("choisissez le rôle");
            assertThatThrownBy(() -> new Trace(null, MAINTENANT)).hasMessageContaining("auteur");
            assertThatThrownBy(() -> new Trace(" ", MAINTENANT)).hasMessageContaining("auteur");
            assertThatThrownBy(() -> new Trace("pilote", null)).hasMessageContaining("auteur");
        }
    }

    @Nested
    @DisplayName("compatibilité avec les attributions de l'usager")
    class Compatibilite {

        @Test
        @DisplayName("le même intervenant n'a pas deux fois le même usager")
        void memeIntervenant() {
            AttributionDeCas existante = attribuer(LOUISE, "inf.a", PROFESSIONNEL, AUJOURD_HUI.minusDays(10));
            AttributionDeCas nouvelle = attribuer(LOUISE, "inf.a", PIVOT, AUJOURD_HUI);

            assertThatThrownBy(() -> nouvelle.exigerCompatibleAvec(List.of(existante)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà attribué à inf.a");
        }

        @Test
        @DisplayName("un rôle exclusif n'a qu'un titulaire à la fois")
        void roleExclusif() {
            AttributionDeCas pivot = attribuer(LOUISE, "inf.a", PIVOT, AUJOURD_HUI.minusDays(10));
            AttributionDeCas autrePivot = attribuer(LOUISE, "inf.b", PIVOT, AUJOURD_HUI);

            assertThatThrownBy(() -> autrePivot.exigerCompatibleAvec(List.of(pivot)))
                    .hasMessageContaining("un titulaire à la fois").hasMessageContaining("inf.a");
        }

        @Test
        @DisplayName("un rôle partagé, un autre usager ou une attribution terminée ne gênent pas")
        void compatibles() {
            AttributionDeCas professionnel = attribuer(LOUISE, "inf.a", PROFESSIONNEL, AUJOURD_HUI.minusDays(10));
            AttributionDeCas pivotDeMarcel = attribuer(MARCEL, "inf.a", PIVOT, AUJOURD_HUI.minusDays(10));
            AttributionDeCas ancienPivot = attribuer(LOUISE, "inf.c", PIVOT, AUJOURD_HUI.minusDays(20))
                    .terminer(fin(AUJOURD_HUI.minusDays(1)), AUJOURD_HUI);
            AttributionDeCas autrePivotPartage = attribuer(LOUISE, "inf.d", PROFESSIONNEL, AUJOURD_HUI.minusDays(3));

            assertThatCode(() -> attribuer(LOUISE, "inf.b", PROFESSIONNEL, AUJOURD_HUI)
                    .exigerCompatibleAvec(List.of(professionnel, pivotDeMarcel, ancienPivot, autrePivotPartage)))
                    .doesNotThrowAnyException();
            assertThatCode(() -> attribuer(LOUISE, "inf.b", PIVOT, AUJOURD_HUI)
                    .exigerCompatibleAvec(List.of(professionnel, pivotDeMarcel, ancienPivot)))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("une attribution rétroactive recouvre celle qui s'est terminée après son début")
        void retroactive() {
            AttributionDeCas ancienPivot = attribuer(LOUISE, "inf.c", PIVOT, AUJOURD_HUI.minusDays(20))
                    .terminer(fin(AUJOURD_HUI.minusDays(1)), AUJOURD_HUI);

            assertThatThrownBy(() -> attribuer(LOUISE, "inf.b", PIVOT, AUJOURD_HUI.minusDays(5))
                    .exigerCompatibleAvec(List.of(ancienPivot))).hasMessageContaining("inf.c");
        }
    }

    @Nested
    @DisplayName("terminer")
    class Terminer {

        @Test
        @DisplayName("une fin datée et motivée termine l'attribution, qui ne compte plus ce jour-là")
        void termine() {
            AttributionDeCas attribution = attribuer(LOUISE, "inf.a", PIVOT, AUJOURD_HUI.minusDays(10));

            AttributionDeCas terminee = attribution.terminer(fin(AUJOURD_HUI), AUJOURD_HUI);

            assertThat(terminee.fin()).hasValueSatisfying(fin -> {
                assertThat(fin.motif()).isEqualTo("Départ de l'intervenante");
                assertThat(fin.le()).isEqualTo(AUJOURD_HUI);
            });
            assertThat(terminee.estActiveLe(AUJOURD_HUI.minusDays(1))).isTrue();
            assertThat(terminee.estActiveLe(AUJOURD_HUI)).isFalse();
            assertThat(attribution.fin()).as("l'attribution d'origine ne change pas").isEmpty();
        }

        @Test
        @DisplayName("une attribution erronée se termine le jour même de son début")
        void memeJour() {
            AttributionDeCas terminee = attribuer(LOUISE, "inf.a", PIVOT, AUJOURD_HUI)
                    .terminer(fin(AUJOURD_HUI), AUJOURD_HUI);

            assertThat(terminee.estActiveLe(AUJOURD_HUI)).isFalse();
        }

        @Test
        @DisplayName("on ne termine pas deux fois, ni avant le début, ni dans l'avenir")
        void refus() {
            AttributionDeCas attribution = attribuer(LOUISE, "inf.a", PIVOT, AUJOURD_HUI.minusDays(10));
            AttributionDeCas terminee = attribution.terminer(fin(AUJOURD_HUI), AUJOURD_HUI);

            assertThatThrownBy(() -> terminee.terminer(fin(AUJOURD_HUI), AUJOURD_HUI))
                    .hasMessageContaining("déjà pris fin");
            assertThatThrownBy(() -> attribution.terminer(fin(AUJOURD_HUI.minusDays(11)), AUJOURD_HUI))
                    .hasMessageContaining("entre le début");
            assertThatThrownBy(() -> attribution.terminer(fin(AUJOURD_HUI.plusDays(1)), AUJOURD_HUI))
                    .hasMessageContaining("entre le début");
        }

        @Test
        @DisplayName("la fin dit quand, pourquoi et qui")
        void finComplete() {
            assertThatThrownBy(() -> new AttributionDeCas.Fin(null, "motif", PILOTE)).hasMessageContaining("quel jour");
            assertThatThrownBy(() -> new AttributionDeCas.Fin(AUJOURD_HUI, "motif", null)).hasMessageContaining("quel jour");
            assertThatThrownBy(() -> new AttributionDeCas.Fin(AUJOURD_HUI, null, PILOTE)).hasMessageContaining("pourquoi");
            assertThatThrownBy(() -> new AttributionDeCas.Fin(AUJOURD_HUI, "  ", PILOTE)).hasMessageContaining("pourquoi");
            assertThatThrownBy(() -> new AttributionDeCas.Fin(AUJOURD_HUI, "m".repeat(501), PILOTE))
                    .hasMessageContaining("500 caractères");
            assertThat(new AttributionDeCas.Fin(AUJOURD_HUI, "m".repeat(500), PILOTE).motif()).hasSize(500);
        }
    }

    @Test
    @DisplayName("la répartition compte les usagers distincts de chaque intervenant")
    void repartition() {
        RepartitionDesCas repartition = RepartitionDesCas.de(List.of(
                attribuer(LOUISE, "inf.a", PIVOT, AUJOURD_HUI), attribuer(LOUISE, "inf.a", PROFESSIONNEL, AUJOURD_HUI),
                attribuer(MARCEL, "inf.a", PROFESSIONNEL, AUJOURD_HUI), attribuer(MARCEL, "inf.b", PIVOT, AUJOURD_HUI)));

        assertThat(repartition.usagersDe("inf.a")).containsExactlyInAnyOrder(LOUISE, MARCEL);
        assertThat(repartition.usagersDe("inf.b")).containsExactly(MARCEL);
        assertThat(repartition.usagersDe("inf.z")).isEmpty();
        assertThat(repartition.intervenants()).containsExactlyInAnyOrder("inf.a", "inf.b");
        assertThat(repartition.usagers()).containsExactlyInAnyOrder(LOUISE, MARCEL);
        assertThat(Optional.of(RepartitionDesCas.de(List.of()).usagers())).hasValue(java.util.Set.of());
    }
}
