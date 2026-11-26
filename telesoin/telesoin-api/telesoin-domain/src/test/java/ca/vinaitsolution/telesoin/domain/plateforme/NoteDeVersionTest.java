package ca.vinaitsolution.telesoin.domain.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Note de version publiée avant la mise à jour (Devis 15.3, ADR-0038)")
class NoteDeVersionTest {

    private static final LocalDate LE_1ER = LocalDate.of(2026, 12, 1);
    private static final LocalDate LE_8 = LocalDate.of(2026, 12, 8);
    private static final UUID IDENTIFIANT = UUID.fromString("00000000-0000-4000-8000-000000000015");
    private static final NoteDeVersion.Signature REDACTION =
            new NoteDeVersion.Signature("exploitation.a", Instant.parse("2026-11-20T15:00:00Z"));
    private static final NoteDeVersion.Signature PUBLICATION =
            new NoteDeVersion.Signature("exploitation.b", Instant.parse("2026-11-25T15:00:00Z"));
    private static final ElementDeNote NOUVEAUTE =
            new ElementDeNote(RubriqueDeNote.NOUVEAUTE, PublicDeLaNote.UTILISATEURS, "  Export JSON Lines  ");
    private static final ElementDeNote ACTION = new ElementDeNote(RubriqueDeNote.ACTION_ATTENDUE,
            PublicDeLaNote.ADMINISTRATEURS, "Relire le dictionnaire");

    private static ContenuDeLaNote contenu(List<ElementDeNote> elements) {
        return new ContenuDeLaNote(" 2.4.0 ", " Version de décembre ", LE_1ER, LE_8, elements);
    }

    private static NoteDeVersion brouillon(List<ElementDeNote> elements) {
        return NoteDeVersion.rediger(IDENTIFIANT, contenu(elements), REDACTION);
    }

    @Nested
    @DisplayName("Élément de note")
    class Element {

        @Test
        @DisplayName("porte une rubrique, un public et un texte rogné")
        void complet() {
            assertThat(NOUVEAUTE.texte()).isEqualTo("Export JSON Lines");
            assertThat(NOUVEAUTE.publicVise()).isEqualTo(PublicDeLaNote.UTILISATEURS);
        }

        @Test
        @DisplayName("refuse rubrique, public ou texte absents, et le texte trop long")
        void refus() {
            assertThatThrownBy(() -> new ElementDeNote(null, PublicDeLaNote.UTILISATEURS, "x"))
                    .isInstanceOf(NoteDeVersionInvalide.class);
            assertThatThrownBy(() -> new ElementDeNote(RubriqueDeNote.NOUVEAUTE, null, "x"))
                    .isInstanceOf(NoteDeVersionInvalide.class);
            assertThatThrownBy(() -> new ElementDeNote(RubriqueDeNote.NOUVEAUTE, PublicDeLaNote.UTILISATEURS, null))
                    .isInstanceOf(NoteDeVersionInvalide.class);
            assertThatThrownBy(() -> new ElementDeNote(RubriqueDeNote.NOUVEAUTE, PublicDeLaNote.UTILISATEURS, " "))
                    .isInstanceOf(NoteDeVersionInvalide.class);
            assertThatThrownBy(() -> new ElementDeNote(RubriqueDeNote.NOUVEAUTE, PublicDeLaNote.UTILISATEURS,
                    "x".repeat(ElementDeNote.LONGUEUR_DU_TEXTE + 1))).isInstanceOf(NoteDeVersionInvalide.class)
                    .hasMessageContaining("1000");
            assertThat(new ElementDeNote(RubriqueDeNote.NOUVEAUTE, PublicDeLaNote.UTILISATEURS,
                    "x".repeat(ElementDeNote.LONGUEUR_DU_TEXTE)).texte()).hasSize(ElementDeNote.LONGUEUR_DU_TEXTE);
        }
    }

    @Nested
    @DisplayName("Contenu de la note")
    class Contenu {

