package ca.vinaitsolution.telesoin.domain.libelle;

import java.time.Instant;
import java.util.Optional;

/**
 * Un libellé de l'interface surchargé par l'établissement, pour une langue (critère 1.2, ADR-0087).
 *
 * <p>Jamais modifiée : une nouvelle surcharge s'ajoute à l'historique. Une surcharge <strong>sans
 * valeur</strong> rend le libellé livré — c'est ainsi qu'on revient à l'origine sans effacer que
 * l'établissement l'avait renommé, ni qui l'avait fait.
 *
 * @param valeur le texte retenu, ou vide pour revenir au libellé livré
 */
public record SurchargeDeLibelle(CleDeLibelle cle, LangueDeLibelle langue, Optional<String> valeur, String auteur,
                                 Instant saisieA) {

    public SurchargeDeLibelle {
        if (cle == null || langue == null || valeur == null || auteur == null || auteur.isBlank()
                || saisieA == null) {
            throw new LibelleInvalide("refus.domaine.libelle.surcharge-libelle-porte-cle-langue-texte-retour",
                    "Une surcharge de libellé porte sa clé, sa langue, son texte ou son retour au libellé "
                    + "livré, son auteur et son instant de saisie.");
        }
    }

    public boolean estUnRetourAuLibelleLivre() {
        return valeur.isEmpty();
    }
}
