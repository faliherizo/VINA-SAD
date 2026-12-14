package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Upsert;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Amorce de la tête de chaîne du journal d'un établissement (ADR-0013), seule écriture native de sa persistance : un
 * {@link Upsert} rédigé par le dialecte (US-609-e, ADR-0226), là où une requête native de Spring Data ne pouvait porter
 * qu'un texte, celui de PostgreSQL. Elle s'exécute dans la transaction et sur la connexion de {@link DepotJournalJpa},
 * sous la restriction à l'établissement que celui-ci a posée.
 */
@Repository
public class AmorceDeLaTeteDeChaineJdbc {

    private static final Upsert AMORCER = Upsert.dans("journal_tete_de_chaine")
            .colonne("etablissement", ":etablissement").colonne("rang", "0").colonne("empreinte", ":origine")
            .surChaqueCle(List.of("etablissement")).neRienFaire();

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public AmorceDeLaTeteDeChaineJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.jdbc = jdbc;
        this.dialecte = dialecte;
    }

    /**
     * Amorce la tête si elle manque, sans jamais l'écraser : deux premiers actes simultanés d'un établissement ne
     * doivent ni échouer sur la clé ni repartir de l'origine.
     *
     * <p>Sur Oracle, le {@code merge} ne sérialise pas deux insertions simultanées de la même clé : le second attend le
     * premier puis heurte la clé (ORA-00001). Oracle n'annule que l'instruction fautive, et la tête existe alors, posée
     * par l'acte gagnant : le refus vaut amorce faite (US-609-h13, ADR-0267). PostgreSQL ({@code on conflict do
     * nothing}) et SQL Server ({@code merge … with (updlock, holdlock)}) ne le lèvent pas.
     */
    public void amorcer(String etablissement, String origine) {
        try {
            jdbc.update(dialecte.upsert(AMORCER), new MapSqlParameterSource("etablissement", etablissement)
                    .addValue("origine", origine));
        } catch (DuplicateKeyException amorceeParUnActeSimultane) {
            // La tête existe : l'acte se scelle sur elle, sous le verrou que DepotJournalJpa pose ensuite.
        }
    }
}
