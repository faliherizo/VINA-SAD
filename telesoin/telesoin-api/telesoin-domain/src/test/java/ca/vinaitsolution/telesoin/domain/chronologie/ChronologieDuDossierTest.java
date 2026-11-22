package ca.vinaitsolution.telesoin.domain.chronologie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Critères 3.4 et 3.6 (ADR-0042) — les invariants des éléments, des modifications et des filtres de la
 * chronologie et de l'historique du dossier, cas limites compris. Les scénarios BDD décrivent le
 * comportement; ces essais en éprouvent chaque garde.
 */
@DisplayName("Chronologie et historique du dossier (critères 3.4 et 3.6)")
class ChronologieDuDossierTest {

    private static final Instant JOUR = Instant.parse("2026-11-05T12:00:00Z");
    private static final IdentifiantEquipe EQUIPE = new IdentifiantEquipe(new UUID(9, 1));
    private static final ElementDeChronologie.Reference NOTE =
            new ElementDeChronologie.Reference("n-1", RubriqueDuDossier.NOTE_D_INTERVENTION);

    private static ElementDeChronologie element(String titre, String detail, String auteur) {
        return ElementDeChronologie.de(NOTE, new ElementDeChronologie.Contenu(titre, detail),
                new ElementDeChronologie.Imputation(auteur, Optional.empty(), JOUR, JOUR));
    }

    @Nested
    @DisplayName("Élément de chronologie")
    class Element {

        @Test
        @DisplayName("référence : identifiant et rubrique exigés; la clé distingue deux rubriques")
        void reference() {
            assertThatThrownBy(() -> new ElementDeChronologie.Reference(null, RubriqueDuDossier.ALERTE))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ElementDeChronologie.Reference(" ", RubriqueDuDossier.ALERTE))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ElementDeChronologie.Reference("x", null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(NOTE.cle()).isEqualTo("NOTE_D_INTERVENTION:n-1");
            assertThat(new ElementDeChronologie.Reference("n-1", RubriqueDuDossier.MESURE).cle())
                    .isNotEqualTo(NOTE.cle());
        }

        @Test
        @DisplayName("contenu : titre exigé, épuré et tronqué au-delà de 300 caractères; détail vide absent")
        void contenu() {
            assertThatThrownBy(() -> new ElementDeChronologie.Contenu(null, "d")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ElementDeChronologie.Contenu("  ", "d")).isInstanceOf(RegleMetierViolee.class);
            assertThat(new ElementDeChronologie.Contenu(" Titre ", " détail ")).isEqualTo(
                    new ElementDeChronologie.Contenu("Titre", "détail"));
            assertThat(new ElementDeChronologie.Contenu("T", null).detail()).isNull();
            assertThat(new ElementDeChronologie.Contenu("T", "  ").detail()).isNull();
            String long_ = "a".repeat(ElementDeChronologie.TITRE_MAXIMAL + 5);
            assertThat(new ElementDeChronologie.Contenu(long_, null).titre())
                    .hasSize(ElementDeChronologie.TITRE_MAXIMAL).endsWith("…");
            String juste = "b".repeat(ElementDeChronologie.TITRE_MAXIMAL);
            assertThat(new ElementDeChronologie.Contenu(juste, null).titre()).isEqualTo(juste);
        }

        @Test
        @DisplayName("imputation : deux dates exigées; auteur vide absent; équipe absente par défaut")
        void imputation() {
            assertThatThrownBy(() -> new ElementDeChronologie.Imputation("a", Optional.empty(), null, JOUR))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ElementDeChronologie.Imputation("a", Optional.empty(), JOUR, null))
                    .isInstanceOf(RegleMetierViolee.class);
            ElementDeChronologie.Imputation sansAuteur = new ElementDeChronologie.Imputation(" ", null, JOUR, JOUR);
            assertThat(sansAuteur.auteur()).isNull();
            assertThat(sansAuteur.equipe()).isEmpty();
            assertThat(new ElementDeChronologie.Imputation(null, Optional.of(EQUIPE), JOUR, JOUR).auteur()).isNull();
            assertThat(new ElementDeChronologie.Imputation(" inf ", Optional.of(EQUIPE), JOUR, JOUR).auteur())
                    .isEqualTo("inf");
        }

