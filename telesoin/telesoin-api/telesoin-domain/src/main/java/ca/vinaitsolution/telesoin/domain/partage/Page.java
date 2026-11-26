package ca.vinaitsolution.telesoin.domain.partage;

import java.util.List;
import java.util.function.Function;

/**
 * Tranche d'une liste, accompagnée du total.
 *
 * <p>Le total est renvoyé parce qu'un intervenant a besoin de savoir combien d'usagers ou d'alertes
 * existent au-delà de ce qu'il voit : « 25 de 412 » se lit autrement que « 25 ». C'est aussi ce qui
 * permet à l'interface de décider s'il reste quelque chose à charger.
 */
public record Page<T>(List<T> elements, int numeroPage, int taillePage, long total) {

    public Page {
        elements = elements == null ? List.of() : List.copyOf(elements);
        if (numeroPage < 0 || taillePage < 1 || total < 0) {
            throw new RegleMetierViolee("refus.domaine.partage.page-mal-formee-numero-taille-total-invalide",
                    "Page mal formée : numéro, taille ou total invalide.");
        }
    }

    public static <T> Page<T> vide(Pagination pagination) {
        return new Page<>(List.of(), pagination.numeroPage(), pagination.taillePage(), 0);
    }

    public static <T> Page<T> de(List<T> elements, Pagination pagination, long total) {
        return new Page<>(elements, pagination.numeroPage(), pagination.taillePage(), total);
    }

    /** Convertit les éléments sans perdre les informations de pagination. */
    public <R> Page<R> transformer(Function<T, R> conversion) {
        return new Page<>(elements.stream().map(conversion).toList(), numeroPage, taillePage, total);
    }

    public int nombreDePages() {
        // Pas de garde sur une taille nulle : le constructeur refuse déjà taillePage < 1.
        // La rajouter ici serait une branche que rien ne peut atteindre.
        return (int) Math.ceil((double) total / taillePage);
    }

    public boolean aUnePageSuivante() {
        return (long) (numeroPage + 1) * taillePage < total;
    }

    public boolean estVide() {
        return elements.isEmpty();
    }
}
