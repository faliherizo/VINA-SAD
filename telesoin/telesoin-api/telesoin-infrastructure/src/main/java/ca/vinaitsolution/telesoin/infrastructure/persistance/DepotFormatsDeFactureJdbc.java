package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.facturation.DepotFormatsDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.DescriptionDeFormat;
import ca.vinaitsolution.telesoin.domain.facturation.EssaiDeFormat;
import ca.vinaitsolution.telesoin.domain.facturation.FormatDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.MiseEnVigueurDeFormat;
import ca.vinaitsolution.telesoin.domain.facturation.RegistreDesFormats;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import com.fasterxml.jackson.core.type.TypeReference;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des formats d'import des factures (critère 9.1, ADR-0110, Liquibase 146) : versions, essais et mises
 * en vigueur, en ajout seul, que la base garantit. La description est un document JSON, relu par le domaine, qui le
 * valide à nouveau.
 */
@Repository
public class DepotFormatsDeFactureJdbc implements DepotFormatsDeFacture {

    private static final TypeReference<DescriptionDeFormat> DESCRIPTION = new TypeReference<>() {
    };

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotFormatsDeFactureJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public RegistreDesFormats registre(ContexteAutorisation contexte) {
        MapSqlParameterSource ici = new MapSqlParameterSource("etablissement", contexte.etablissement().code());
        return new RegistreDesFormats(
                jdbc.query("select * from format_de_facture where etablissement = :etablissement "
                        + "order by cree_le, numero", ici, this::version),
                jdbc.query("select * from essai_de_format_de_facture where etablissement = :etablissement order by le",
                        ici, this::essai),
                jdbc.query("select * from mise_en_vigueur_de_format where etablissement = :etablissement "
                        + "order by le, rang", ici, this::miseEnVigueur));
    }

    @Override
    @Transactional
    public void enregistrer(FormatDeFacture version) {
        jdbc.update("insert into format_de_facture (identifiant, etablissement, partenaire_id, numero, nom, description, "
                        + "cree_par, cree_le) values (:identifiant, :etablissement, :partenaire, :numero, :nom, "
                        + ":description, :par, :le)",
                commun(version.identifiant(), version.etablissement(), version.creePar(), version.creeLe())
                        .addValue("partenaire", dialecte.versBase(version.prestataire().orElse(null)), dialecte.typeUuid())
                        .addValue("numero", version.numero()).addValue("nom", version.nom())
                        .addValue("description", DocumentsJson.ecrire(version.description())));
    }

    @Override
    @Transactional
    public void consigner(IdentifiantEtablissement etablissement, EssaiDeFormat essai) {
        jdbc.update("insert into essai_de_format_de_facture (identifiant, etablissement, format_id, empreinte, "
                        + "lignes_lues, erreurs, par, le) values (:identifiant, :etablissement, :format, :empreinte, "
                        + ":lues, :erreurs, :par, :le)",
                commun(essai.identifiant(), etablissement, essai.par(), essai.le()).addValue("format", essai.format())
                        .addValue("empreinte", essai.empreinte()).addValue("lues", essai.lignesLues())
                        .addValue("erreurs", essai.erreurs()));
    }

    @Override
    @Transactional
    public void consigner(IdentifiantEtablissement etablissement, MiseEnVigueurDeFormat miseEnVigueur) {
        jdbc.update("insert into mise_en_vigueur_de_format (identifiant, etablissement, partenaire_id, format_id, motif, "
                        + "par, le) values (:identifiant, :etablissement, :partenaire, :format, :motif, :par, :le)",
                commun(miseEnVigueur.identifiant(), etablissement, miseEnVigueur.par(), miseEnVigueur.le())
                        .addValue("partenaire", dialecte.versBase(miseEnVigueur.prestataire().orElse(null)), dialecte.typeUuid())
                        .addValue("format", dialecte.versBase(miseEnVigueur.format().orElse(null)), dialecte.typeUuid())
                        .addValue("motif", miseEnVigueur.motif()));
    }

    private static MapSqlParameterSource commun(UUID identifiant, IdentifiantEtablissement etablissement, String par,
                                                Instant le) {
        return new MapSqlParameterSource("identifiant", identifiant).addValue("etablissement", etablissement.code())
                .addValue("par", par).addValue("le", LocalDateTime.ofInstant(le, ZoneOffset.UTC));
    }

    private FormatDeFacture version(ResultSet ligne, int rang) throws SQLException {
        return new FormatDeFacture(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantEtablissement(ligne.getString("etablissement")), facultatif(ligne, "partenaire_id"),
                ligne.getInt("numero"), ligne.getString("nom"),
                DocumentsJson.lire(ligne.getString("description"), DESCRIPTION), ligne.getString("cree_par"),
                instant(ligne, "cree_le"));
    }

    private EssaiDeFormat essai(ResultSet ligne, int rang) throws SQLException {
        return new EssaiDeFormat(dialecte.lireUuid(ligne, "identifiant"), dialecte.lireUuid(ligne, "format_id"),
                ligne.getString("empreinte"), ligne.getInt("lignes_lues"), ligne.getInt("erreurs"),
                ligne.getString("par"), instant(ligne, "le"));
    }

    private MiseEnVigueurDeFormat miseEnVigueur(ResultSet ligne, int rang) throws SQLException {
        return new MiseEnVigueurDeFormat(dialecte.lireUuid(ligne, "identifiant"), facultatif(ligne, "partenaire_id"),
                facultatif(ligne, "format_id"), ligne.getString("motif"), ligne.getString("par"),
                instant(ligne, "le"));
    }

    private Optional<UUID> facultatif(ResultSet ligne, String colonne) throws SQLException {
        return Optional.ofNullable(dialecte.lireUuid(ligne, colonne));
    }

    private static Instant instant(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }
}
