package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.tournee.AttestationDeSignatureHorsLigne;
import ca.vinaitsolution.telesoin.domain.tournee.DepotAttestationsDeSignatureHorsLigne;
import ca.vinaitsolution.telesoin.domain.tournee.SignatureHorsLigne;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des attestations de notes signées hors ligne (ADR-0171, Liquibase 208). Une note en a au plus
 * une — la contrainte d'unicité de la base le garantit —, et elle ne se modifie jamais.
 */
@Repository
public class DepotAttestationsDeSignatureHorsLigneJdbc implements DepotAttestationsDeSignatureHorsLigne {

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotAttestationsDeSignatureHorsLigneJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void conserver(AttestationDeSignatureHorsLigne attestation) {
        SignatureHorsLigne signature = attestation.signature();
        try {
            jdbc.update("insert into signature_de_note_hors_ligne (identifiant, etablissement, usager_id, note_id, "
                            + "identifiant_client, signataire, signee_a, empreinte, recue_a) values (:identifiant, "
                            + ":etablissement, :usager, :note, :client, :signataire, :signeeA, :empreinte, :recueA)",
                    new MapSqlParameterSource("identifiant", attestation.identifiant())
                            .addValue("etablissement", attestation.etablissement().code())
                            .addValue("usager", attestation.usager().valeur())
                            .addValue("note", attestation.note())
                            .addValue("client", attestation.identifiantClient())
                            .addValue("signataire", signature.signataire())
                            .addValue("signeeA", utc(signature.signeeA()))
                            .addValue("empreinte", signature.empreinte().hex())
                            .addValue("recueA", utc(attestation.recueA())));
        } catch (DuplicateKeyException deja) {
            throw new RegleMetierViolee("refus.infrastructure.tournee.note-deja-attestee",
                    "Cette note porte déjà l'attestation de sa signature hors ligne.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AttestationDeSignatureHorsLigne> deLaNote(IdentifiantEtablissement etablissement, UUID note) {
        return jdbc.query("select identifiant, usager_id, note_id, identifiant_client, signataire, signee_a, empreinte, "
                        + "recue_a from signature_de_note_hors_ligne where etablissement = :etablissement "
                        + "and note_id = :note",
                new MapSqlParameterSource("etablissement", etablissement.code()).addValue("note", note),
                (ligne, rang) -> lire(etablissement, ligne)).stream().findFirst();
    }

    private AttestationDeSignatureHorsLigne lire(IdentifiantEtablissement etablissement, ResultSet ligne)
            throws SQLException {
        return new AttestationDeSignatureHorsLigne(dialecte.lireUuid(ligne, "identifiant"), etablissement,
                new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")), dialecte.lireUuid(ligne, "note_id"),
                dialecte.lireUuid(ligne, "identifiant_client"), SignatureHorsLigne.de(ligne.getString("signataire"),
                        instant(ligne, "signee_a"), ligne.getString("empreinte")), instant(ligne, "recue_a"));
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Instant instant(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }
}
