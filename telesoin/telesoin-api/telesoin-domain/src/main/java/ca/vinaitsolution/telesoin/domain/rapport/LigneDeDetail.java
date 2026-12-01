package ca.vinaitsolution.telesoin.domain.rapport;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;

/**
 * Un élément compté par une ligne de rapport (critère 11.2 du Devis, ADR-0034) : sa référence, l'usager
 * qu'il vise et l'équipe qui le porte — de quoi le nommer et le borner à la portée d'équipe —, puis les
 * valeurs propres au détail, sans l'usager ni l'équipe.
 */
public record LigneDeDetail(String reference, IdentifiantUsager usager, IdentifiantEquipe equipe,
                            List<String> valeurs) {

    public LigneDeDetail {
        if (reference == null || reference.isBlank() || usager == null || equipe == null) {
            throw new RegleMetierViolee("refus.domaine.rapport.element-detaille-porte-reference-usager-equipe",
                    "Un élément détaillé porte sa référence, son usager et son équipe.");
        }
        valeurs = List.copyOf(valeurs == null ? List.of() : valeurs);
    }
}
