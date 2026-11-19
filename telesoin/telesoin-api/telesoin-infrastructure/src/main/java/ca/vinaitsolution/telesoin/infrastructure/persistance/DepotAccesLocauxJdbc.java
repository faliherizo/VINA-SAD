package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.AccesLocalAutorise;
import ca.vinaitsolution.telesoin.domain.identite.DepotAccesLocaux;
import ca.vinaitsolution.telesoin.domain.identite.MotifDAccesLocal;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Inventaire des accès locaux autorisés (Liquibase 072; ADR-0025).
 *
 * <p>Rien ne s'y efface (FONC-T02) : un retrait se date et se signe; une nouvelle autorisation du
 * même compte remplace la ligne, et chaque geste reste au journal ({@code ADMINISTRER_LES_ACCES_LOCAUX}).
 */
@Repository
public class DepotAccesLocauxJdbc implements DepotAccesLocaux {

    private static final String SELECTION = "select etablissement, compte, motif, justification, autorise_par, "
            + "autorise_le, revoir_avant from acces_local_autorise where retire_le is null and etablissement = ?";

    private final JdbcClient jdbc;

    public DepotAccesLocauxJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AccesLocalAutorise> de(IdentifiantEtablissement etablissement, String compte) {
        return jdbc.sql(SELECTION + " and compte = ?").params(etablissement.code(), compte)
                .query(DepotAccesLocauxJdbc::versDomaine).optional();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AccesLocalAutorise> deLEtablissement(IdentifiantEtablissement etablissement) {
        return jdbc.sql(SELECTION + " order by compte").params(etablissement.code())
                .query(DepotAccesLocauxJdbc::versDomaine).list();
    }

    @Override
    @Transactional
    public void enregistrer(AccesLocalAutorise acces) {
        Object[] valeurs = {acces.motif().name(), acces.justification(), acces.autorisePar(), utc(acces.autoriseLe()),
                utc(acces.revoirAvant()), acces.etablissement().code(), acces.compte()};
        int modifiees = jdbc.sql("update acces_local_autorise set motif = ?, justification = ?, autorise_par = ?, "
                        + "autorise_le = ?, revoir_avant = ?, retire_par = null, retire_le = null "
                        + "where etablissement = ? and compte = ?")
                .params(valeurs).update();
        if (modifiees == 0) {
            jdbc.sql("insert into acces_local_autorise (motif, justification, autorise_par, autorise_le, revoir_avant, "
                            + "etablissement, compte) values (?, ?, ?, ?, ?, ?, ?)")
                    .params(valeurs).update();
        }
    }

    @Override
    @Transactional
    public void retirer(IdentifiantEtablissement etablissement, String compte, String retirePar, Instant retireLe) {
        jdbc.sql("update acces_local_autorise set retire_par = ?, retire_le = ? "
                        + "where etablissement = ? and compte = ? and retire_le is null")
                .params(retirePar, utc(retireLe), etablissement.code(), compte).update();
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static AccesLocalAutorise versDomaine(ResultSet ligne, int rang) throws SQLException {
        return new AccesLocalAutorise(new IdentifiantEtablissement(ligne.getString("etablissement")),
                ligne.getString("compte"), MotifDAccesLocal.valueOf(ligne.getString("motif")),
                ligne.getString("justification"), ligne.getString("autorise_par"),
                ligne.getObject("autorise_le", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                ligne.getObject("revoir_avant", LocalDateTime.class).toInstant(ZoneOffset.UTC));
    }
}