        @Test
        @DisplayName("critère 1.2 (ADR-0122) : version anglaise facultative; lisible en anglais seulement si elle est entière")
        void versionAnglaise() {
            ElementDeNote traduit = new ElementDeNote(RubriqueDeNote.NOUVEAUTE, PublicDeLaNote.UTILISATEURS, "Export",
                    "  JSON Lines export ");
            ContenuDeLaNote entiere = new ContenuDeLaNote("2.4", "Version de décembre", LE_1ER, LE_8, List.of(traduit),
                    " December release ");
            ContenuDeLaNote sansTitre = new ContenuDeLaNote("2.4", "t", LE_1ER, LE_8, List.of(traduit), "  ");
            ContenuDeLaNote enPartie = new ContenuDeLaNote("2.4", "t", LE_1ER, LE_8, List.of(traduit, NOUVEAUTE), "T");

            assertThat(traduit.texteAnglais()).isEqualTo("JSON Lines export");
            assertThat(NOUVEAUTE.texteAnglais()).isNull();
            assertThat(entiere.titreAnglais()).isEqualTo("December release");
            assertThat(entiere.estRedigeeEnAnglais()).isTrue();
            assertThat(sansTitre.titreAnglais()).isNull();
            assertThat(sansTitre.estRedigeeEnAnglais()).isFalse();
            assertThat(enPartie.estRedigeeEnAnglais()).isFalse();
            assertThat(contenu(List.of(NOUVEAUTE)).titreAnglais()).isNull();
            assertThatThrownBy(() -> new ContenuDeLaNote("2.4", "t", LE_1ER, LE_8, List.of(),
                    "x".repeat(ContenuDeLaNote.LONGUEUR_DU_TITRE + 1)))
                    .isInstanceOf(NoteDeVersionInvalide.class).hasMessageContaining("titre anglais");
            assertThatThrownBy(() -> new ElementDeNote(RubriqueDeNote.NOUVEAUTE, PublicDeLaNote.UTILISATEURS, "x",
                    "x".repeat(ElementDeNote.LONGUEUR_DU_TEXTE + 1)))
                    .isInstanceOf(NoteDeVersionInvalide.class).hasMessageContaining("texte anglais");
        }

