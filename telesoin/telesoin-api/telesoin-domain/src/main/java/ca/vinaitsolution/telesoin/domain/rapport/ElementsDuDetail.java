package ca.vinaitsolution.telesoin.domain.rapport;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;
import java.util.Optional;

/**
 * Ce que montre la liste des éléments derrière une ligne de rapport (critère 11.2, ADR-0034 et ADR-0220) : ses
 * colonnes, si chaque élément nomme un usager et son équipe, et l'écran d'un élément.
 *
 * @param colonnes   colonnes du détail; un détail nominatif commence toujours par l'usager puis l'équipe
 * @param nominatifs vrai si chaque élément vise un usager, que l'écran nomme
 * @param chemin     écran d'un élément, où {@code {reference}} et {@code {usager}} sont remplacés; absent si
 *                   l'élément n'a pas d'écran propre
 */
public record ElementsDuDetail(List<TypeRapport.ColonneRapport> colonnes, boolean nominatifs, String chemin) {

    private static final List<String> TETE_NOMINATIVE = List.of("usager", "equipe");

    public ElementsDuDetail {
        colonnes = List.copyOf(colonnes);
        List<String> tete = colonnes.stream().limit(2).map(TypeRapport.ColonneRapport::nom).toList();
        if (nominatifs && !tete.equals(TETE_NOMINATIVE)) {
            throw new RegleMetierViolee("refus.domaine.rapport.detail-nominatif-commence-par-usager-equipe",
                    "Un détail nominatif commence par les colonnes « usager » puis « equipe ».");
        }
    }

    /** L'écran de cet élément, s'il en a un. */
    public Optional<String> lien(LigneDeDetail element) {
        String usager = element.usagerVise().map(IdentifiantUsager::toString).orElse("");
        return Optional.ofNullable(chemin)
                .map(gabarit -> gabarit.replace("{reference}", element.reference()).replace("{usager}", usager));
    }
}
