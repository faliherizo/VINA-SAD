package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.interfacage.NoteATransmettre;
import ca.vinaitsolution.telesoin.domain.interfacage.SourcesDCI;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Les notes d'intervention à verser au DCI, avec l'identité de l'usager (critère 19.10, ADR-0066, Liquibase 110); le
 * type de la note est le code externe de sa valeur de référentiel, à défaut son code.
 */
@Repository
public class SourcesDCIJdbc implements SourcesDCI {

    private static final String EN_ATTENTE = """
            select n.identifiant, n.note_rectifiee, coalesce(t.code_externe, t.code) as type, n.resume, n.duree_minutes, n.auteur, n.realisee_a,
                   u.nam, u.nom, u.prenom, u.date_naissance
            from note_intervention n
            join usager u on u.identifiant = n.usager_id and u.etablissement = n.etablissement
            join valeur_referentiel t on t.id = n.type_valeur_id
            where n.etablissement = :etablissement
              and not exists (select 1 from note_versee_au_dci v
                              where v.etablissement = n.etablissement and v.note_id = n.identifiant)
            order by n.consignee_a, n.identifiant
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public SourcesDCIJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<NoteATransmettre> enAttente(IdentifiantEtablissement etablissement, int limite) {
        return jdbc.query(EN_ATTENTE + dialecte.limiter(":limite"),
                new MapSqlParameterSource("etablissement", etablissement.code()).addValue("limite", limite),
                (ligne, rang) -> new NoteATransmettre(
                dialecte.lireUuid(ligne, "identifiant"),
                Optional.ofNullable(dialecte.lireUuid(ligne, "note_rectifiee")), ligne.getString("type"),
                ligne.getString("resume"), ligne.getInt("duree_minutes"), ligne.getString("auteur"),
                ligne.getObject("realisee_a", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                new NumeroAssuranceMaladie(ligne.getString("nam")), ligne.getString("nom"), ligne.getString("prenom"),
                ligne.getObject("date_naissance", LocalDate.class)));
    }

    @Override
    @Transactional
    public void reserver(IdentifiantEtablissement etablissement, UUID note, UUID message) {
        jdbc.update("insert into note_versee_au_dci (etablissement, note_id, message_id) values (:etablissement, "
                + ":note, :message)", new MapSqlParameterSource("etablissement", etablissement.code())
                .addValue("note", note).addValue("message", message));
    }
}
