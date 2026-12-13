package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.application.donnees.ComptesEnVigueur;
import ca.vinaitsolution.telesoin.application.donnees.ComptesSubsistants;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import org.springframework.stereotype.Repository;

/**
 * Comptes en vigueur et comptes subsistants, lus dans {@code compte_utilisateur} (ADR-0229).
 *
 * <p>Interrogé à chaque requête d'une session : <strong>une seule lecture</strong> répond à la fois
 * de l'existence du compte, de son état actif et de l'état de son établissement (jointure sur la clé
 * primaire du registre). La recherche par identité suit l'index {@code idx_compte_identite_metier}
 * (Liquibase 069). La base, partagée par toutes les instances de l'application, en fait foi — une
 * session tenue par une autre instance que celle qui a désactivé, clôturé ou détruit est refusée tout
 * autant.
 *
 * <p>Sans transaction propre, à dessein : à chaque requête, une transaction ouverte puis fermée pour
 * une seule lecture coûterait plus que la lecture. Appelé pendant une destruction, il emprunte la
 * transaction en cours et voit donc ses suppressions non encore validées — précisément ce qu'elle veut
 * constater.
 */
@Repository
public class ComptesEnVigueurJpa implements ComptesEnVigueur, ComptesSubsistants {

    /** Seul un établissement actif ouvre des sessions (DYN-SA-02) : la même règle que la connexion. */
    private static final String ETABLISSEMENT_OUVERT = "ACTIF";

    private final ComptesEnVigueurRepository comptes;
    private final CloisonnementDeLaBase cloisonnement;

    public ComptesEnVigueurJpa(ComptesEnVigueurRepository comptes, CloisonnementDeLaBase cloisonnement) {
        this.comptes = comptes;
        this.cloisonnement = cloisonnement;
    }

    /**
     * Restreinte à l'établissement du compte (critère 13.9, ADR-0090) : la voie temps réel la consulte sur ses
     * propres fils, où ne court aucune requête HTTP qui porterait l'identité.
     */
    @Override
    public boolean enVigueur(String identite, IdentifiantEtablissement etablissement) {
        return cloisonnement.restreindreA(etablissement,
                () -> comptes.compterEnVigueur(etablissement.code(), identite, ETABLISSEMENT_OUVERT) > 0);
    }

    @Override
    public boolean subsiste(String identite, IdentifiantEtablissement etablissement) {
        return cloisonnement.restreindreA(etablissement,
                () -> comptes.countByEtablissementAndIdentifiantMetier(etablissement.code(), identite) > 0);
    }

    @Override
    public boolean auMoinsUnDans(IdentifiantEtablissement etablissement) {
        return comptes.countByEtablissement(etablissement.code()) > 0;
    }
}
