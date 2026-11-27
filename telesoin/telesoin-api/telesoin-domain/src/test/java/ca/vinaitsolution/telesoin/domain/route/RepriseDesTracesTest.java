package ca.vinaitsolution.telesoin.domain.route;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.route.BilanDeReprise.Compte;
import ca.vinaitsolution.telesoin.domain.route.BilanDeReprise.Declencheur;
import ca.vinaitsolution.telesoin.domain.route.BilanDeReprise.Passage;
import ca.vinaitsolution.telesoin.domain.route.BilanDeReprise.Statut;
import ca.vinaitsolution.telesoin.domain.route.ReconstitutionDeTrace.Issue;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** La reprise des tracés des plans antérieurs au tracé (critère 6.3, ADR-0144). */
@DisplayName("Reprise des tracés manquants (ADR-0144)")
class RepriseDesTracesTest {

    private static final Coordonnees CLSC = new Coordonnees(48.4489, -68.5230);
    private static final Coordonnees ERABLES = new Coordonnees(48.43, -68.54);
    private static final Instant LE = Instant.parse("2026-11-27T08:00:00Z");
    private static final UUID VERSION = UUID.randomUUID();
    private static final UUID VISITE = UUID.randomUUID();
    private static final IdentifiantEquipe EQUIPE = new IdentifiantEquipe(UUID.randomUUID());
    private static final LocalDate JOUR = LocalDate.of(2026, 11, 20);
    private static final PlanDeRoutes.Route ROUTE = new PlanDeRoutes.Route("inf.a", List.of(new PlanDeRoutes.Etape(
            VISITE, LE, LE.plusSeconds(2700), 600, 2500)), 600, 2500);
    private static final RouteSansTrace SANS_TRACE = new RouteSansTrace(VERSION, EQUIPE, JOUR, ROUTE);
    private static final TraceDeRoute TRACE = new TraceDeRoute(Polyligne.encoder(List.of(CLSC, ERABLES, CLSC)),
            List.of(CLSC, ERABLES, CLSC));

    @Nested
    @DisplayName("route à retracer")
    class Route {

        @Test
        @DisplayName("elle nomme son intervenant et ses visites dans l'ordre planifié")
        void visites() {
            assertThat(SANS_TRACE.intervenant()).isEqualTo("inf.a");
            assertThat(SANS_TRACE.visites()).containsExactly(VISITE);
        }

