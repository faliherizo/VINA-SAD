package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.usager.ChampRsipa;
import ca.vinaitsolution.telesoin.domain.usager.DepotFormatsRsipa;
import ca.vinaitsolution.telesoin.domain.usager.EcritureDesDatesRsipa;
import ca.vinaitsolution.telesoin.domain.usager.EncodageRsipa;
import ca.vinaitsolution.telesoin.domain.usager.FormatDImportRsipa;
import ca.vinaitsolution.telesoin.domain.usager.SeparateurRsipa;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des versions du format d'import du RSIPA (addenda 1, Q13; Liquibase 220; ADR-0177). Une version
 * s'insère et ne se réécrit jamais; la clé (établissement, version) refuse deux descriptions concurrentes du même
 * numéro. Chaque renseignement a sa colonne, nommée d'après lui : {@code colonne_} suivi du nom du champ.
 */
@Repository
public class DepotFormatsRsipaJdbc implements DepotFormatsRsipa {

    private static final String COLONNES = Arrays.stream(ChampRsipa.values()).map(DepotFormatsRsipaJdbc::colonne)
            .collect(Collectors.joining(", "));
    private static final String PARAMETRES = Arrays.stream(ChampRsipa.values()).map(champ -> ":" + champ.name())
            .collect(Collectors.joining(", "));

    private final NamedParameterJdbcTemplate jdbc;

    public DepotFormatsRsipaJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<FormatDImportRsipa> versions(ContexteAutorisation contexte) {
        return jdbc.query("select version, encodage, separateur, ecriture_des_dates, systeme_source, " + COLONNES
                        + ", motif, declaree_par, declaree_le from format_import_rsipa "
                        + "where etablissement = :etablissement order by version",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code()),
                (ligne, rang) -> lire(ligne));
    }

    @Override
    @Transactional
    public void declarer(ContexteAutorisation contexte, FormatDImportRsipa format) {
        FormatDImportRsipa.Structure structure = format.structure();
        FormatDImportRsipa.Declaration declaration = format.declaration().orElseThrow();
        MapSqlParameterSource parametres = new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                .addValue("version", format.version())
                .addValue("encodage", structure.encodage().name())
                .addValue("separateur", structure.separateur().name())
                .addValue("dates", structure.dates().name())
                .addValue("systeme", structure.systemeSource())
                .addValue("motif", declaration.motif())
                .addValue("par", declaration.par())
                .addValue("le", LocalDateTime.ofInstant(declaration.le(), ZoneOffset.UTC));
        for (ChampRsipa champ : ChampRsipa.values()) {
            parametres.addValue(champ.name(), format.colonnes().get(champ), Types.VARCHAR);
        }
        try {
            jdbc.update("insert into format_import_rsipa (etablissement, version, encodage, separateur, "
                    + "ecriture_des_dates, systeme_source, " + COLONNES + ", motif, declaree_par, declaree_le) "
                    + "values (:etablissement, :version, :encodage, :separateur, :dates, :systeme, " + PARAMETRES
                    + ", :motif, :par, :le)", parametres);
        } catch (DuplicateKeyException dejaDecrite) {
            throw new RegleMetierViolee("refus.domaine.usager.rsipa-format-version-deja-declaree",
                    "Cette version du format est déjà décrite : relisez le format en vigueur.");
        }
    }

    private static FormatDImportRsipa lire(ResultSet ligne) throws SQLException {
        Map<ChampRsipa, String> colonnes = new EnumMap<>(ChampRsipa.class);
        for (ChampRsipa champ : ChampRsipa.values()) {
            colonnes.put(champ, ligne.getString(colonne(champ)));
        }
        return new FormatDImportRsipa(ligne.getInt("version"), new FormatDImportRsipa.Structure(
                EncodageRsipa.valueOf(ligne.getString("encodage")), SeparateurRsipa.valueOf(ligne.getString("separateur")),
                EcritureDesDatesRsipa.valueOf(ligne.getString("ecriture_des_dates")), ligne.getString("systeme_source")),
                colonnes, Optional.of(new FormatDImportRsipa.Declaration(ligne.getString("motif"),
                ligne.getString("declaree_par"),
                ligne.getObject("declaree_le", LocalDateTime.class).toInstant(ZoneOffset.UTC))));
    }

    private static String colonne(ChampRsipa champ) {
        return "colonne_" + champ.name().toLowerCase(Locale.ROOT);
    }
}
