package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.DepotLiaisonsInstitutionnelles;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonInstitutionnelle;
import ca.vinaitsolution.telesoin.domain.identite.SujetInstitutionnel;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Liaisons des sujets institutionnels aux comptes (Liquibase 202; ADR-0158).
 *
 * <p>Lues et écrites pendant la connexion, sous le contournement nommé {@code authentification} que pose
 * {@code @HorsCloisonnement} sur les adresses de la fédération; chaque requête nomme elle-même son établissement.
 */
@Repository
public class DepotLiaisonsInstitutionnellesJdbc implements DepotLiaisonsInstitutionnelles {

    private static final String SELECTION = "select etablissement, emetteur, sujet, compte, liee_a, locataire, objet "
            + "from liaison_institutionnelle where retiree_le is null and etablissement = ? and emetteur = ? ";

    private final JdbcClient jdbc;

    public DepotLiaisonsInstitutionnellesJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<LiaisonInstitutionnelle> duSujet(IdentifiantEtablissement etablissement,
                                                     SujetInstitutionnel sujet) {
        return jdbc.sql(SELECTION + "and sujet = ?").params(etablissement.code(), sujet.emetteur(), sujet.sujet())
                .query(DepotLiaisonsInstitutionnellesJdbc::versDomaine).optional();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<LiaisonInstitutionnelle> duCompte(IdentifiantEtablissement etablissement, String emetteur,
                                                      String compte) {
        return jdbc.sql(SELECTION + "and compte = ?").params(etablissement.code(), emetteur, compte)
                .query(DepotLiaisonsInstitutionnellesJdbc::versDomaine).optional();
    }

    @Override
    @Transactional
    public void lier(LiaisonInstitutionnelle liaison) {
        jdbc.sql("insert into liaison_institutionnelle (etablissement, emetteur, sujet, compte, liee_a, locataire, "
                        + "objet) values (?, ?, ?, ?, ?, ?, ?)")
                .params(liaison.etablissement().code(), liaison.sujet().emetteur(), liaison.sujet().sujet(),
                        liaison.compte(), LocalDateTime.ofInstant(liaison.lieeA(), ZoneOffset.UTC),
                        liaison.locataire(), liaison.objet())
                .update();
    }

    private static LiaisonInstitutionnelle versDomaine(ResultSet ligne, int rang) throws SQLException {
        return new LiaisonInstitutionnelle(new IdentifiantEtablissement(ligne.getString("etablissement")),
                new SujetInstitutionnel(ligne.getString("emetteur"), ligne.getString("sujet")),
                ligne.getString("compte"), ligne.getObject("liee_a", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                ligne.getString("locataire"), ligne.getString("objet"));
    }
}