        @Test
        @DisplayName("rogne numéro et titre, et copie ses éléments")
        void complet() {
            ContenuDeLaNote lu = contenu(List.of(NOUVEAUTE));

            assertThat(lu.numeroDeVersion()).isEqualTo("2.4.0");
            assertThat(lu.titre()).isEqualTo("Version de décembre");
            assertThat(lu.elements()).containsExactly(NOUVEAUTE);
            assertThatThrownBy(() -> lu.elements().add(ACTION)).isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        @DisplayName("exige numéro et titre, dans leurs longueurs")
        void textes() {
            assertThatThrownBy(() -> new ContenuDeLaNote(null, "t", LE_1ER, LE_8, List.of()))
                    .isInstanceOf(NoteDeVersionInvalide.class).hasMessageContaining("numéro de version");
            assertThatThrownBy(() -> new ContenuDeLaNote("2.4", " ", LE_1ER, LE_8, List.of()))
                    .isInstanceOf(NoteDeVersionInvalide.class).hasMessageContaining("titre");
            assertThatThrownBy(() -> new ContenuDeLaNote("9".repeat(ContenuDeLaNote.LONGUEUR_DU_NUMERO + 1), "t",
                    LE_1ER, LE_8, List.of())).isInstanceOf(NoteDeVersionInvalide.class).hasMessageContaining("40");
            assertThat(new ContenuDeLaNote("9".repeat(ContenuDeLaNote.LONGUEUR_DU_NUMERO), "t", LE_1ER, LE_8,
                    List.of()).numeroDeVersion()).hasSize(ContenuDeLaNote.LONGUEUR_DU_NUMERO);
        }

        @Test
        @DisplayName("paraît strictement avant la date d'effet, et porte les deux dates")
        void dates() {
            assertThatThrownBy(() -> new ContenuDeLaNote("2.4", "t", null, LE_8, List.of()))
                    .isInstanceOf(NoteDeVersionInvalide.class);
            assertThatThrownBy(() -> new ContenuDeLaNote("2.4", "t", LE_1ER, null, List.of()))
                    .isInstanceOf(NoteDeVersionInvalide.class);
            assertThatThrownBy(() -> new ContenuDeLaNote("2.4", "t", LE_8, LE_8, List.of()))
                    .isInstanceOf(NoteDeVersionInvalide.class).hasMessageContaining("avant la date d'effet");
            assertThatThrownBy(() -> new ContenuDeLaNote("2.4", "t", LE_8.plusDays(1), LE_8, List.of()))
                    .isInstanceOf(NoteDeVersionInvalide.class);
        }

        @Test
        @DisplayName("compte au plus cent éléments, jamais une liste absente")
        void elements() {
            assertThatThrownBy(() -> new ContenuDeLaNote("2.4", "t", LE_1ER, LE_8, null))
                    .isInstanceOf(NoteDeVersionInvalide.class);
            assertThatThrownBy(() -> new ContenuDeLaNote("2.4", "t", LE_1ER, LE_8,
                    Collections.nCopies(ContenuDeLaNote.ELEMENTS_AU_PLUS + 1, NOUVEAUTE)))
                    .isInstanceOf(NoteDeVersionInvalide.class);
            assertThat(new ContenuDeLaNote("2.4", "t", LE_1ER, LE_8,
                    Collections.nCopies(ContenuDeLaNote.ELEMENTS_AU_PLUS, NOUVEAUTE)).elements()).hasSize(100);
        }

        @Test
        @DisplayName("annonce un changement par une nouveauté ou une modification, non par un impact ou une action")
        void changement() {
            assertThat(contenu(List.of(NOUVEAUTE)).annonceUnChangement()).isTrue();
            assertThat(contenu(List.of(new ElementDeNote(RubriqueDeNote.MODIFICATION, PublicDeLaNote.UTILISATEURS,
                    "m"))).annonceUnChangement()).isTrue();
            assertThat(contenu(List.of(ACTION, new ElementDeNote(RubriqueDeNote.IMPACT_CONNU,
                    PublicDeLaNote.UTILISATEURS, "i"))).annonceUnChangement()).isFalse();
            assertThat(contenu(List.of()).annonceUnChangement()).isFalse();
        }
    }

    @Nested
    @DisplayName("Cycle de la note")
    class Cycle {

        @Test
        @DisplayName("se rédige en brouillon, invisible à l'écran")
        void redaction() {
            NoteDeVersion note = brouillon(List.of(NOUVEAUTE));

            assertThat(note.etat()).isEqualTo(EtatDeLaNote.BROUILLON);
            assertThat(note.identifiant()).isEqualTo(IDENTIFIANT);
            assertThat(note.redaction()).isEqualTo(REDACTION);
            assertThat(note.publication()).isEmpty();
            assertThat(note.estParueLe(LE_8)).isFalse();
        }

        @Test
        @DisplayName("un brouillon se modifie, sa rédaction d'origine gardée")
        void modification() {
            NoteDeVersion modifiee = brouillon(List.of()).modifier(contenu(List.of(NOUVEAUTE, ACTION)));

            assertThat(modifiee.contenu().elements()).containsExactly(NOUVEAUTE, ACTION);
            assertThat(modifiee.redaction()).isEqualTo(REDACTION);
            assertThat(modifiee.etat()).isEqualTo(EtatDeLaNote.BROUILLON);
        }

        @Test
        @DisplayName("se publie avant la date d'effet, puis paraît à sa date de publication")
        void publication() {
            NoteDeVersion publiee = brouillon(List.of(NOUVEAUTE)).publier(PUBLICATION, LE_8.minusDays(1));

            assertThat(publiee.etat()).isEqualTo(EtatDeLaNote.PUBLIEE);
            assertThat(publiee.publication()).contains(PUBLICATION);
            assertThat(publiee.estParueLe(LE_1ER.minusDays(1))).isFalse();
            assertThat(publiee.estParueLe(LE_1ER)).isTrue();
            assertThat(publiee.estEnVigueurLe(LE_8.minusDays(1))).isFalse();
            assertThat(publiee.estEnVigueurLe(LE_8)).isTrue();
        }

