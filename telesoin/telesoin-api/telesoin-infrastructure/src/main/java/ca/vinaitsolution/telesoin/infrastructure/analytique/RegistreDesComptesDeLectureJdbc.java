package ca.vinaitsolution.telesoin.infrastructure.analytique;

import ca.vinaitsolution.telesoin.domain.analytique.CompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.MotDePasseDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.NomDeCompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.RegistreDesComptesDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Sgbd;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.SqlParSgbd;
import java.security.SecureRandom;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Le registre des comptes de lecture analytique, tenu par la base (critère 11.3, ADR-0098; Liquibase 120 et 139).
 *
 * Ouvrir et révoquer passent par deux routines du propriétaire du schéma ({@code analytique.ouvrir_compte},
 * {@code analytique.revoquer_compte}) : l'application, sous {@code telesoin_application}, ne crée aucun compte
 * elle-même, et ces routines n'acceptent qu'un nom {@code bi_…}.
 *
 * <p>Ce que reçoit la base pour le mot de passe dépend du SGBD (US-609-f, ADR-0227) : sur PostgreSQL, un vérificateur
 * SCRAM, jamais le mot de passe en clair; sur SQL Server, qui ne crée pas d'utilisateur contenu à partir d'une
 * empreinte, le mot de passe, que la procédure n'accepte que fait de l'alphabet du générateur.
 */
@Component
public class RegistreDesComptesDeLectureJdbc implements RegistreDesComptesDeLecture {

    private static final String COMPTES = "select role_bd, etablissement, accorde_par, accorde_le, revoque_par, "
            + "revoque_le from acces_analytique ";

    private static final SqlParSgbd NOM_PRIS = SqlParSgbd.selon("nom de compte de lecture pris", Map.of(
            Sgbd.POSTGRESQL, "select exists (select 1 from pg_roles where rolname = ?) "
                    + "or exists (select 1 from acces_analytique where role_bd = ?)",
            Sgbd.SQL_SERVER, "select cast(case when exists (select 1 from sys.database_principals where name = ?) "
                    + "or exists (select 1 from acces_analytique where role_bd = ?) then 1 else 0 end as bit)"));

    private static final SqlParSgbd OUVRIR = SqlParSgbd.selon("ouvrir un compte de lecture", Map.of(
            Sgbd.POSTGRESQL, "select analytique.ouvrir_compte(?, ?, ?, ?, ?)",
            Sgbd.SQL_SERVER, "exec analytique.ouvrir_compte ?, ?, ?, ?, ?"));

    private static final SqlParSgbd REVOQUER = SqlParSgbd.selon("révoquer un compte de lecture", Map.of(
            Sgbd.POSTGRESQL, "select analytique.revoquer_compte(?, ?, ?)",
            Sgbd.SQL_SERVER, "exec analytique.revoquer_compte ?, ?, ?"));

    private final JdbcTemplate jdbc;
    private final DialecteSql dialecte;
    private final Map<Sgbd, UnaryOperator<String>> preuves;

    @Autowired
    public RegistreDesComptesDeLectureJdbc(JdbcTemplate jdbc, DialecteSql dialecte) {
        this(jdbc, new VerificateurScram(() -> {
            byte[] sel = new byte[16];
            new SecureRandom().nextBytes(sel);
            return sel;
        }), dialecte);
    }

    RegistreDesComptesDeLectureJdbc(JdbcTemplate jdbc, VerificateurScram scram, DialecteSql dialecte) {
        this.jdbc = jdbc;
        this.dialecte = dialecte;
        this.preuves = Map.of(Sgbd.POSTGRESQL, scram::pour, Sgbd.SQL_SERVER, UnaryOperator.identity());
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompteDeLecture> comptes() {
        return jdbc.query(COMPTES + "order by etablissement, role_bd", (ligne, rang) -> compte(ligne));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CompteDeLecture> compte(NomDeCompteDeLecture nom) {
        return jdbc.query(COMPTES + "where role_bd = ?", (ligne, rang) -> compte(ligne), nom.valeur()).stream()
                .findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean nomPris(NomDeCompteDeLecture nom) {
        return Boolean.TRUE.equals(jdbc.queryForObject(dialecte.instruction(NOM_PRIS), Boolean.class, nom.valeur(),
                nom.valeur()));
    }

    @Override
    @Transactional
    public void ouvrir(CompteDeLecture compte, MotDePasseDeLecture motDePasse) {
        jdbc.query(dialecte.instruction(OUVRIR), ligne -> { },
                compte.nom().valeur(), compte.etablissement().code(),
                preuves.get(dialecte.sgbd()).apply(motDePasse.valeur()),
                compte.accordePar(), Timestamp.valueOf(LocalDateTime.ofInstant(compte.accordeLe(), ZoneOffset.UTC)));
    }

    @Override
    @Transactional
    public boolean revoquer(NomDeCompteDeLecture nom, String par, Instant le) {
        return Boolean.TRUE.equals(jdbc.queryForObject(dialecte.instruction(REVOQUER), Boolean.class,
                nom.valeur(), par, Timestamp.valueOf(LocalDateTime.ofInstant(le, ZoneOffset.UTC))));
    }

    private static CompteDeLecture compte(ResultSet ligne) throws SQLException {
        return new CompteDeLecture(new NomDeCompteDeLecture(ligne.getString("role_bd")),
                new IdentifiantEtablissement(ligne.getString("etablissement")), ligne.getString("accorde_par"),
                instant(ligne, "accorde_le"), ligne.getString("revoque_par"), instant(ligne, "revoque_le"));
    }

    private static Instant instant(ResultSet ligne, String colonne) throws SQLException {
        LocalDateTime valeur = ligne.getObject(colonne, LocalDateTime.class);
        return valeur == null ? null : valeur.toInstant(ZoneOffset.UTC);
    }
}
