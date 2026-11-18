package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.application.donnees.ComptesEnVigueur;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Comptes en vigueur, lus dans {@code compte_utilisateur}.
 *
 * <p>Interrogé à chaque requête d'une session : la recherche par identité suit l'index
 * {@code idx_compte_identite_metier} (Liquibase 069). La base, partagée par toutes les instances de
 * l'application, en fait foi — une session tenue par une autre instance que celle qui a détruit est
 * refusée tout autant.
 *
 * <p>Sans transaction propre, à dessein : à chaque requête, une transaction ouverte puis fermée pour
 * une seule lecture coûterait plus que la lecture. Appelé pendant une destruction, le client JDBC
 * emprunte la connexion de la transaction en cours et voit donc ses suppressions non encore validées
 * — précisément ce qu'elle veut constater.
 */
@Repository
public class ComptesEnVigueurJdbc implements ComptesEnVigueur {

    private final JdbcClient jdbc;

    public ComptesEnVigueurJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean enVigueur(String identite, IdentifiantEtablissement etablissement) {
        return jdbc.sql("select count(*) from compte_utilisateur where etablissement = ? and identifiant_metier = ?")
                .params(etablissement.code(), identite)
                .query(Long.class).single() > 0;
    }

    @Override
    public boolean auMoinsUnDans(IdentifiantEtablissement etablissement) {
        return jdbc.sql("select count(*) from compte_utilisateur where etablissement = ?")
                .param(etablissement.code())
                .query(Long.class).single() > 0;
    }
}
