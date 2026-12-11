package ca.vinaitsolution.telesoin.infrastructure.conservation;

import ca.vinaitsolution.telesoin.domain.conservation.ActionALEcheance;
import ca.vinaitsolution.telesoin.domain.conservation.DepotCalendrierDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.DureeDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.PointDeDepart;
import ca.vinaitsolution.telesoin.domain.conservation.RegleDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.TermesDeLaRegle;
import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Versions des règles du calendrier de conservation (Liquibase 082 et 132; ADR-0036, ADR-0092), en ajout seul : ce
 * dépôt n'écrit que des insertions, et la base refuse toute modification ou suppression hors de la
 * destruction de fin de contrat.
 */
@Repository
public class DepotCalendrierDeConservationJdbc implements DepotCalendrierDeConservation {

    private final JdbcClient jdbc;
    private final DialecteSql dialecte;

    public DepotCalendrierDeConservationJdbc(JdbcClient jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void ajouter(RegleDeConservation regle) {
        TermesDeLaRegle termes = regle.termes();
        try {
            jdbc.sql("insert into regle_de_conservation (identifiant, etablissement, categorie_valeur_id, version, "
                            + "duree_mois, permanente, point_de_depart, en_vigueur_le, reference_d_approbation, "
                            + "consignee_par, consignee_a, a_l_echeance) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")
                    .params(regle.consignation().identifiant(), regle.consignation().etablissement().code(),
                            regle.categorie().valeur(), regle.version(), termes.duree().mois(),
                            termes.duree().permanente(), termes.pointDeDepart().name(), termes.enVigueurLe(),
                            termes.referenceDApprobation(), regle.consignation().par(),
                            Horodatages.versBase(regle.consignation().a()), termes.aLEcheance().name())
                    .update();
        } catch (DuplicateKeyException concurrente) {
            throw new RegleMetierViolee("refus.infrastructure.conservation.autre-version-regle-vient-etre-consignee-relisez",
                    "Une autre version de cette règle vient d'être consignée : relisez le "
                    + "calendrier avant de recommencer.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<RegleDeConservation> de(IdentifiantEtablissement etablissement) {
        return jdbc.sql("select identifiant, etablissement, categorie_valeur_id, version, duree_mois, permanente, "
                        + "point_de_depart, en_vigueur_le, reference_d_approbation, consignee_par, consignee_a, "
                        + "a_l_echeance from regle_de_conservation where etablissement = ? order by categorie_valeur_id, version")
                .params(etablissement.code())
                .query(this::versDomaine).list();
    }

    private RegleDeConservation versDomaine(ResultSet ligne, int rang) throws SQLException {
        Integer mois = ligne.getObject("duree_mois", Integer.class);
        return new RegleDeConservation(
                new Consignation(dialecte.lireUuid(ligne, "identifiant"),
                        new IdentifiantEtablissement(ligne.getString("etablissement")), ligne.getString("consignee_par"),
                        Horodatages.depuisBase(ligne, "consignee_a")),
                new IdentifiantValeur(dialecte.lireUuid(ligne, "categorie_valeur_id")), ligne.getInt("version"),
                new TermesDeLaRegle(new DureeDeConservation(mois, ligne.getBoolean("permanente")),
                        PointDeDepart.valueOf(ligne.getString("point_de_depart")),
                        ligne.getObject("en_vigueur_le", LocalDate.class), ligne.getString("reference_d_approbation"),
                        ActionALEcheance.valueOf(ligne.getString("a_l_echeance"))));
    }
}
