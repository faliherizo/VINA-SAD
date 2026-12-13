package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.libelle.DepotPreferencesDeLangue;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import java.util.Optional;
import org.springframework.stereotype.Repository;

/**
 * La langue de l'interface retenue au profil (critère 1.2, ADR-0120; ADR-0229), dans la colonne
 * {@code compte_utilisateur.langue_preferee} (Liquibase 162).
 *
 * <p>Une colonne du compte plutôt qu'une table : la préférence naît, se lit et se détruit avec lui, sans
 * registre de conservation propre. La personne est cherchée par établissement et identité métier, comme pour
 * la vérification des sessions (index {@code idx_compte_identite_metier}).
 */
@Repository
public class PreferencesDeLangueJpa implements DepotPreferencesDeLangue {

    private final PreferencesDeLangueRepository preferences;
    private final CloisonnementDeLaBase cloisonnement;

    public PreferencesDeLangueJpa(PreferencesDeLangueRepository preferences, CloisonnementDeLaBase cloisonnement) {
        this.preferences = preferences;
        this.cloisonnement = cloisonnement;
    }

    @Override
    public Optional<LangueDeLibelle> preferee(IdentifiantEtablissement etablissement, String personne) {
        return cloisonnement.restreindreA(etablissement,
                () -> preferences.preferee(etablissement.code(), personne).map(LangueDeLibelle::new));
    }

    @Override
    public void retenir(IdentifiantEtablissement etablissement, String personne, LangueDeLibelle langue) {
        int modifies = cloisonnement.restreindreA(etablissement,
                () -> preferences.retenir(etablissement.code(), personne, langue.code()));
        if (modifies == 0) {
            throw new RessourceIntrouvable("refus.infrastructure.persistance.aucun-compte-porte-identite-etablissement",
                    "Aucun compte ne porte cette identité dans l'établissement.");
        }
    }
}
