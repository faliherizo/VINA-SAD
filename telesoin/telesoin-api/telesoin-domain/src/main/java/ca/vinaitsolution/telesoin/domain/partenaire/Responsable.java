package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Une personne responsable chez le partenaire (critère 8.1) : son nom, sa fonction et comment la joindre. */
public record Responsable(String nom, String fonction, Coordonnees coordonnees) {

    static final int NOM_MAXIMAL = 200;

    public Responsable {
        nom = Coordonnees.nettoyer(nom, NOM_MAXIMAL, "Le nom du responsable");
        fonction = Coordonnees.nettoyer(fonction, NOM_MAXIMAL, "La fonction du responsable");
        if (nom == null) {
            throw new RegleMetierViolee("refus.domaine.partenaire.responsable-nomme", "Un responsable est nommé.");
        }
        if (coordonnees == null) {
            throw new RegleMetierViolee("refus.domaine.partenaire.donnez-telephone-courriel-joindre",
                    "Donnez un téléphone ou un courriel pour joindre « {{nom}} ».",
                    ParametreDeRefus.texte("nom", String.valueOf(nom)));
        }
    }
}
