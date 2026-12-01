package ca.vinaitsolution.telesoin.domain.partenaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires.Avancement;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires.ContenuDuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires.ElementDuContenu;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires.PlanDecrit;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires.Porteurs;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Addenda 1, Q18 (ADR-0178) : un partenaire externe nommé au plan, son accès en lecture seule borné par une date de fin,
 * et ce qu'il en lit — refus par défaut, minimum nécessaire.
 */
@DisplayName("Partenaires nommés au plan et accès en lecture seule (addenda 1, Q18)")
class PartenairesAuPlanTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-CN");
    private static final Instant MIDI = Instant.parse("2027-03-10T17:00:00Z");
    private static final LocalDate AUJOURDHUI = LocalDate.of(2027, 3, 10);
    private static final UUID PLAN = new UUID(0x91, 1);
    private static final UUID EESAD = new UUID(0x84, 1);
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(new UUID(3, 1));
    private static final PlanVise VISE = new PlanVise(PLAN, LOUISE);
    private static final InscriptionAuPlan INSCRIPTION = new InscriptionAuPlan("inf.gagnon", MIDI);
    private static final RetraitAuPlan RETRAIT = new RetraitAuPlan("inf.gagnon", MIDI, "Fin du service");

    private static PartenaireAuPlan nomination(Optional<String> personneRessource) {
        return new PartenaireAuPlan(new UUID(0x77, 1), ICI, VISE,
                new PartenaireAuPlan.Engagement(EESAD, "Aide à l'hygiène", personneRessource), INSCRIPTION, null);
    }

    private static AccesAuPlan acces(PorteeDeLaLecture portee, LocalDate jusquAu) {
        return AccesAuPlan.accorder(new UUID(0xAC, 1), nomination(Optional.empty()),
                new AccesAuPlan.Lecture(portee, jusquAu), INSCRIPTION, AUJOURDHUI);
    }

    private static ElementDuContenu element(String objectif, List<String> partenaires) {
        return new ElementDuContenu(UUID.randomUUID(), "Hygiène", objectif, "Bain", new Porteurs(List.of(), partenaires),
                new Avancement(Optional.empty(), "Actif", Optional.empty()));
    }

    @Nested
    @DisplayName("la nomination")
    class Nomination {

        @Test
        @DisplayName("nomme le partenaire, son rôle et, au besoin, la personne-ressource à qui seule l'accès s'ouvre")
        void nomme() {
            PartenaireAuPlan sansPersonne = nomination(Optional.empty());
            PartenaireAuPlan avecJulie = nomination(Optional.of("  eesad.julie "));

            assertThat(sansPersonne.partenaire()).isEqualTo(EESAD);
            assertThat(sansPersonne.estActive()).isTrue();
            assertThat(sansPersonne.retrait()).isEmpty();
            assertThat(sansPersonne.ouverteA("eesad.paul")).isTrue();
            assertThat(avecJulie.engagement().personneRessource()).contains("eesad.julie");
            assertThat(avecJulie.ouverteA("EESAD.JULIE")).isTrue();
            assertThat(avecJulie.ouverteA("eesad.paul")).isFalse();
        }

        @Test
        @DisplayName("une personne-ressource vide ou absente veut dire : tout compte rattaché")
        void personneVide() {
            assertThat(new PartenaireAuPlan.Engagement(EESAD, "Rôle", Optional.of("  ")).personneRessource()).isEmpty();
            assertThat(new PartenaireAuPlan.Engagement(EESAD, "Rôle", null).personneRessource()).isEmpty();
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"   "})
        @DisplayName("refuse un rôle absent")
        void roleAbsent(String role) {
            assertThatThrownBy(() -> new PartenaireAuPlan.Engagement(EESAD, role, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("son rôle au plan");
        }

        @Test
        @DisplayName("refuse un rôle trop long ou un partenaire absent")
        void roleTropLong() {
            assertThatThrownBy(() -> new PartenaireAuPlan.Engagement(EESAD, "x".repeat(301), Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("300 caractères");
            assertThatThrownBy(() -> new PartenaireAuPlan.Engagement(null, "Rôle", Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(new PartenaireAuPlan.Engagement(EESAD, " " + "x".repeat(300) + " ", Optional.empty()).role())
                    .hasSize(300);
        }

        @Test
        @DisplayName("exige identifiant, établissement, plan visé, engagement et inscription")
        void exigeTout() {
            PartenaireAuPlan.Engagement engagement = new PartenaireAuPlan.Engagement(EESAD, "Rôle", Optional.empty());
            UUID id = UUID.randomUUID();
            assertThatThrownBy(() -> new PartenaireAuPlan(null, ICI, VISE, engagement, INSCRIPTION, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("nomme son plan");
            assertThatThrownBy(() -> new PartenaireAuPlan(id, null, VISE, engagement, INSCRIPTION, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PartenaireAuPlan(id, ICI, null, engagement, INSCRIPTION, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PartenaireAuPlan(id, ICI, VISE, null, INSCRIPTION, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PartenaireAuPlan(id, ICI, VISE, engagement, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("se retire une fois, motivée, sans rien perdre de ce qu'elle disait")
        void retrait() {
            PartenaireAuPlan nommee = nomination(Optional.empty());
            PartenaireAuPlan retiree = nommee.retirer(RETRAIT);

            assertThat(retiree.estActive()).isFalse();
            assertThat(retiree.retrait()).contains(RETRAIT);
            assertThat(retiree.engagement()).isEqualTo(nommee.engagement());
            assertThatThrownBy(() -> retiree.retirer(RETRAIT)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("déjà retiré");
            assertThatThrownBy(() -> nommee.retirer(null)).isInstanceOf(NullPointerException.class);
        }
    }

    @Nested
    @DisplayName("les inscriptions et retraits")
    class InscriptionsEtRetraits {

        @Test
        @DisplayName("une inscription est imputable et datée")
        void inscription() {
            assertThatThrownBy(() -> new InscriptionAuPlan(null, MIDI)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("imputable et daté");
            assertThatThrownBy(() -> new InscriptionAuPlan(" ", MIDI)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new InscriptionAuPlan("inf.a", null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un retrait dit qui, quand et pourquoi, en 500 caractères au plus")
        void retrait() {
            assertThat(new RetraitAuPlan("inf.a", MIDI, "  Fin  ").motif()).isEqualTo("Fin");
            assertThat(new RetraitAuPlan("inf.a", MIDI, "x".repeat(500)).motif()).hasSize(500);
            assertThatThrownBy(() -> new RetraitAuPlan("inf.a", MIDI, "x".repeat(501)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("500 caractères");
            assertThatThrownBy(() -> new RetraitAuPlan("inf.a", MIDI, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RetraitAuPlan("inf.a", MIDI, "  ")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RetraitAuPlan(null, MIDI, "Fin")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RetraitAuPlan(" ", MIDI, "Fin")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RetraitAuPlan("inf.a", null, "Fin")).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("le plan visé nomme le plan et l'usager")
        void planVise() {
            assertThatThrownBy(() -> new PlanVise(null, LOUISE)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("le plan et l'usager");
            assertThatThrownBy(() -> new PlanVise(PLAN, null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une lecture du plan nomme son accès, le compte, l'instant et une version")
        void consultation() {
            UUID id = UUID.randomUUID();
            UUID acces = UUID.randomUUID();
            ConsultationDuPlanPartage lue = new ConsultationDuPlanPartage(id, ICI, acces, VISE, "eesad.julie", MIDI, 2);
            assertThat(lue.version()).isEqualTo(2);
            assertThatThrownBy(() -> new ConsultationDuPlanPartage(null, ICI, acces, VISE, "j", MIDI, 1))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("version lue");
            assertThatThrownBy(() -> new ConsultationDuPlanPartage(id, null, acces, VISE, "j", MIDI, 1))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ConsultationDuPlanPartage(id, ICI, null, VISE, "j", MIDI, 1))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ConsultationDuPlanPartage(id, ICI, acces, null, "j", MIDI, 1))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ConsultationDuPlanPartage(id, ICI, acces, VISE, null, MIDI, 1))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ConsultationDuPlanPartage(id, ICI, acces, VISE, " ", MIDI, 1))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ConsultationDuPlanPartage(id, ICI, acces, VISE, "j", null, 1))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ConsultationDuPlanPartage(id, ICI, acces, VISE, "j", MIDI, 0))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("l'accès en lecture seule")
    class Acces {

        @Test
        @DisplayName("s'accorde sur une nomination active, jusqu'à une date d'aujourd'hui à un an")
        void accorde() {
            AccesAuPlan ouvert = acces(PorteeDeLaLecture.ELEMENTS_QUI_LE_CONCERNENT, AUJOURDHUI);

            assertThat(ouvert.partenaire()).isEqualTo(EESAD);
            assertThat(ouvert.vise()).isEqualTo(VISE);
            assertThat(ouvert.etablissement()).isEqualTo(ICI);
            assertThat(ouvert.nomination()).isEqualTo(new UUID(0x77, 1));
            assertThat(ouvert.estActif()).isTrue();
            assertThat(acces(PorteeDeLaLecture.PLAN_COMPLET, AUJOURDHUI.plusDays(365)).lecture().jusquAu())
                    .isEqualTo(AUJOURDHUI.plusDays(365));
        }

        @Test
        @DisplayName("refuse une fin passée ou au-delà d'un an : l'accès se renouvelle plutôt que de rester ouvert")
        void bornes() {
            assertThatThrownBy(() -> acces(PorteeDeLaLecture.PLAN_COMPLET, AUJOURDHUI.minusDays(1)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("2028-03-09")
                    .hasMessageContaining("365 jours");
            assertThatThrownBy(() -> acces(PorteeDeLaLecture.PLAN_COMPLET, AUJOURDHUI.plusDays(366)))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse de s'accorder sur une nomination retirée")
        void nominationRetiree() {
            PartenaireAuPlan retiree = nomination(Optional.empty()).retirer(RETRAIT);
            assertThatThrownBy(() -> AccesAuPlan.accorder(UUID.randomUUID(), retiree,
                    new AccesAuPlan.Lecture(PorteeDeLaLecture.PLAN_COMPLET, AUJOURDHUI), INSCRIPTION, AUJOURDHUI))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("nommez-le de nouveau");
        }

        @Test
        @DisplayName("exige sa portée, sa fin, et tout ce qui le rattache")
        void exigeTout() {
            AccesAuPlan.Lecture lecture = new AccesAuPlan.Lecture(PorteeDeLaLecture.PLAN_COMPLET, AUJOURDHUI);
            UUID id = UUID.randomUUID();
            assertThatThrownBy(() -> new AccesAuPlan.Lecture(null, AUJOURDHUI)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("sa portée et sa date de fin");
            assertThatThrownBy(() -> new AccesAuPlan.Lecture(PorteeDeLaLecture.PLAN_COMPLET, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AccesAuPlan(null, ICI, id, VISE, EESAD, lecture, INSCRIPTION, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("nomme sa nomination");
            assertThatThrownBy(() -> new AccesAuPlan(id, null, id, VISE, EESAD, lecture, INSCRIPTION, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AccesAuPlan(id, ICI, null, VISE, EESAD, lecture, INSCRIPTION, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AccesAuPlan(id, ICI, id, null, EESAD, lecture, INSCRIPTION, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AccesAuPlan(id, ICI, id, VISE, null, lecture, INSCRIPTION, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AccesAuPlan(id, ICI, id, VISE, EESAD, null, INSCRIPTION, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AccesAuPlan(id, ICI, id, VISE, EESAD, lecture, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("est en vigueur jusqu'à sa date de fin comprise, échu le lendemain, retiré une fois")
        void etats() {
            AccesAuPlan ouvert = acces(PorteeDeLaLecture.PLAN_COMPLET, AUJOURDHUI.plusDays(5));
            assertThat(ouvert.etatAu(AUJOURDHUI.plusDays(5))).isEqualTo(EtatDeLAccesAuPlan.EN_VIGUEUR);
            assertThat(ouvert.etatAu(AUJOURDHUI.plusDays(6))).isEqualTo(EtatDeLAccesAuPlan.ECHU);

            AccesAuPlan retire = ouvert.retirer(RETRAIT);
            assertThat(retire.estActif()).isFalse();
            assertThat(retire.etatAu(AUJOURDHUI)).isEqualTo(EtatDeLAccesAuPlan.RETIRE);
            assertThat(retire.retrait()).contains(RETRAIT);
            assertThatThrownBy(() -> retire.retirer(RETRAIT)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("déjà retiré");
            assertThatThrownBy(() -> ouvert.retirer(null)).isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("ne se lit qu'en vigueur, sur sa nomination active ouverte au compte, l'usager consentant")
        void lisible() {
            AccesAuPlan ouvert = acces(PorteeDeLaLecture.ELEMENTS_QUI_LE_CONCERNENT, AUJOURDHUI.plusDays(5));
            PartenaireAuPlan nommee = nomination(Optional.empty());
            PartenaireAuPlan pourJulie = nomination(Optional.of("eesad.julie"));
            PartenaireAuPlan autreNomination = new PartenaireAuPlan(UUID.randomUUID(), ICI, VISE,
                    nommee.engagement(), INSCRIPTION, null);
            PartenaireAuPlan autrePartenaire = new PartenaireAuPlan(nommee.identifiant(), ICI, VISE,
                    new PartenaireAuPlan.Engagement(UUID.randomUUID(), "Rôle", Optional.empty()), INSCRIPTION, null);

            assertThat(ouvert.lisiblePar(nommee, "eesad.paul", AUJOURDHUI, true)).isTrue();
            assertThat(ouvert.lisiblePar(nommee, "eesad.paul", AUJOURDHUI, false)).as("usager qui refuse").isFalse();
            assertThat(ouvert.lisiblePar(nommee, "eesad.paul", AUJOURDHUI.plusDays(6), true)).as("échu").isFalse();
            assertThat(ouvert.retirer(RETRAIT).lisiblePar(nommee, "eesad.paul", AUJOURDHUI, true)).as("retiré")
                    .isFalse();
            assertThat(ouvert.lisiblePar(nommee.retirer(RETRAIT), "eesad.paul", AUJOURDHUI, true))
                    .as("nomination retirée").isFalse();
            assertThat(ouvert.lisiblePar(pourJulie, "eesad.paul", AUJOURDHUI, true)).as("autre compte").isFalse();
            assertThat(ouvert.lisiblePar(pourJulie, "eesad.julie", AUJOURDHUI, true)).isTrue();
            assertThat(ouvert.lisiblePar(autreNomination, "eesad.paul", AUJOURDHUI, true)).as("autre nomination")
                    .isFalse();
            assertThat(ouvert.lisiblePar(autrePartenaire, "eesad.paul", AUJOURDHUI, true)).as("autre partenaire")
                    .isFalse();
        }

        @Test
        @DisplayName("ouvre le plan complet seulement si l'accès le dit et que le type du partenaire le montre")
        void portee() {
            ElementDuContenu sien = element("Hygiène assurée", List.of(" eésad de la côte "));
            ElementDuContenu autre = element("Repas livrés", List.of("Popote roulante"));
            ElementDuContenu interne = element("Plaie cicatrisée", List.of());
            List<ElementDuContenu> elements = List.of(sien, autre, interne);
            AccesAuPlan complet = acces(PorteeDeLaLecture.PLAN_COMPLET, AUJOURDHUI);
            AccesAuPlan restreint = acces(PorteeDeLaLecture.ELEMENTS_QUI_LE_CONCERNENT, AUJOURDHUI);

            assertThat(complet.porteeEffective(true)).isEqualTo(PorteeDeLaLecture.PLAN_COMPLET);
            assertThat(complet.porteeEffective(false)).isEqualTo(PorteeDeLaLecture.ELEMENTS_QUI_LE_CONCERNENT);
            assertThat(restreint.porteeEffective(true)).isEqualTo(PorteeDeLaLecture.ELEMENTS_QUI_LE_CONCERNENT);
            assertThat(complet.elementsLisibles(elements, "EÉSAD de la Côte", true)).containsExactly(sien, autre,
                    interne);
            assertThat(complet.elementsLisibles(elements, "EÉSAD de la Côte", false)).containsExactly(sien);
            assertThat(restreint.elementsLisibles(elements, "EÉSAD de la Côte", true)).containsExactly(sien);
            assertThat(restreint.elementsLisibles(elements, "Inconnu", true)).as("refus par défaut").isEmpty();
        }
    }

    @Test
    @DisplayName("le contenu lu par le port est figé, et un élément dit s'il concerne un partenaire par son nom")
    void contenu() {
        ElementDuContenu element = element("Hygiène", List.of("EÉSAD de la Côte"));
        java.util.ArrayList<ElementDuContenu> elements = new java.util.ArrayList<>(List.of(element));
        ContenuDuPlan contenu = new ContenuDuPlan(new PlanDecrit(PLAN, LOUISE, "PSI", "PSI de Louise", true), 2,
                AUJOURDHUI, elements);
        elements.clear();

        assertThat(contenu.elements()).containsExactly(element);
        assertThat(element.concerne("eésad de la côte ")).isTrue();
        assertThat(element.concerne("Popote")).isFalse();
        assertThat(new Porteurs(null, null).responsables()).isEmpty();
        assertThat(new Porteurs(null, null).partenaires()).isEmpty();
    }
}
