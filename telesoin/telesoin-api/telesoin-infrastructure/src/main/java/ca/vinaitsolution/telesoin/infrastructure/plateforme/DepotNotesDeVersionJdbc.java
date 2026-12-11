package ca.vinaitsolution.telesoin.infrastructure.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.plateforme.ContenuDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotNotesDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.ElementDeNote;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeVersionInvalide;
import ca.vinaitsolution.telesoin.domain.plateforme.PublicDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.RubriqueDeNote;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Notes de version de la plateforme (Liquibase 084; ADR-0038).
 *
 * <p>Un brouillon se remplace en bloc : sa ligne est mise à jour et ses éléments réécrits. Une note
 * publiée est figée — sur PostgreSQL, la base elle-même refuse de la modifier ou de toucher à ses
 * éléments; la publication est donc la dernière écriture d'une note.
 */
@Repository
public class DepotNotesDeVersionJdbc implements DepotNotesDeVersion {

    private static final String NOTES = "select identifiant, numero_de_version, titre, titre_en, publication_prevue_le, "
            + "date_d_effet, redigee_par, redigee_a, publiee_par, publiee_a from note_de_version ";

    private final JdbcClient jdbc;
    private final DialecteSql dialecte;

    public DepotNotesDeVersionJdbc(JdbcClient jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<NoteDeVersion> toutes() {
        Map<UUID, List<ElementDeNote>> elements = elements(null);
        return jdbc.sql(NOTES + "order by date_d_effet desc, numero_de_version desc")
                .query((ligne, rang) -> versDomaine(ligne, elements)).list();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<NoteDeVersion> parIdentifiant(UUID identifiant) {
        Map<UUID, List<ElementDeNote>> elements = elements(identifiant);
        return jdbc.sql(NOTES + "where identifiant = :note").param("note", identifiant)
                .query((ligne, rang) -> versDomaine(ligne, elements)).optional();
    }

    @Override
    @Transactional
    public void enregistrer(NoteDeVersion note) {
        ContenuDeLaNote contenu = note.contenu();
        Map<String, Object> valeurs = new LinkedHashMap<>();
        valeurs.put("identifiant", note.identifiant());
        valeurs.put("numero", contenu.numeroDeVersion());
        valeurs.put("titre", contenu.titre());
        valeurs.put("titreEn", contenu.titreAnglais());
        valeurs.put("publication", contenu.publicationPrevueLe());
        valeurs.put("effet", contenu.dateDEffet());
        valeurs.put("etat", note.etat().name());
        valeurs.put("redigeePar", note.redaction().par());
        valeurs.put("redigeeA", versBase(note.redaction().a()));
        valeurs.put("publieePar", note.publication().map(NoteDeVersion.Signature::par).orElse(null));
        valeurs.put("publieeA", note.publication().map(signature -> versBase(signature.a())).orElse(null));
        try {
            int modifiees = jdbc.sql("update note_de_version set numero_de_version = :numero, titre = :titre, titre_en = :titreEn, "
                    + "publication_prevue_le = :publication, date_d_effet = :effet, etat = :etat, "
                    + "publiee_par = :publieePar, publiee_a = :publieeA where identifiant = :identifiant")
                    .params(valeurs).update();
            if (modifiees == 0) {
                jdbc.sql("insert into note_de_version (identifiant, numero_de_version, titre, titre_en, "
                        + "publication_prevue_le, date_d_effet, etat, redigee_par, redigee_a, publiee_par, publiee_a) "
                        + "values (:identifiant, :numero, :titre, :titreEn, :publication, :effet, :etat, :redigeePar, "
                        + ":redigeeA, :publieePar, :publieeA)").params(valeurs).update();
            }
        } catch (DuplicateKeyException concurrente) {
            throw new NoteDeVersionInvalide("refus.infrastructure.plateforme.note-annonce-version",
                    "Une note annonce déjà la version {{numeroDeVersion}}.",
                    ParametreDeRefus.texte("numeroDeVersion", String.valueOf(contenu.numeroDeVersion())));
        }
        if (note.publication().isEmpty()) {
            reecrireLesElements(note.identifiant(), contenu.elements());
        }
    }

    private void reecrireLesElements(UUID note, List<ElementDeNote> elements) {
        jdbc.sql("delete from note_de_version_element where note = ?").param(note).update();
        for (int rang = 0; rang < elements.size(); rang++) {
            ElementDeNote element = elements.get(rang);
            jdbc.sql("insert into note_de_version_element (note, rang, rubrique, public_vise, texte, texte_en) "
                            + "values (?, ?, ?, ?, ?, ?)")
                    .params(note, rang + 1, element.rubrique().name(), element.publicVise().name(), element.texte(),
                            element.texteAnglais())
                    .update();
        }
    }

    /** Éléments de toutes les notes, ou d'une seule si {@code note} est donnée, dans leur ordre. */
    private Map<UUID, List<ElementDeNote>> elements(UUID note) {
        Map<UUID, List<ElementDeNote>> parNote = new LinkedHashMap<>();
        String filtre = note == null ? "" : "where note = :note ";
        JdbcClient.StatementSpec requete = jdbc.sql("select note, rubrique, public_vise, texte, texte_en "
                + "from note_de_version_element " + filtre + "order by note, rang");
        if (note != null) {
            requete = requete.param("note", note);
        }
        requete.query((ResultSet ligne) -> {
            parNote.computeIfAbsent(dialecte.lireUuid(ligne, "note"), cle -> new ArrayList<>())
                    .add(new ElementDeNote(RubriqueDeNote.valueOf(ligne.getString("rubrique")),
                            PublicDeLaNote.valueOf(ligne.getString("public_vise")), ligne.getString("texte"),
                            ligne.getString("texte_en")));
        });
        return parNote;
    }

    private NoteDeVersion versDomaine(ResultSet ligne, Map<UUID, List<ElementDeNote>> elements)
            throws SQLException {
        UUID identifiant = dialecte.lireUuid(ligne, "identifiant");
        String publieePar = ligne.getString("publiee_par");
        return new NoteDeVersion(identifiant,
                new ContenuDeLaNote(ligne.getString("numero_de_version"), ligne.getString("titre"),
                        ligne.getObject("publication_prevue_le", LocalDate.class),
                        ligne.getObject("date_d_effet", LocalDate.class),
                        elements.getOrDefault(identifiant, List.of()), ligne.getString("titre_en")),
                new NoteDeVersion.Signature(ligne.getString("redigee_par"), depuisBase(ligne, "redigee_a")),
                publieePar == null ? null : new NoteDeVersion.Signature(publieePar, depuisBase(ligne, "publiee_a")));
    }

    /* Les instants s'inscrivent en UTC, sans fuseau, comme dans le reste du schéma. */
    private static LocalDateTime versBase(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Instant depuisBase(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }
}