        @Test
        @DisplayName("annotations : valeurs par défaut, copies immuables")
        void annotations() {
            ElementDeChronologie.Annotations vides = new ElementDeChronologie.Annotations(null, null, null);
            assertThat(vides).isEqualTo(ElementDeChronologie.Annotations.AUCUNE);
            ElementDeChronologie.Annotations pleines = new ElementDeChronologie.Annotations(
                    Set.of(Signalement.ANNULEE), List.of(new ComplementDElement("Annulation", "Motif", null, JOUR)),
                    Optional.of("x"));
            assertThat(pleines.signalements()).containsExactly(Signalement.ANNULEE);
            assertThatThrownBy(() -> pleines.signalements().add(Signalement.TARDIVE))
                    .isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        @DisplayName("élément : référence, contenu et imputation exigés; annotations absentes par défaut")
        void elementExige() {
            ElementDeChronologie.Contenu contenu = new ElementDeChronologie.Contenu("T", null);
            ElementDeChronologie.Imputation imputation = new ElementDeChronologie.Imputation(null, null, JOUR, JOUR);
            assertThatThrownBy(() -> new ElementDeChronologie(null, contenu, imputation, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ElementDeChronologie(NOTE, null, imputation, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ElementDeChronologie(NOTE, contenu, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(new ElementDeChronologie(NOTE, contenu, imputation, null).annotations())
                    .isEqualTo(ElementDeChronologie.Annotations.AUCUNE);
        }

        @Test
        @DisplayName("signaler deux fois cumule les signalements, dans l'ordre de l'énumération")
        void signalements() {
            ElementDeChronologie signale = element("T", null, "a").signale(Signalement.RECTIFICATION)
                    .signale(Signalement.TARDIVE).signale(Signalement.TARDIVE);
            assertThat(signale.annotations().signalements())
                    .containsExactly(Signalement.TARDIVE, Signalement.RECTIFICATION);
            assertThat(Arrays.stream(Signalement.values()).map(Signalement::libelle)).doesNotHaveDuplicates()
                    .allSatisfy(libelle -> assertThat(libelle).isNotBlank());
            assertThat(Arrays.stream(RubriqueDuDossier.values()).map(RubriqueDuDossier::libelle)).doesNotHaveDuplicates()
                    .allSatisfy(libelle -> assertThat(libelle).isNotBlank());
        }

        @Test
        @DisplayName("le texte cherchable réunit titre, détail s'il existe, et compléments")
        void texteCherchable() {
            assertThat(element("Titre", null, "a").texteCherchable()).isEqualTo("Titre");
            assertThat(element("Titre", "Détail", "a")
                    .complete(new ComplementDElement("Addenda", "Suite", "b", JOUR)).texteCherchable())
                    .isEqualTo("Titre\nDétail\nSuite");
        }
    }

    @Nested
    @DisplayName("Complément")
    class Complement {

        @Test
        @DisplayName("nature, texte et instant exigés; auteur vide absent")
        void invariants() {
            assertThatThrownBy(() -> new ComplementDElement(null, "t", "a", JOUR)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ComplementDElement(" ", "t", "a", JOUR)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ComplementDElement("n", null, "a", JOUR)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ComplementDElement("n", " ", "a", JOUR)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ComplementDElement("n", "t", "a", null)).isInstanceOf(RegleMetierViolee.class);
            assertThat(new ComplementDElement(" n ", " t ", " ", JOUR))
                    .isEqualTo(new ComplementDElement("n", "t", null, JOUR));
            assertThat(new ComplementDElement("n", "t", " a ", JOUR).auteur()).isEqualTo("a");
        }
    }

    @Nested
    @DisplayName("Période et filtres")
    class Filtres {

        @Test
        @DisplayName("période ouverte, bornée d'un côté ou des deux; un début égal à la fin est refusé")
        void periode() {
            Instant avant = JOUR.plusSeconds(60);
            assertThat(new PeriodeDuDossier(null, null)).isEqualTo(PeriodeDuDossier.TOUTE);
            assertThat(PeriodeDuDossier.TOUTE.contient(JOUR)).isTrue();
            assertThat(new PeriodeDuDossier(Optional.of(JOUR), Optional.empty()).contient(JOUR)).isTrue();
            assertThat(new PeriodeDuDossier(Optional.of(avant), Optional.empty()).contient(JOUR)).isFalse();
            assertThat(new PeriodeDuDossier(Optional.empty(), Optional.of(JOUR)).contient(JOUR)).isFalse();
            assertThat(new PeriodeDuDossier(Optional.empty(), Optional.of(avant)).contient(JOUR)).isTrue();
            assertThat(new PeriodeDuDossier(Optional.of(JOUR), Optional.of(avant)).contient(JOUR)).isTrue();
            assertThatThrownBy(() -> new PeriodeDuDossier(Optional.of(JOUR), Optional.of(JOUR)))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("filtre : valeurs par défaut; texte vide absent, texte de 200 caractères admis")
        void filtre() {
            FiltreDuDossier defaut = new FiltreDuDossier(null, null, null, (FiltreDuDossier.Objet) null);
            assertThat(defaut).isEqualTo(FiltreDuDossier.AUCUN);
            assertThat(new FiltreDuDossier(Set.of(), null, null, Optional.of("  ")).texte()).isEmpty();
            assertThat(new FiltreDuDossier(Set.of(), null, null, Optional.of("y".repeat(FiltreDuDossier.TEXTE_MAXIMAL)))
                    .texte()).isPresent();
            assertThat(new FiltreDuDossier.Provenance(null, null)).isEqualTo(FiltreDuDossier.Provenance.TOUTE);
            assertThat(new FiltreDuDossier.Provenance(Optional.of(" "), Optional.empty()).auteur()).isEmpty();
            assertThat(FiltreDuDossier.sansAccent("Évaluation À FAIRE")).isEqualTo("evaluation a faire");
        }

        @Test
        @DisplayName("un filtre d'auteur ne retient pas un élément sans auteur")
        void auteurAbsent() {
            FiltreDuDossier filtre = new FiltreDuDossier(Set.of(), null,
                    new FiltreDuDossier.Provenance(Optional.of("inf"), Optional.empty()), Optional.empty());
            assertThat(filtre.retient(element("T", null, null))).isFalse();
            assertThat(filtre.retient(element("T", null, "INF"))).isTrue();
        }

        @Test
        @DisplayName("un filtre d'équipe ne retient que l'équipe visée")
        void equipe() {
            FiltreDuDossier filtre = new FiltreDuDossier(Set.of(), null,
                    new FiltreDuDossier.Provenance(Optional.empty(), Optional.of(EQUIPE)), Optional.empty());
            ElementDeChronologie autre = ElementDeChronologie.de(NOTE, new ElementDeChronologie.Contenu("T", null),
                    new ElementDeChronologie.Imputation("a", Optional.of(new IdentifiantEquipe(new UUID(9, 2))), JOUR,
                            JOUR));
            ElementDeChronologie sienne = ElementDeChronologie.de(NOTE, new ElementDeChronologie.Contenu("T", null),
                    new ElementDeChronologie.Imputation("a", Optional.of(EQUIPE), JOUR, JOUR));
            assertThat(filtre.retient(autre)).isFalse();
            assertThat(filtre.retient(sienne)).isTrue();
        }

        @Test
        @DisplayName("l'historique se filtre sur la rubrique, la période de consignation, l'auteur et le texte")
        void historique() {
            ModificationDuDossier modification = new ModificationDuDossier(NOTE,
                    new ModificationDuDossier.Description("Note d'intervention", List.of("Addenda : chute")), "inf",
                    JOUR);
            assertThat(new FiltreDuDossier(Set.of(RubriqueDuDossier.FICHE_USAGER), null, null, Optional.empty())
                    .retient(modification)).isFalse();
            assertThat(new FiltreDuDossier(Set.of(), new PeriodeDuDossier(Optional.of(JOUR.plusSeconds(1)),
                    Optional.empty()), null, Optional.empty()).retient(modification)).isFalse();
            assertThat(new FiltreDuDossier(Set.of(), null, new FiltreDuDossier.Provenance(Optional.of("ts"),
                    Optional.empty()), Optional.empty()).retient(modification)).isFalse();
            assertThat(new FiltreDuDossier(Set.of(), null, null, Optional.of("CHUTE")).retient(modification)).isTrue();
            assertThat(new FiltreDuDossier(Set.of(), null, null, Optional.of("plan")).retient(modification)).isFalse();
        }
    }

    @Nested
    @DisplayName("Modification du dossier")
    class Modification {

        @Test
        @DisplayName("objet exigé; changements vides ou nuls écartés; référence, description, instant et auteur exigés")
        void invariants() {
            assertThatThrownBy(() -> new ModificationDuDossier.Description(null, List.of()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ModificationDuDossier.Description(" ", List.of()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(new ModificationDuDossier.Description(" Objet ", null).changements()).isEmpty();
            assertThat(new ModificationDuDossier.Description("Objet", Arrays.asList(" a ", null, " ", "b"))
                    .changements()).containsExactly("a", "b");
            ModificationDuDossier.Description description = new ModificationDuDossier.Description("Objet", List.of());
            assertThatThrownBy(() -> new ModificationDuDossier(null, description, "a", JOUR))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ModificationDuDossier(NOTE, null, "a", JOUR))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ModificationDuDossier(NOTE, description, "a", null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ModificationDuDossier(NOTE, description, null, JOUR))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(new ModificationDuDossier(NOTE, description, " a ", JOUR).auteur()).isEqualTo("a");
        }

        @Test
        @DisplayName("l'historique réunit sans doublon et garde ses modifications ordonnées")
        void reunir() {
            ModificationDuDossier modification = new ModificationDuDossier(NOTE,
                    new ModificationDuDossier.Description("Objet", List.of()), "a", JOUR);
            HistoriqueDuDossier historique = HistoriqueDuDossier.reunir(List.of(modification, modification));
            assertThat(historique.modifications()).containsExactly(modification);
            assertThat(historique.page(FiltreDuDossier.AUCUN, new Pagination(0, 10)).total()).isEqualTo(1);
        }
    }

    @Test
    @DisplayName("la chronologie réunit sans doublon et expose ses éléments ordonnés")
    void chronologie() {
        ElementDeChronologie note = element("T", null, "a");
        ChronologieDuDossier chronologie = ChronologieDuDossier.reunir(List.of(note, note));
        assertThat(chronologie.elements()).containsExactly(note);
        assertThat(chronologie.page(FiltreDuDossier.AUCUN, new Pagination(1, 10)).elements()).isEmpty();
    }
}
