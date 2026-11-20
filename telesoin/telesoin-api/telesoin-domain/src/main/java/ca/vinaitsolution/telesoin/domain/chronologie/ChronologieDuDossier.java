package ca.vinaitsolution.telesoin.domain.chronologie;

import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * La chronologie unifiée du dossier d'un usager (critère 3.6 du Devis, ADR-0042) : ce que chaque source a
 * rendu, réuni, filtré, ordonné, puis découpé en pages.
 *
 * <p><strong>Ordre</strong> : la date d'effet d'abord, la plus récente en tête — ce qui est arrivé, non ce
 * qui a été écrit —; à date égale, la consignation la plus récente; puis la rubrique et l'identifiant, pour
 * qu'une page relue rende les mêmes lignes dans le même ordre.
 *
 * <p><strong>Une fois chacun</strong> : un élément qu'une source rendrait deux fois (même rubrique, même
 * identifiant) ne compte qu'une fois; c'est la première lecture qui l'emporte.
 */
public final class ChronologieDuDossier {

    private static final Comparator<ElementDeChronologie> ORDRE = Comparator
            .comparing(ElementDeChronologie::effetA).reversed()
            .thenComparing(Comparator.comparing((ElementDeChronologie element) -> element.imputation().consigneA())
                    .reversed())
            .thenComparing(element -> element.reference().cle());

    private final List<ElementDeChronologie> elements;

    private ChronologieDuDossier(List<ElementDeChronologie> elements) {
        this.elements = elements;
    }

    /** Réunit ce que les sources ont rendu, sans doublon, dans l'ordre de la chronologie. */
    public static ChronologieDuDossier reunir(List<ElementDeChronologie> rendus) {
        Map<String, ElementDeChronologie> uniques = new LinkedHashMap<>();
        rendus.forEach(element -> uniques.putIfAbsent(element.reference().cle(), element));
        return new ChronologieDuDossier(uniques.values().stream().sorted(ORDRE).toList());
    }

    /** La page demandée des éléments que le filtre retient; le total compte tous ceux qu'il retient. */
    public Page<ElementDeChronologie> page(FiltreDuDossier filtre, Pagination pagination) {
        return Paginer.page(elements.stream().filter(filtre::retient).toList(), pagination);
    }

    public List<ElementDeChronologie> elements() {
        return elements;
    }

    /** Découpe d'une liste déjà filtrée et ordonnée; partagée avec l'historique. */
    static final class Paginer {

        private Paginer() {
        }

        static <T> Page<T> page(List<T> retenus, Pagination pagination) {
            int debut = Math.min(pagination.decalage(), retenus.size());
            int fin = Math.min(debut + pagination.taillePage(), retenus.size());
            return Page.de(retenus.subList(debut, fin), pagination, retenus.size());
        }
    }
}
