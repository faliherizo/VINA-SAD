package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.VersionDeReglages;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Versions publiées des réglages de modules (Liquibase 057), en ajout seul : ni mise à jour ni
 * suppression — la base le refuse d'ailleurs elle-même.
 *
 * <p>Deux publications simultanées pour le même module prendraient le même numéro : la clé primaire
 * refuse alors la seconde, dont la transaction est annulée entière, réglages compris.
 */
class HistoriqueDesReglagesJdbc {

    private final JdbcClient jdbc;
    private final JsonFige json;

    HistoriqueDesReglagesJdbc(JdbcClient jdbc, JsonFige json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    /** Publie une version si la dernière ne décrit plus la configuration. */
    void publier(IdentifiantEtablissement etablissement, ConfigurationDeModule configuration,
                 SignatureDeVersion signature) {
        List<VersionDeReglages> versions = versions(etablissement, configuration.module());
        VersionDeReglages derniere = versions.isEmpty() ? null : versions.getLast();
        if (derniere != null && derniere.decrit(configuration)) {
            return;
        }
        VersionDeReglages publiee = VersionDeReglages.publier(configuration, derniere, signature);
        jdbc.sql("insert into reglage_module_version (etablissement, module_cle, version, valeurs, signe_par, signe_a) "
                        + "values (?, ?, ?, ?, ?, ?)")
                .params(etablissement.code(), publiee.module().valeur(), publiee.numero(),
                        json.dictionnaire(publiee.valeurs()), signature.par(), HistoriqueDesRolesJdbc.utc(signature.le()))
                .update();
    }

    List<VersionDeReglages> versions(IdentifiantEtablissement etablissement, CleDeModule module) {
        return jdbc.sql("select module_cle, version, valeurs, signe_par, signe_a from reglage_module_version "
                        + "where etablissement = ? and module_cle = ? order by version")
                .params(etablissement.code(), module.valeur())
                .query(this::version).list();
    }

    private VersionDeReglages version(ResultSet ligne, int rang) throws SQLException {
        return new VersionDeReglages(new CleDeModule(ligne.getString("module_cle")), ligne.getInt("version"),
                json.lireDictionnaire(ligne.getString("valeurs")), HistoriqueDesRolesJdbc.signature(ligne));
    }
}
