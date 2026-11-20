package ca.vinaitsolution.telesoin.domain.chronologie;

import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * L'historique des modifications du dossier d'un usager (critère 3.4 du Devis, ADR-0042) : qui a modifié
 * quoi et quand, toutes rubriques confondues, la plus récente modification d'abord.
 *
 * <p>Ordonné sur l'instant de consignation — c'est l'écriture qu'il raconte, non l'événement clinique —,
 * puis sur la rubrique et l'identifiant pour un ordre stable. Une ligne rendue deux fois ne compte qu'une
 * fois.
 */
public final class HistoriqueDuDossier {

    private static final Comparator<ModificationDuDossier> ORDRE = Comparator
            .comparing(ModificationDuDossier::consigneeA).reversed()
            .thenComparing(modification -> modification.reference().cle());

    private final List<ModificationDuDossier> modifications;

    private HistoriqueDuDossier(List<ModificationDuDossier> modifications) {
        this.modifications = modifications;
    }

    public static HistoriqueDuDossier reunir(List<ModificationDuDossier> rendues) {
        Map<String, ModificationDuDossier> uniques = new LinkedHashMap<>();
        rendues.forEach(modification -> uniques.putIfAbsent(modification.reference().cle(), modification));
        return new HistoriqueDuDossier(uniques.values().stream().sorted(ORDRE).toList());
    }

    public Page<ModificationDuDossier> page(FiltreDuDossier filtre, Pagination pagination) {
        return ChronologieDuDossier.Paginer.page(modifications.stream().filter(filtre::retient).toList(), pagination);
    }

    public List<ModificationDuDossier> modifications() {
        return modifications;
    }
}
