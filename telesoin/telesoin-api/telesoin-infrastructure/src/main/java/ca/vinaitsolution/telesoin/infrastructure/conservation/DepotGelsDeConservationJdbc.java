package ca.vinaitsolution.telesoin.infrastructure.conservation;

import ca.vinaitsolution.telesoin.domain.conservation.ActeDeGel;
import ca.vinaitsolution.telesoin.domain.conservation.DepotGelsDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.GelDeConservation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gels de conservation et leurs levées (Liquibase 082; ADR-0036), en ajout seul : la levée est une
 * ligne de plus, une seule par gel (clé primaire), jamais une modification du gel.
 */
@Repository
public class DepotGelsDeConservationJdbc implements DepotGelsDeConservation {

    private static final String LECTURE = "select g.identifiant, g.etablissement, g.usager, g.categorie_valeur_id, "
            + "g.motif, g.autorite, g.pose_par, g.pose_a, l.motif as levee_motif, l.autorite as levee_autorite, "
            + "l.levee_par, l.levee_a from gel_de_conservation g left join levee_de_gel l on l.gel = g.identifiant ";

    private final JdbcClient jdbc;
    private final DialecteSql dialecte;

    public DepotGelsDeConservationJdbc(JdbcClient jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void poser(GelDeConservation gel) {
        ActeDeGel pose = gel.pose();
        jdbc.sql("insert into gel_de_conservation (identifiant, etablissement, usager, categorie_valeur_id, motif, "
                        + "autorite, pose_par, pose_a) values (?, ?, ?, ?, ?, ?, ?, ?)")
                .params(gel.identifiant(), gel.etablissement().code(), gel.usager().orElse(null),
                        gel.categorie().map(IdentifiantValeur::valeur).orElse(null), pose.motif(), pose.autorite(),
                        pose.par(), Horodatages.versBase(pose.a()))
                .update();
    }

    @Override
    @Transactional
    public void lever(GelDeConservation leve) {
        ActeDeGel levee = leve.levee().orElseThrow(() -> new RegleMetierViolee("refus.infrastructure.conservation.gel-leve",
                "Ce gel n'est pas levé."));
        try {
            jdbc.sql("insert into levee_de_gel (gel, etablissement, motif, autorite, levee_par, levee_a) "
                            + "values (?, ?, ?, ?, ?, ?)")
                    .params(leve.identifiant(), leve.etablissement().code(), levee.motif(), levee.autorite(),
                            levee.par(), Horodatages.versBase(levee.a()))
                    .update();
        } catch (DuplicateKeyException concurrente) {
            throw new RegleMetierViolee("refus.infrastructure.conservation.gel-vient-etre-leve-autre-personne",
                    "Ce gel vient d'être levé par une autre personne.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<GelDeConservation> de(IdentifiantEtablissement etablissement) {
        return jdbc.sql(LECTURE + "where g.etablissement = ? order by g.pose_a desc, g.identifiant")
                .params(etablissement.code()).query(this::versDomaine).list();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<GelDeConservation> gel(IdentifiantEtablissement etablissement, UUID identifiant) {
        return jdbc.sql(LECTURE + "where g.etablissement = ? and g.identifiant = ?")
                .params(etablissement.code(), identifiant).query(this::versDomaine).optional();
    }

    private GelDeConservation versDomaine(ResultSet ligne, int rang) throws SQLException {
        UUID categorie = dialecte.lireUuid(ligne, "categorie_valeur_id");
        Optional<ActeDeGel> levee = ligne.getString("levee_par") == null ? Optional.empty()
                : Optional.of(new ActeDeGel(ligne.getString("levee_motif"), ligne.getString("levee_autorite"),
                        ligne.getString("levee_par"), Horodatages.depuisBase(ligne, "levee_a")));
        return new GelDeConservation(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantEtablissement(ligne.getString("etablissement")),
                Optional.ofNullable(dialecte.lireUuid(ligne, "usager")),
                Optional.ofNullable(categorie).map(IdentifiantValeur::new),
                new ActeDeGel(ligne.getString("motif"), ligne.getString("autorite"), ligne.getString("pose_par"),
                        Horodatages.depuisBase(ligne, "pose_a")), levee);
    }
}
