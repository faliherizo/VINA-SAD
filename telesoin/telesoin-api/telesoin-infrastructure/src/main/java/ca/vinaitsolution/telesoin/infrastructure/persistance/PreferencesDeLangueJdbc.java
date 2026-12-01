package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.libelle.DepotPreferencesDeLangue;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * La langue de l'interface retenue au profil (critère 1.2, ADR-0120), dans la colonne
 * {@code compte_utilisateur.langue_preferee} (Liquibase 162).
 *
 * <p>Une colonne du compte plutôt qu'une table : la préférence naît, se lit et se détruit avec lui, sans
 * registre de conservation propre. La personne est cherchée par établissement et identité métier, comme pour
 * la vérification des sessions (index {@code idx_compte_identite_metier}).
 */
@Repository
public class PreferencesDeLangueJdbc implements DepotPreferencesDeLangue {

    private final JdbcClient jdbc;
    private final CloisonnementDeLaBase cloisonnement;

    public PreferencesDeLangueJdbc(JdbcClient jdbc, CloisonnementDeLaBase cloisonnement) {
        this.jdbc = jdbc;
        this.cloisonnement = cloisonnement;
    }

    @Override
    public Optional<LangueDeLibelle> preferee(IdentifiantEtablissement etablissement, String personne) {
        return cloisonnement.restreindreA(etablissement, () -> jdbc.sql("""
                        select langue_preferee from compte_utilisateur
                        where etablissement = ? and identifiant_metier = ? and langue_preferee is not null""")
                .params(etablissement.code(), personne)
                .query(String.class).optional().map(LangueDeLibelle::new));
    }

    @Override
    public void retenir(IdentifiantEtablissement etablissement, String personne, LangueDeLibelle langue) {
        int modifies = cloisonnement.restreindreA(etablissement, () -> jdbc.sql("""
                        update compte_utilisateur set langue_preferee = ?
                        where etablissement = ? and identifiant_metier = ?""")
                .params(langue.code(), etablissement.code(), personne)
                .update());
        if (modifies == 0) {
            throw new RessourceIntrouvable("refus.infrastructure.persistance.aucun-compte-porte-identite-etablissement",
                    "Aucun compte ne porte cette identité dans l'établissement.");
        }
    }
}
