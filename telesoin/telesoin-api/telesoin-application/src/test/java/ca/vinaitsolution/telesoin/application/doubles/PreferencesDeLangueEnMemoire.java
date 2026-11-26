package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.libelle.DepotPreferencesDeLangue;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Préférences de langue en mémoire, pour les comptes déclarés; même contrat que l'adaptateur JDBC. */
public class PreferencesDeLangueEnMemoire implements DepotPreferencesDeLangue {

    private final Set<String> comptes = new HashSet<>();
    private final Map<String, LangueDeLibelle> preferences = new HashMap<>();

    public PreferencesDeLangueEnMemoire avecCompte(IdentifiantEtablissement etablissement, String personne) {
        comptes.add(cle(etablissement, personne));
        return this;
    }

    @Override
    public Optional<LangueDeLibelle> preferee(IdentifiantEtablissement etablissement, String personne) {
        return Optional.ofNullable(preferences.get(cle(etablissement, personne)));
    }

    @Override
    public void retenir(IdentifiantEtablissement etablissement, String personne, LangueDeLibelle langue) {
        String cle = cle(etablissement, personne);
        if (!comptes.contains(cle)) {
            throw new RessourceIntrouvable("Aucun compte ne porte cette identité dans l'établissement.");
        }
        preferences.put(cle, langue);
    }

    private static String cle(IdentifiantEtablissement etablissement, String personne) {
        return etablissement.code() + '/' + personne;
    }
}