        @Test
        @DisplayName("ne se publie plus le jour de la date d'effet ni après")
        void tropTard() {
            assertThatThrownBy(() -> brouillon(List.of(NOUVEAUTE)).publier(PUBLICATION, LE_8))
                    .isInstanceOf(NoteDeVersionInvalide.class).hasMessageContaining("2026-12-08");
        }

        @Test
        @DisplayName("ne se publie pas sans nouveauté ni modification")
        void sansChangement() {
            assertThatThrownBy(() -> brouillon(List.of(ACTION)).publier(PUBLICATION, LE_1ER))
                    .isInstanceOf(NoteDeVersionInvalide.class).hasMessageContaining("nouveauté");
        }

        @Test
        @DisplayName("publiée, elle ne se modifie ni ne se republie")
        void figee() {
            NoteDeVersion publiee = brouillon(List.of(NOUVEAUTE)).publier(PUBLICATION, LE_1ER);

            assertThatThrownBy(() -> publiee.modifier(contenu(List.of(ACTION))))
                    .isInstanceOf(NoteDeVersionInvalide.class).hasMessageContaining("2.4.0");
            assertThatThrownBy(() -> publiee.publier(PUBLICATION, LE_1ER)).isInstanceOf(NoteDeVersionInvalide.class);
        }

        @Test
        @DisplayName("exige identifiant, contenu et rédaction; une signature nomme son auteur et son instant")
        void obligatoires() {
            ContenuDeLaNote lu = contenu(List.of());
            assertThatThrownBy(() -> new NoteDeVersion(null, lu, REDACTION, null))
                    .isInstanceOf(NoteDeVersionInvalide.class);
            assertThatThrownBy(() -> new NoteDeVersion(IDENTIFIANT, null, REDACTION, null))
                    .isInstanceOf(NoteDeVersionInvalide.class);
            assertThatThrownBy(() -> new NoteDeVersion(IDENTIFIANT, lu, null, null))
                    .isInstanceOf(NoteDeVersionInvalide.class);
            assertThatThrownBy(() -> new NoteDeVersion.Signature(null, Instant.EPOCH))
                    .isInstanceOf(NoteDeVersionInvalide.class);
            assertThatThrownBy(() -> new NoteDeVersion.Signature(" ", Instant.EPOCH))
                    .isInstanceOf(NoteDeVersionInvalide.class);
            assertThatThrownBy(() -> new NoteDeVersion.Signature("a", null))
                    .isInstanceOf(NoteDeVersionInvalide.class);
        }
    }

    @Nested
    @DisplayName("Dans les nouveautés")
    class DansLesNouveautes {

        private final VersionDeLApplication version = new VersionDeLApplication("0.1.0", Optional.empty(),
                Optional.empty());

        @Test
        @DisplayName("les annonces vont de la date d'effet la plus lointaine à la plus proche")
        void ordre() {
            NoteDeVersion decembre = brouillon(List.of(NOUVEAUTE));
            NoteDeVersion janvier = NoteDeVersion.rediger(UUID.randomUUID(), new ContenuDeLaNote("2.5.0", "Janvier",
                    LE_8, LocalDate.of(2027, 1, 5), List.of(NOUVEAUTE)), REDACTION);

            Nouveautes nouveautes = new Nouveautes(version, List.of(), List.of(decembre, janvier));

            assertThat(nouveautes.annonces()).containsExactly(janvier, decembre);
        }

        @Test
        @DisplayName("sans annonce, la forme d'avant demeure; des annonces absentes sont refusées")
        void compatibilite() {
            assertThat(new Nouveautes(version, List.of()).annonces()).isEmpty();
            assertThatThrownBy(() -> new Nouveautes(version, List.of(), null))
                    .isInstanceOf(LivraisonInvalide.class);
        }
    }
}
