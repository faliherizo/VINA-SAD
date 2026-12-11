package ca.vinaitsolution.telesoin.domain.rapport;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;
import java.util.Optional;

/**
 * Un élément compté par une ligne de rapport (critère 11.2 du Devis, ADR-0034 et ADR-0220) : sa référence, l'usager
 * qu'il vise et l'équipe qui le porte — de quoi le nommer et le borner à la portée d'équipe —, puis les valeurs
 * propres au détail, sans l'usager ni l'équipe.
 *
 * <p>Un appareil du parc ou une entrée du journal ne visent pas un usager : {@link #anonyme} les porte sans lui. Une
 * alerte ou une note peuvent n'avoir aucune équipe responsable : l'équipe est alors absente.
 *
 * @param usager l'usager visé; absent pour un élément qui n'en vise pas
 * @param equipe l'équipe qui porte l'élément; absente s'il n'en a pas
 */
public record LigneDeDetail(String reference, IdentifiantUsager usager, IdentifiantEquipe equipe,
                            List<String> valeurs) {

    public LigneDeDetail {
        if (reference == null || reference.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.rapport.element-detaille-porte-sa-reference",
                    "Un élément détaillé porte sa référence.");
        }
        valeurs = List.copyOf(valeurs == null ? List.of() : valeurs);
    }

    /** Un élément qui ne vise aucun usager : un appareil, une entrée du journal. */
    public static LigneDeDetail anonyme(String reference, List<String> valeurs) {
        return new LigneDeDetail(reference, null, null, valeurs);
    }

    public Optional<IdentifiantUsager> usagerVise() {
        return Optional.ofNullable(usager);
    }

    public Optional<IdentifiantEquipe> equipePorteuse() {
        return Optional.ofNullable(equipe);
    }
}
