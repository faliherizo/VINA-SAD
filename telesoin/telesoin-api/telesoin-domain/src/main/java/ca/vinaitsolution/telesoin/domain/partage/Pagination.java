package ca.vinaitsolution.telesoin.domain.partage;

/**
 * Fenêtre de lecture demandée sur une liste.
 *
 * <p>Objet valeur du domaine, et non un type de Spring Data : les ports resteraient sinon liés à un
 * cadre technique, ce que la règle de dépendance interdit. La traduction vers {@code Pageable} a
 * lieu dans l'adaptateur de persistance.
 *
 * <p>La taille est bornée. Sans plafond, un client — ou un intervenant curieux modifiant l'adresse —
 * peut demander la cohorte entière en une requête et faire tomber la mémoire du serveur. Le plafond
 * est une mesure de disponibilité, pas un confort d'affichage.
 */
public record Pagination(int numeroPage, int taillePage) {

    public static final int TAILLE_PAR_DEFAUT = 25;
    public static final int TAILLE_MAXIMALE = 200;

    public Pagination {
        if (numeroPage < 0) {
            throw new RegleMetierViolee("refus.domaine.partage.numero-page-peut-etre-negatif",
                    "Le numéro de page ne peut pas être négatif.");
        }
        if (taillePage < 1) {
            throw new RegleMetierViolee("refus.domaine.partage.taille-page-doit-etre-moins-element",
                    "La taille de page doit être d'au moins un élément.");
        }
        if (taillePage > TAILLE_MAXIMALE) {
            throw new RegleMetierViolee("refus.domaine.partage.taille-page-peut-depasser-elements",
                    "La taille de page ne peut pas dépasser {{tailleMaximale}} éléments.",
                    ParametreDeRefus.texte("tailleMaximale", String.valueOf(TAILLE_MAXIMALE)));
        }
    }

    public static Pagination premiere() {
        return new Pagination(0, TAILLE_PAR_DEFAUT);
    }

    /** Tolère des valeurs nulles venues du transport, sans imposer de valeur par défaut au client. */
    public static Pagination de(Integer numeroPage, Integer taillePage) {
        return new Pagination(
                numeroPage == null ? 0 : numeroPage,
                taillePage == null ? TAILLE_PAR_DEFAUT : taillePage);
    }

    public int decalage() {
        return numeroPage * taillePage;
    }

    public Pagination suivante() {
        return new Pagination(numeroPage + 1, taillePage);
    }
}