        @Test
        @DisplayName("refus : incomplète, ou qui a déjà son tracé")
        void refus() {
            assertThatThrownBy(() -> new RouteSansTrace(null, EQUIPE, JOUR, ROUTE)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("version");
            assertThatThrownBy(() -> new RouteSansTrace(VERSION, null, JOUR, ROUTE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RouteSansTrace(VERSION, EQUIPE, null, ROUTE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RouteSansTrace(VERSION, EQUIPE, JOUR, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RouteSansTrace(VERSION, EQUIPE, JOUR, ROUTE.avecTrace(TRACE)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà son tracé");
        }
    }

    @Nested
    @DisplayName("issue d'une route reprise")
    class Reconstitution {

        @Test
        @DisplayName("reconstituée : le tracé porte l'instant de sa reconstitution, la route planifiée ne change pas")
        void reconstituee() {
            ReconstitutionDeTrace faite = ReconstitutionDeTrace.reconstituee(SANS_TRACE, TRACE, LE);

            assertThat(faite.issue()).isEqualTo(Issue.RECONSTITUE);
            assertThat(faite.version()).isEqualTo(VERSION);
            assertThat(faite.intervenant()).isEqualTo("inf.a");
            assertThat(faite.trace()).hasValueSatisfying(trace -> {
                assertThat(trace.reconstitution()).contains(LE);
                assertThat(trace.points()).containsExactly(CLSC, ERABLES, CLSC);
            });
            assertThat(TRACE.reconstitution()).as("le tracé calculé à la planification n'en porte pas").isEmpty();
            assertThat(new TraceDeRoute(TRACE.polyligne(), TRACE.passages(), null).reconstitution())
                    .as("une reconstitution absente vaut aucune").isEmpty();
        }

        @Test
        @DisplayName("sans tracé : sans chemin sur le réseau, ou lieux inconnus")
        void sansTrace() {
            assertThat(ReconstitutionDeTrace.sansTrace(SANS_TRACE, Issue.SANS_CHEMIN, LE).trace()).isEmpty();
            assertThat(ReconstitutionDeTrace.sansTrace(SANS_TRACE, Issue.LIEUX_INCONNUS, LE).issue())
                    .isEqualTo(Issue.LIEUX_INCONNUS);
            assertThat(new ReconstitutionDeTrace(VERSION, "inf.a", Issue.SANS_CHEMIN, null, LE).trace()).isEmpty();
        }

        @Test
        @DisplayName("refus : incomplète, tracé sans reconstitution, reconstitution sans tracé")
        void refus() {
            assertThatThrownBy(() -> new ReconstitutionDeTrace(null, "inf.a", Issue.SANS_CHEMIN, Optional.empty(), LE))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("version");
            assertThatThrownBy(() -> new ReconstitutionDeTrace(VERSION, null, Issue.SANS_CHEMIN, Optional.empty(), LE))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ReconstitutionDeTrace(VERSION, " ", Issue.SANS_CHEMIN, Optional.empty(), LE))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ReconstitutionDeTrace(VERSION, "inf.a", null, Optional.empty(), LE))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ReconstitutionDeTrace(VERSION, "inf.a", Issue.SANS_CHEMIN, Optional.empty(),
                    null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ReconstitutionDeTrace(VERSION, "inf.a", Issue.SANS_CHEMIN, Optional.of(TRACE),
                    LE)).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Seule une route reconstituée");
            assertThatThrownBy(() -> ReconstitutionDeTrace.reconstituee(SANS_TRACE, null, LE))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Seule une route reconstituée");
            assertThatThrownBy(() -> TRACE.reconstitueLe(null)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("instant");
        }
    }

    @Nested
    @DisplayName("lot et bilan d'un passage")
    class Bilan {

        private final Passage passage = new Passage(UUID.randomUUID(), IdentifiantEtablissement.capitaleNationale(),
                Declencheur.ORDONNANCEUR, "ordonnanceur", LE);

        @Test
        @DisplayName("le lot est borné de 1 à 1000; 100 par défaut")
        void lot() {
            assertThat(TailleDeLot.PAR_DEFAUT.valeur()).isEqualTo(100);
            assertThat(new TailleDeLot(1).valeur()).isEqualTo(1);
            assertThat(new TailleDeLot(TailleDeLot.MAXIMUM).valeur()).isEqualTo(1000);
            assertThatThrownBy(() -> new TailleDeLot(0)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("1 à 1000");
            assertThatThrownBy(() -> new TailleDeLot(1001)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("le compte additionne chaque issue")
        void compte() {
            Compte compte = Compte.AUCUNE.plus(Issue.RECONSTITUE).plus(Issue.RECONSTITUE).plus(Issue.SANS_CHEMIN)
                    .plus(Issue.LIEUX_INCONNUS);

            assertThat(compte).isEqualTo(new Compte(2, 1, 1));
            assertThat(compte.examinees()).isEqualTo(4);
            assertThatThrownBy(() -> new Compte(-1, 0, 0)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Compte(0, -1, 0)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Compte(0, 0, -1)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("sans moteur, rien n'est fait, et le bilan le dit")
        void sansMoteur() {
            BilanDeReprise bilan = BilanDeReprise.sansMoteur(passage);

            assertThat(bilan.statut()).isEqualTo(Statut.MOTEUR_ABSENT);
            assertThat(bilan.compte()).isEqualTo(Compte.AUCUNE);
            assertThat(bilan.fin()).isEqualTo(bilan.debut());
            assertThat(bilan.declencheur()).isEqualTo(Declencheur.ORDONNANCEUR);
            assertThat(bilan.par()).isEqualTo("ordonnanceur");
            assertThat(bilan.etablissement()).isEqualTo(IdentifiantEtablissement.capitaleNationale());
            assertThat(bilan.identifiant()).isEqualTo(passage.identifiant());
        }

        @Test
        @DisplayName("conclu : en défaut si le moteur a cessé de répondre, à poursuivre si le lot était plein, sinon terminé")
        void conclure() {
            Instant fin = LE.plusSeconds(30);
            TailleDeLot deux = new TailleDeLot(2);

            assertThat(BilanDeReprise.conclure(passage, fin, new Compte(1, 0, 0), deux, true).statut())
                    .isEqualTo(Statut.MOTEUR_EN_DEFAUT);
            assertThat(BilanDeReprise.conclure(passage, fin, new Compte(1, 1, 0), deux, false).statut())
                    .isEqualTo(Statut.A_POURSUIVRE);
            assertThat(BilanDeReprise.conclure(passage, fin, new Compte(1, 0, 0), deux, false))
                    .satisfies(bilan -> {
                        assertThat(bilan.statut()).isEqualTo(Statut.TERMINEE);
                        assertThat(bilan.fin()).isEqualTo(fin);
                    });
        }

        @Test
        @DisplayName("refus : bilan incomplet, fini avant d'avoir commencé, ou sans moteur avec des routes")
        void refus() {
            UUID id = UUID.randomUUID();
            IdentifiantEtablissement ici = IdentifiantEtablissement.capitaleNationale();
            List<Runnable> incomplets = List.of(
                    () -> new BilanDeReprise(null, ici, Declencheur.EXPLOITATION, "x", LE, LE, Statut.TERMINEE, Compte.AUCUNE),
                    () -> new BilanDeReprise(id, null, Declencheur.EXPLOITATION, "x", LE, LE, Statut.TERMINEE, Compte.AUCUNE),
                    () -> new BilanDeReprise(id, ici, null, "x", LE, LE, Statut.TERMINEE, Compte.AUCUNE),
                    () -> new BilanDeReprise(id, ici, Declencheur.EXPLOITATION, null, LE, LE, Statut.TERMINEE, Compte.AUCUNE),
                    () -> new BilanDeReprise(id, ici, Declencheur.EXPLOITATION, " ", LE, LE, Statut.TERMINEE, Compte.AUCUNE),
                    () -> new BilanDeReprise(id, ici, Declencheur.EXPLOITATION, "x", null, LE, Statut.TERMINEE, Compte.AUCUNE),
                    () -> new BilanDeReprise(id, ici, Declencheur.EXPLOITATION, "x", LE, null, Statut.TERMINEE, Compte.AUCUNE),
                    () -> new BilanDeReprise(id, ici, Declencheur.EXPLOITATION, "x", LE, LE, null, Compte.AUCUNE),
                    () -> new BilanDeReprise(id, ici, Declencheur.EXPLOITATION, "x", LE, LE, Statut.TERMINEE, null));
            incomplets.forEach(incomplet -> assertThatThrownBy(incomplet::run).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("porte son établissement"));
            assertThatThrownBy(() -> new BilanDeReprise(id, ici, Declencheur.EXPLOITATION, "x", LE, LE.minusSeconds(1),
                    Statut.TERMINEE, Compte.AUCUNE)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("ne finit pas avant");
            assertThatThrownBy(() -> new BilanDeReprise(id, ici, Declencheur.EXPLOITATION, "x", LE, LE,
                    Statut.MOTEUR_ABSENT, new Compte(1, 0, 0))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("Sans service d'itinéraires");
        }
    }
}
