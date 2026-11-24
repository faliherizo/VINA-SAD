package ca.vinaitsolution.telesoin.infrastructure.analytique;

import ca.vinaitsolution.telesoin.domain.analytique.CompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.MotDePasseDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.NomDeCompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.RegistreDesComptesDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.security.SecureRandom;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Le registre des comptes de lecture analytique, tenu par la base (critère 11.3, ADR-0098; Liquibase 120 et 139).
 *
 * <p>Ouvrir et révoquer passent par deux fonctions du propriétaire du schéma ({@code analytique.ouvrir_compte},
 * {@code analytique.revoquer_compte}) : l'application, sous {@code telesoin_application}, ne crée aucun rôle
 * elle-même, et ces fonctions n'acceptent qu'un nom {@code bi_…} et un vérificateur SCRAM — jamais un mot de passe
 * en clair.
 */
@Component
public class RegistreDesComptesDeLectureJdbc implements RegistreDesComptesDeLecture {

    private static final String COMPTES = "select role_bd, etablissement, accorde_par, accorde_le, revoque_par, "
            + "revoque_le from acces_analytique ";

    private final JdbcTemplate jdbc;
    private final VerificateurScram scram;

    @Autowired
    public RegistreDesComptesDeLectureJdbc(JdbcTemplate jdbc) {
        this(jdbc, new VerificateurScram(() -> {
            byte[] sel = new byte[16];
            new SecureRandom().nextBytes(sel);
            return sel;
        }));
    }

    RegistreDesComptesDeLectureJdbc(JdbcTemplate jdbc, VerificateurScram scram) {
        this.jdbc = jdbc;
        this.scram = scram;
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
        return Boolean.TRUE.equals(jdbc.queryForObject("select exists (select 1 from pg_roles where rolname = ?) "
                + "or exists (select 1 from acces_analytique where role_bd = ?)", Boolean.class, nom.valeur(),
                nom.valeur()));
    }

    @Override
    @Transactional
    public void ouvrir(CompteDeLecture compte, MotDePasseDeLecture motDePasse) {
        jdbc.query("select analytique.ouvrir_compte(?, ?, ?, ?, ?)", ligne -> { },
                compte.nom().valeur(), compte.etablissement().code(), scram.pour(motDePasse.valeur()),
                compte.accordePar(), Timestamp.valueOf(LocalDateTime.ofInstant(compte.accordeLe(), ZoneOffset.UTC)));
    }

    @Override
    @Transactional
    public boolean revoquer(NomDeCompteDeLecture nom, String par, Instant le) {
        return Boolean.TRUE.equals(jdbc.queryForObject("select analytique.revoquer_compte(?, ?, ?)", Boolean.class,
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
