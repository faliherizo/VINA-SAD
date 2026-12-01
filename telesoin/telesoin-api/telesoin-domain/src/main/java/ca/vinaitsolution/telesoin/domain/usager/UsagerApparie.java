package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.Locale;

/**
 * Un usager de l'établissement qu'une ligne du RSIPA désigne (ADR-0177) : de quoi le reconnaître à l'écran — nom,
 * prénom, naissance —, rien de plus.
 */
public record UsagerApparie(IdentifiantUsager usager, String nom, String prenom, LocalDate naissance) {

    public UsagerApparie {
        if (usager == null || nom == null || prenom == null || naissance == null) {
            throw new RegleMetierViolee("refus.domaine.usager.usager-apparie-reconnaissable",
                    "Un usager apparié se reconnaît à son nom, son prénom et sa naissance.");
        }
    }

    /**
     * Vrai si le nom écrit au fichier est celui de la fiche, aux accents, à la casse et à la ponctuation près :
     * « Côté » vaut « COTE », « St-Pierre » vaut « St Pierre ».
     */
    boolean porteLeNom(String ecrit) {
        return compact(ecrit).equals(compact(nom));
    }

    private static String compact(String texte) {
        return Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]", "");
    }
}
