package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole;
import ca.vinaitsolution.telesoin.domain.identite.MouvementDAttribution;
import ca.vinaitsolution.telesoin.domain.identite.PorteeDuRole;
import ca.vinaitsolution.telesoin.domain.identite.RoleDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.VersionDeRole;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Versions publiées des rôles et registre des attributions (Liquibase 057), en ajout seul : ni mise
 * à jour ni suppression — la base le refuse d'ailleurs elle-même.
 *
 * <p>Appelé par {@link DepotRolesDEtablissementJpa} dans sa propre transaction, sous le verrou des
 * rôles de l'établissement : deux publications concurrentes ne peuvent prendre le même numéro.
 */
class HistoriqueDesRolesJdbc {

    private static final String VERSIONS = "select role_id, version, code, libelle, permissions, actif, portee, "
            + "signe_par, signe_a from role_version where etablissement = ? ";

    private final JdbcClient jdbc;
    private final JsonFige json;
    private final Supplier<UUID> identifiants;
    private final DialecteSql dialecte;

    HistoriqueDesRolesJdbc(JdbcClient jdbc, JsonFige json, Supplier<UUID> identifiants, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
        this.json = json;
        this.identifiants = identifiants;
    }

    /** Publie une version de chaque rôle que sa dernière version ne décrit plus. */
    void publier(IdentifiantEtablissement etablissement, List<RoleDEtablissement> roles,
                 SignatureDeVersion signature) {
        Map<IdentifiantRole, VersionDeRole> dernieres = jdbc.sql(VERSIONS + "order by role_id, version")
                .params(etablissement.code())
                .query(this::version).list().stream()
                .collect(Collectors.toMap(VersionDeRole::role, Function.identity(), (ancienne, recente) -> recente));
        for (RoleDEtablissement role : roles) {
            VersionDeRole derniere = dernieres.get(role.id());
            if (derniere == null || !derniere.decrit(role)) {
                inserer(etablissement, VersionDeRole.publier(role, derniere, signature));
            }
        }
    }

    List<VersionDeRole> versions(IdentifiantEtablissement etablissement, IdentifiantRole role) {
        return jdbc.sql(VERSIONS + "and role_id = ? order by version")
                .params(etablissement.code(), role.valeur())
                .query(this::version).list();
    }

    void inscrire(IdentifiantEtablissement etablissement, MouvementDAttribution mouvement) {
        jdbc.sql("insert into attribution_role_mouvement (id, etablissement, role_id, compte, attribution, signe_par, "
                        + "signe_a) values (?, ?, ?, ?, ?, ?, ?)")
                .params(identifiants.get(), etablissement.code(), mouvement.role().valeur(), mouvement.compte(),
                        mouvement.attribution(), mouvement.signature().par(), utc(mouvement.signature().le()))
                .update();
    }

    List<MouvementDAttribution> mouvements(IdentifiantEtablissement etablissement, IdentifiantRole role) {
        return jdbc.sql("select role_id, compte, attribution, signe_par, signe_a from attribution_role_mouvement "
                        + "where etablissement = ? and role_id = ? order by signe_a, id")
                .params(etablissement.code(), role.valeur())
                .query((ligne, rang) -> new MouvementDAttribution(new IdentifiantRole(dialecte.lireUuid(ligne, "role_id")),
                        ligne.getString("compte"), ligne.getBoolean("attribution"), signature(ligne)))
                .list();
    }

    private void inserer(IdentifiantEtablissement etablissement, VersionDeRole version) {
        jdbc.sql("insert into role_version (role_id, version, etablissement, code, libelle, permissions, actif, portee, "
                        + "signe_par, signe_a) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")
                .params(version.role().valeur(), version.numero(), etablissement.code(), version.code(),
                        version.libelle(), json.liste(version.permissions()), version.actif(), version.portee().name(),
                        version.signature().par(), utc(version.signature().le()))
                .update();
    }

    private VersionDeRole version(ResultSet ligne, int rang) throws SQLException {
        return new VersionDeRole(new IdentifiantRole(dialecte.lireUuid(ligne, "role_id")), ligne.getInt("version"),
                ligne.getString("code"), ligne.getString("libelle"),
                new TreeSet<>(json.lireListe(ligne.getString("permissions"))), ligne.getBoolean("actif"),
                PorteeDuRole.valueOf(ligne.getString("portee")), signature(ligne));
    }

    static SignatureDeVersion signature(ResultSet ligne) throws SQLException {
        return new SignatureDeVersion(ligne.getString("signe_par"),
                ligne.getObject("signe_a", LocalDateTime.class).toInstant(ZoneOffset.UTC));
    }

    static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
