package ca.vinaitsolution.telesoin.domain.rapport;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;

/**
 * Résultat d'un rapport : ses colonnes déclarées et ses lignes de valeurs.
 *
 * <p>La structure est volontairement tabulaire et sans mise en forme. C'est ce qui permet de servir
 * le même résultat à l'écran, en CSV et — le jour venu — en PDF, sans que trois représentations
 * puissent se contredire.
 *
 * <p>Chaque ligne doit avoir exactement autant de cellules que le type déclare de colonnes. Une
 * ligne décalée d'une cellule produit un tableau plausible et faux, ce qu'aucune relecture humaine
 * ne rattrape.
 */
public record Rapport(TypeRapport type, PortefeuilleRapport portefeuille, List<List<String>> lignes,
                      Instant produitA) {

    public Rapport {
        if (type == null || portefeuille == null) {
            throw new RegleMetierViolee("refus.domaine.rapport.rapport-porte-toujours-type-portefeuille",
                    "Un rapport porte toujours son type et son portefeuille.");
        }
        if (produitA == null) {
            throw new RegleMetierViolee("refus.domaine.rapport.horodatage-production-obligatoire",
                    "L'horodatage de production est obligatoire.");
        }
        lignes = lignes == null ? List.of() : List.copyOf(lignes);
        int attendues = type.colonnes().size();
        for (List<String> ligne : lignes) {
            if (ligne.size() != attendues) {
                throw new RegleMetierViolee("refus.domaine.rapport.rapport-declare-colonnes-ligne-porte",
                        "Le rapport « {{type}} » déclare {{attendues}} colonnes ; une ligne en porte {{ligne}}.",
                        ParametreDeRefus.texte("type", String.valueOf(type.code())),
                        ParametreDeRefus.texte("attendues", String.valueOf(attendues)),
                        ParametreDeRefus.texte("ligne", String.valueOf(ligne.size())));
            }
        }
    }

    public boolean estVide() {
        return lignes.isEmpty();
    }
}
