package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.cles.CleEnveloppee;
import ca.vinaitsolution.telesoin.domain.cles.DepotSelsEnveloppes;
import ca.vinaitsolution.telesoin.domain.cles.SelEnveloppe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Upsert;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Versions enveloppées du sel de pseudonymisation (Devis 16.10, ADR-0101, Liquibase 142), en ajout seul. La base
 * ne contient que l'enveloppe : le sel ne se lit qu'au coffre, par la clé maîtresse de l'établissement.
 */
@Repository
public class DepotSelsEnveloppesJdbc implements DepotSelsEnveloppes {

    private static final Upsert AJOUTER = Upsert.dans("sel_de_pseudonymisation")
            .colonne("etablissement", ":etablissement").colonne("version", ":version")
            .colonne("version_de_cle", ":versionDeCle").colonne("sel_enveloppe", ":octets").colonne("cree_par", ":par")
            .colonne("cree_a", ":le").surLaCle("etablissement", "version").neRienFaire();

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotSelsEnveloppesJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.jdbc = jdbc;
        this.dialecte = dialecte;
    }

    @Override
    @Transactional
    public boolean ajouterSiAbsente(SelEnveloppe sel) {
        return jdbc.update(dialecte.upsert(AJOUTER),
                new MapSqlParameterSource("etablissement", sel.etablissement().code())
                        .addValue("version", sel.version())
                        .addValue("versionDeCle", sel.sel().versionDeCle())
                        .addValue("octets", sel.sel().octets())
                        .addValue("par", sel.par())
                        .addValue("le", LocalDateTime.ofInstant(sel.creeA(), ZoneOffset.UTC))) == 1;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SelEnveloppe> versions(IdentifiantEtablissement etablissement) {
        return jdbc.query("select version, version_de_cle, sel_enveloppe, cree_par, cree_a from sel_de_pseudonymisation "
                        + "where etablissement = :etablissement order by version",
                new MapSqlParameterSource("etablissement", etablissement.code()),
                (ligne, rang) -> new SelEnveloppe(etablissement, ligne.getInt("version"),
                        new CleEnveloppee(ligne.getString("version_de_cle"), ligne.getBytes("sel_enveloppe")),
                        ligne.getString("cree_par"),
                        ligne.getObject("cree_a", LocalDateTime.class).toInstant(ZoneOffset.UTC)));
    }
}
