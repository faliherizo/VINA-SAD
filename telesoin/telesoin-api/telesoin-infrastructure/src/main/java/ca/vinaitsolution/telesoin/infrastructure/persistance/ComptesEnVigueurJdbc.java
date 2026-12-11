package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.application.donnees.ComptesEnVigueur;
import ca.vinaitsolution.telesoin.application.donnees.ComptesSubsistants;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Comptes en vigueur et comptes subsistants, lus dans {@code compte_utilisateur}.
 *
 * <p>Interrogé à chaque requête d'une session : <strong>une seule lecture</strong> répond à la fois
 * de l'existence du compte, de son état actif et de l'état de son établissement (jointure sur la clé
 * primaire du registre). La recherche par identité suit l'index {@code idx_compte_identite_metier}
 * (Liquibase 069). La base, partagée par toutes les instances de l'application, en fait foi — une
 * session tenue par une autre instance que celle qui a désactivé, clôturé ou détruit est refusée tout
 * autant.
 *
 * <p>Sans transaction propre, à dessein : à chaque requête, une transaction ouverte puis fermée pour
 * une seule lecture coûterait plus que la lecture. Appelé pendant une destruction, le client JDBC
 * emprunte la connexion de la transaction en cours et voit donc ses suppressions non encore validées
 * — précisément ce qu'elle veut constater.
 */
@Repository
public class ComptesEnVigueurJdbc implements ComptesEnVigueur, ComptesSubsistants {

    /** Seul un établissement actif ouvre des sessions (DYN-SA-02) : la même règle que la connexion. */
    private static final String ETABLISSEMENT_OUVERT = "ACTIF";

    private final JdbcClient jdbc;
    private final CloisonnementDeLaBase cloisonnement;

    public ComptesEnVigueurJdbc(JdbcClient jdbc, CloisonnementDeLaBase cloisonnement) {
        this.jdbc = jdbc;
        this.cloisonnement = cloisonnement;
    }

    /**
     * Restreinte à l'établissement du compte (critère 13.9, ADR-0090) : la voie temps réel la consulte sur ses
     * propres fils, où ne court aucune requête HTTP qui porterait l'identité.
     */
    @Override
    public boolean enVigueur(String identite, IdentifiantEtablissement etablissement) {
        return cloisonnement.restreindreA(etablissement, () -> compterEnVigueur(identite, etablissement));
    }

    private boolean compterEnVigueur(String identite, IdentifiantEtablissement etablissement) {
        return jdbc.sql("""
                        select count(*) from compte_utilisateur c
                        join etablissement e on e.code = c.etablissement
                        where c.etablissement = ? and c.identifiant_metier = ? and c.actif = ? and e.etat = ?""")
                .params(etablissement.code(), identite, true, ETABLISSEMENT_OUVERT)
                .query(Long.class).single() > 0;
    }

    @Override
    public boolean subsiste(String identite, IdentifiantEtablissement etablissement) {
        return cloisonnement.restreindreA(etablissement, () -> jdbc.sql("select count(*) from compte_utilisateur where etablissement = ? and identifiant_metier = ?")
                .params(etablissement.code(), identite)
                .query(Long.class).single() > 0);
    }

    @Override
    public boolean auMoinsUnDans(IdentifiantEtablissement etablissement) {
        return jdbc.sql("select count(*) from compte_utilisateur where etablissement = ?")
                .param(etablissement.code())
                .query(Long.class).single() > 0;
    }
}
