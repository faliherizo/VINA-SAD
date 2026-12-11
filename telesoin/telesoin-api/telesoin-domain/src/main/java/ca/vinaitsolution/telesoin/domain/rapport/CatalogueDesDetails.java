package ca.vinaitsolution.telesoin.domain.rapport;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Les détails d'indicateurs offerts, par rapport (critère 11.2 du Devis, ADR-0220) : le registre des sources
 * inscrites. Un rapport offre son détail parce qu'une source s'y inscrit, non parce qu'un aiguillage le cite.
 *
 * <p>Deux sources pour un même rapport sont refusées à la construction : le détail d'une ligne doit avoir une seule
 * définition, sans quoi deux écrans pourraient lister deux ensembles différents derrière le même chiffre.
 */
public final class CatalogueDesDetails {

    private final Map<TypeRapport, SourceDuDetail> sources = new EnumMap<>(TypeRapport.class);

    public CatalogueDesDetails(List<? extends SourceDuDetail> inscrites) {
        for (SourceDuDetail source : List.copyOf(inscrites)) {
            TypeRapport type = source.offert().type();
            if (sources.putIfAbsent(type, source) != null) {
                throw new RegleMetierViolee("refus.domaine.rapport.detail-inscrit-deux-fois",
                        "Le détail du rapport « {{type}} » est inscrit deux fois.",
                        ParametreDeRefus.texte("type", type.code()));
            }
        }
    }

    /** Le détail que ce rapport offre, s'il en offre un. */
    public Optional<DetailOffert> offert(TypeRapport type) {
        return Optional.ofNullable(sources.get(type)).map(SourceDuDetail::offert);
    }

    /** La source du détail de ce rapport, ou le refus motivé s'il n'en offre pas. */
    public SourceDuDetail exiger(TypeRapport type) {
        return Optional.ofNullable(sources.get(type)).orElseThrow(() -> new RegleMetierViolee(
                "refus.domaine.rapport.rapport-offre-detail-lignes-comptent-elements-nominatifs",
                "Le rapport « {{type}} » n'offre pas de détail.",
                ParametreDeRefus.texte("type", type.code())));
    }
}
