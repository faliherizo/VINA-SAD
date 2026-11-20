package ca.vinaitsolution.telesoin.domain.exercice;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Champs d'exercice qu'un établissement reconnaît à un compte (Devis 4.1) : des valeurs du
 * référentiel « profession », attribuées par l'administration.
 *
 * <p>Jamais la profession que la personne déclare à son profil : une donnée qu'on se donne à soi-même
 * ne décide pas de ce qu'on a le droit de consigner (voir {@code ProfilUtilisateur}).
 */
public record ChampsDExercice(Set<IdentifiantValeur> valeurs) {

    public ChampsDExercice {
        valeurs = valeurs == null ? Set.of() : Set.copyOf(valeurs);
    }

    public static ChampsDExercice aucun() {
        return new ChampsDExercice(Set.of());
    }

    /**
     * L'état courant, rejoué depuis le registre des mouvements dans leur ordre d'inscription : une
     * attribution ajoute le champ, un retrait l'ôte.
     */
    public static ChampsDExercice rejouer(List<MouvementDExercice> mouvements) {
        Set<IdentifiantValeur> courants = new LinkedHashSet<>();
        for (MouvementDExercice mouvement : mouvements) {
            if (mouvement.attribution()) {
                courants.add(mouvement.champ());
            } else {
                courants.remove(mouvement.champ());
            }
        }
        return new ChampsDExercice(courants);
    }

    public boolean contient(IdentifiantValeur champ) {
        return valeurs.contains(champ);
    }

    /** Vrai si au moins un de ces champs figure parmi ceux du compte. */
    public boolean rejointUnDe(Collection<IdentifiantValeur> autorises) {
        return autorises.stream().anyMatch(valeurs::contains);
    }
}
