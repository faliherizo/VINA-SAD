package ca.vinaitsolution.telesoin.domain.libelle;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Optional;

/**
 * Port de la langue de l'interface retenue au profil d'une personne (critère 1.2, ADR-0120).
 *
 * <p>La personne est désignée par son établissement et son identité métier : une préférence ne se lit ni ne
 * s'écrit pour le compte d'un autre établissement.
 */
public interface DepotPreferencesDeLangue {

    /** La langue que la personne a choisie, vide si elle n'en a retenu aucune. */
    Optional<LangueDeLibelle> preferee(IdentifiantEtablissement etablissement, String personne);

    /**
     * Retient la langue choisie par la personne.
     *
     * @throws ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable si aucun compte ne porte cette identité
     */
    void retenir(IdentifiantEtablissement etablissement, String personne, LangueDeLibelle langue);
}
