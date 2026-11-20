package ca.vinaitsolution.telesoin.domain.planification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.horaire.Annulation;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Critères 2.7, 5.5 et 5.11 — remplacer un participant d'une occurrence, la suspendre avec les services de
 * son usager et la reprendre, sans rien effacer (ADR-0044).
 */
@DisplayName("Continuité d'une occurrence : remplacement, suspension, reprise")
class ContinuiteDeLOccurrenceTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-11-23T15:00:00Z");
    private static final LocalDate JOUR = LocalDate.of(2026, 11, 25);
    private static final IdentifiantValeur ABSENCE = new IdentifiantValeur(new UUID(4, 1));
    private static final MotifDeChangement MOTIF = MotifDeChangement.de(ABSENCE, "Congé de maladie");
    private static final UUID SUSPENSION = new UUID(5, 5);

    private static OccurrenceDIntervention occurrence() {
        Instant debut = Instant.parse("2026-11-25T14:00:00Z");
        return new OccurrenceDIntervention(new UUID(7, 7), new UUID(9, 9), ICI, new IdentifiantEquipe(new UUID(1, 1)),
                Optional.of(new IdentifiantUsager(new UUID(2, 2))), JOUR, new Intervalle(debut, debut.plusSeconds(3600)),
                false, null, List.of(participant("inf.a")));
    }

    private static Participant participant(String intervenant) {
        return new Participant(intervenant, "pilote", MAINTENANT, null, List.of());
    }

    private static Retrait retrait(String sortant, String entrant) {
        return new Retrait(sortant, entrant, MOTIF, "pilote", MAINTENANT, Optional.empty());
    }

    @Nested
    @DisplayName("Motif d'un geste de continuité")
    class Motif {

        @Test
        @DisplayName("une valeur du référentiel, une précision rognée et facultative")
        void motif() {
            assertThat(MOTIF.precision()).contains("Congé de maladie");
            assertThat(MotifDeChangement.de(ABSENCE, "   ").precision()).isEmpty();
            assertThat(new MotifDeChangement(ABSENCE, null).precision()).isEmpty();
            assertThatThrownBy(() -> MotifDeChangement.de(null, "x")).hasMessageContaining("choisissez un motif");
            assertThatThrownBy(() -> MotifDeChangement.de(ABSENCE, "x".repeat(513)))
                    .hasMessageContaining("512");
            assertThat(MotifDeChangement.de(ABSENCE, "x".repeat(512)).precision()).isPresent();
        }
    }

    @Nested
    @DisplayName("Retrait d'un participant")
    class UnRetrait {

        @Test
        @DisplayName("nomme le retiré, le remplaçant, le motif, l'auteur et la date")
        void exigences() {
            assertThatThrownBy(() -> new Retrait(null, "b", MOTIF, "p", MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Retrait(" ", "b", MOTIF, "p", MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Retrait("a", null, MOTIF, "p", MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Retrait("a", " ", MOTIF, "p", MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Retrait("a", "b", null, "p", MAINTENANT, null))
                    .hasMessageContaining("motif");
            assertThatThrownBy(() -> new Retrait("a", "b", MOTIF, null, MAINTENANT, null))
                    .hasMessageContaining("auteur");
            assertThatThrownBy(() -> new Retrait("a", "b", MOTIF, " ", MAINTENANT, null))
                    .hasMessageContaining("auteur");
            assertThatThrownBy(() -> new Retrait("a", "b", MOTIF, "p", null, null))
                    .hasMessageContaining("auteur");
            assertThatThrownBy(() -> new Retrait(" a ", "a", MOTIF, "p", MAINTENANT, null))
                    .hasMessageContaining("lui-même");
            Retrait lu = new Retrait(" a ", " b ", MOTIF, "p", MAINTENANT, null);
            assertThat(lu.intervenant()).isEqualTo("a");
            assertThat(lu.remplacant()).isEqualTo("b");
            assertThat(lu.transfert()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Remplacer un participant (critères 2.7 et 5.5)")
    class Remplacer {

        @Test
        @DisplayName("le remplaçant prend la place; le retrait reste lisible")
        void remplace() {
            OccurrenceDIntervention remplacee = occurrence().remplacer(retrait("inf.a", "inf.b"), participant("inf.b"));
            assertThat(remplacee.intervenants()).containsExactly("inf.b");
            assertThat(remplacee.retraits()).extracting(Retrait::intervenant).containsExactly("inf.a");
            assertThat(remplacee.retraits().get(0).motif()).isEqualTo(MOTIF);
        }

        @Test
        @DisplayName("le remplaçant assigné est celui du retrait, et le retiré participe")
        void coherence() {
            assertThatThrownBy(() -> occurrence().remplacer(retrait("inf.a", "inf.b"), participant("inf.c")))
                    .hasMessageContaining("celui que nomme");
            assertThatThrownBy(() -> occurrence().remplacer(retrait("inf.z", "inf.b"), participant("inf.b")))
                    .hasMessageContaining("ne participe pas");
        }

        @Test
        @DisplayName("un participant déjà présent ou déjà retiré n'y revient pas")
        void unique() {
            OccurrenceDIntervention conjointe = occurrence().accueillir(List.of(participant("inf.b")));
            assertThatThrownBy(() -> conjointe.remplacer(retrait("inf.a", "inf.b"), participant("inf.b")))
                    .hasMessageContaining("participe déjà");
            OccurrenceDIntervention remplacee = occurrence().remplacer(retrait("inf.a", "inf.b"), participant("inf.b"));
            assertThatThrownBy(() -> remplacee.accueillir(List.of(participant("inf.a"))))
                    .hasMessageContaining("retiré");
            assertThatThrownBy(() -> remplacee.remplacer(retrait("inf.b", "inf.a"), participant("inf.a")))
                    .hasMessageContaining("retiré");
        }

        @Test
        @DisplayName("ni sur une occurrence annulée, ni sur une occurrence suspendue")
        void prevueSeulement() {
            Annulation annulation = new Annulation("pilote", MAINTENANT, "Annulée");
            assertThatThrownBy(() -> occurrence().annuler(annulation)
                    .remplacer(retrait("inf.a", "inf.b"), participant("inf.b"))).hasMessageContaining("annulée");
            assertThatThrownBy(() -> occurrence().suspendre(SUSPENSION)
                    .remplacer(retrait("inf.a", "inf.b"), participant("inf.b"))).hasMessageContaining("suspendue");
        }
    }

    @Nested
    @DisplayName("Suspendre et reprendre (critère 5.11)")
    class SuspendreEtReprendre {

        @Test
        @DisplayName("suspendue, elle garde ses participants et n'est plus prévue; reprise, elle l'est de nouveau")
        void suspendre() {
            OccurrenceDIntervention prevue = occurrence();
            assertThat(prevue.estPrevue()).isTrue();
            assertThat(prevue.suspensionEventuelle()).isEmpty();
            OccurrenceDIntervention suspendue = prevue.suspendre(SUSPENSION);
            assertThat(suspendue.estSuspendue()).isTrue();
            assertThat(suspendue.estActive()).isTrue();
            assertThat(suspendue.estPrevue()).isFalse();
            assertThat(suspendue.suspensionEventuelle()).contains(SUSPENSION);
            assertThat(suspendue.intervenants()).containsExactly("inf.a");
            OccurrenceDIntervention reprise = suspendue.reprendre(SUSPENSION);
            assertThat(reprise.estPrevue()).isTrue();
            assertThat(reprise).isEqualTo(prevue);
        }

        @Test
        @DisplayName("suspendue, elle ne reçoit personne et ne se déplace pas; elle s'annule encore")
        void enAttente() {
            OccurrenceDIntervention suspendue = occurrence().suspendre(SUSPENSION);
            assertThatThrownBy(() -> suspendue.accueillir(List.of(participant("inf.b"))))
                    .hasMessageContaining("suspendue");
            assertThatThrownBy(() -> suspendue.deplacer(suspendue.periode(), ZoneId.of("America/Toronto"), MAINTENANT))
                    .hasMessageContaining("suspendue");
            assertThatThrownBy(() -> suspendue.suspendre(SUSPENSION)).hasMessageContaining("suspendue");
            OccurrenceDIntervention annulee = suspendue.annuler(new Annulation("pilote", MAINTENANT, "Décès"));
            assertThat(annulee.estActive()).isFalse();
            assertThat(annulee.estPrevue()).isFalse();
            assertThat(annulee.suspensionEventuelle()).contains(SUSPENSION);
            assertThatThrownBy(() -> annulee.reprendre(SUSPENSION)).hasMessageContaining("annulée");
        }

        @Test
        @DisplayName("une suspension nommée; seule la suspension qui la tient la reprend")
        void seuleLaSienne() {
            assertThatThrownBy(() -> occurrence().suspendre(null)).hasMessageContaining("nommée");
            assertThatThrownBy(() -> occurrence().reprendre(SUSPENSION)).hasMessageContaining("n'est pas tenue");
            assertThatThrownBy(() -> occurrence().suspendre(SUSPENSION).reprendre(new UUID(6, 6)))
                    .hasMessageContaining("n'est pas tenue");
            Annulation annulation = new Annulation("pilote", MAINTENANT, "Annulée");
            assertThatThrownBy(() -> occurrence().annuler(annulation).suspendre(SUSPENSION))
                    .hasMessageContaining("annulée");
        }

        @Test
        @DisplayName("la forme complète garde suspension et retraits; sans retraits, la liste est vide")
        void formeComplete() {
            OccurrenceDIntervention o = occurrence();
            OccurrenceDIntervention complete = new OccurrenceDIntervention(o.identifiant(), o.intervention(), ICI,
                    o.equipe(), o.usager(), o.jour(), o.periode(), false, null, o.participants(), SUSPENSION, null);
            assertThat(complete.retraits()).isEmpty();
            assertThat(complete.estSuspendue()).isTrue();
        }
    }
}
