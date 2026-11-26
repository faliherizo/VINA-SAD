package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.plateforme.ContenuDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotNotesDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.ElementDeNote;
import ca.vinaitsolution.telesoin.domain.plateforme.EtatDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeVersionInvalide;
import ca.vinaitsolution.telesoin.domain.plateforme.PublicDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.RubriqueDeNote;
import ca.vinaitsolution.telesoin.infrastructure.donnees.PerimetreDeLExport;
import ca.vinaitsolution.telesoin.infrastructure.donnees.SchemaDeLaBase;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Devis 15.3 (ADR-0038) — sur la vraie base : un brouillon se remplace en bloc, ses éléments dans
 * leur ordre; une note publiée est figée par la base elle-même; un numéro de version n'a qu'une note;
 * l'export complet emporte les notes publiées comme données communes, jamais les brouillons.
 */
@DisplayName("Notes de version sur PostgreSQL (Devis 15.3, ADR-0038)")
class NotesDeVersionSurPostgresTest extends SurPostgresReel {

    private static final Instant REDIGEE_A = Instant.parse("2026-11-20T15:00:00.123456Z");

    @Autowired private DepotNotesDeVersion depot;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private SchemaDeLaBase schema;

    private static String numero() {
        return "essai-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private static NoteDeVersion brouillon(String numero, List<ElementDeNote> elements) {
        return NoteDeVersion.rediger(UUID.randomUUID(), new ContenuDeLaNote(numero, "Version " + numero,
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 8), elements),
                new NoteDeVersion.Signature("exploitation.a", REDIGEE_A));
    }

    private static ElementDeNote element(RubriqueDeNote rubrique, PublicDeLaNote publicVise, String texte) {
        return new ElementDeNote(rubrique, publicVise, texte);
    }

    @Test
    @DisplayName("un brouillon s'inscrit, se relit et se remplace en bloc, ses éléments dans leur ordre")
    void brouillon() {
        NoteDeVersion note = brouillon(numero(), List.of(
                element(RubriqueDeNote.NOUVEAUTE, PublicDeLaNote.UTILISATEURS, "Export JSON Lines"),
                element(RubriqueDeNote.ACTION_ATTENDUE, PublicDeLaNote.ADMINISTRATEURS, "Relire le dictionnaire")));
        depot.enregistrer(note);

        NoteDeVersion relue = depot.parIdentifiant(note.identifiant()).orElseThrow();
        assertThat(relue.contenu()).isEqualTo(note.contenu());
        assertThat(relue.redaction().a()).isEqualTo(REDIGEE_A.truncatedTo(ChronoUnit.MICROS));
        assertThat(relue.etat()).isEqualTo(EtatDeLaNote.BROUILLON);

        NoteDeVersion modifiee = relue.modifier(new ContenuDeLaNote(note.contenu().numeroDeVersion(), "Retitrée",
                LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 9),
                List.of(element(RubriqueDeNote.IMPACT_CONNU, PublicDeLaNote.UTILISATEURS, "Écran fermé 10 min"))));
        depot.enregistrer(modifiee);

        assertThat(depot.parIdentifiant(note.identifiant()).orElseThrow().contenu()).isEqualTo(modifiee.contenu());
        assertThat(depot.toutes()).extracting(NoteDeVersion::identifiant).contains(note.identifiant());
        assertThat(depot.parIdentifiant(UUID.randomUUID())).isEmpty();
    }

    @Test
    @DisplayName("critère 1.2 (ADR-0122, Liquibase 163) : la version anglaise facultative s'inscrit et se relit")
    void versionAnglaise() {
        NoteDeVersion note = NoteDeVersion.rediger(UUID.randomUUID(), new ContenuDeLaNote(numero(), "Version",
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 8), List.of(
                new ElementDeNote(RubriqueDeNote.NOUVEAUTE, PublicDeLaNote.UTILISATEURS, "Export", "Export"),
                element(RubriqueDeNote.IMPACT_CONNU, PublicDeLaNote.UTILISATEURS, "Écran fermé")), "Release"),
                new NoteDeVersion.Signature("exploitation.a", REDIGEE_A));
        depot.enregistrer(note);

        ContenuDeLaNote relu = depot.parIdentifiant(note.identifiant()).orElseThrow().contenu();
        assertThat(relu).isEqualTo(note.contenu());
        assertThat(relu.titreAnglais()).isEqualTo("Release");
        assertThat(relu.elements()).extracting(ElementDeNote::texteAnglais).containsExactly("Export", null);
        assertThat(relu.estRedigeeEnAnglais()).isFalse();
    }

    @Test
    @DisplayName("publiée, une note est figée par la base : ni elle ni ses éléments ne changent")
    void publieeFigee() {
        NoteDeVersion note = brouillon(numero(), List.of(
                element(RubriqueDeNote.MODIFICATION, PublicDeLaNote.UTILISATEURS, "Menu réorganisé")));
        depot.enregistrer(note);
        NoteDeVersion publiee = note.publier(new NoteDeVersion.Signature("exploitation.b", REDIGEE_A.plusSeconds(60)),
                LocalDate.of(2026, 11, 25));
        depot.enregistrer(publiee);

        NoteDeVersion relue = depot.parIdentifiant(note.identifiant()).orElseThrow();
        assertThat(relue.etat()).isEqualTo(EtatDeLaNote.PUBLIEE);
        assertThat(relue.publication()).hasValueSatisfying(signature ->
                assertThat(signature.par()).isEqualTo("exploitation.b"));
        assertThat(relue.contenu().elements()).hasSize(1);
        assertThatThrownBy(() -> jdbc.update("update note_de_version set titre = 'Réécrit' where identifiant = ?",
                note.identifiant())).isInstanceOf(DataAccessException.class).hasMessageContaining("publiée");
        assertThatThrownBy(() -> jdbc.update("delete from note_de_version_element where note = ?",
                note.identifiant())).isInstanceOf(DataAccessException.class).hasMessageContaining("figés");
        assertThatThrownBy(() -> jdbc.update("insert into note_de_version_element (note, rang, rubrique, public_vise, "
                + "texte) values (?, 2, 'NOUVEAUTE', 'UTILISATEURS', 'ajout')", note.identifiant()))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("figés");
        assertThatThrownBy(() -> jdbc.execute("truncate note_de_version_element"))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    @DisplayName("un numéro de version n'a qu'une note : la contrainte de la base le garantit aussi")
    void numeroUnique() {
        String numero = numero();
        depot.enregistrer(brouillon(numero, List.of()));

        assertThatThrownBy(() -> depot.enregistrer(brouillon(numero, List.of())))
                .isInstanceOf(NoteDeVersionInvalide.class).hasMessageContaining(numero);
    }

    @Test
    @DisplayName("l'export emporte les notes publiées comme données communes, jamais les brouillons")
    void perimetreDeLExport() {
        PerimetreDeLExport.TableExportee notes = new PerimetreDeLExport().selectionner(schema.tables()).stream()
                .filter(table -> table.table().nom().equals("note_de_version")).findFirst().orElseThrow();
        PerimetreDeLExport.TableExportee elements = new PerimetreDeLExport().selectionner(schema.tables()).stream()
                .filter(table -> table.table().nom().equals("note_de_version_element")).findFirst().orElseThrow();

        assertThat(notes.portee()).isEqualTo("commune");
        assertThat(notes.filtre()).contains("PUBLIEE");
        assertThat(elements.portee()).isEqualTo("commune");
        assertThat(elements.filtre()).contains("note_de_version");
    }
}
