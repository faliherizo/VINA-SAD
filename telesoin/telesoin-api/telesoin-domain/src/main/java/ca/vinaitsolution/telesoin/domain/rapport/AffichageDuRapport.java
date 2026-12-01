package ca.vinaitsolution.telesoin.domain.rapport;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.math.BigDecimal;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Les filtres et le tri qu'une personne applique à un rapport (critère 11.2 du Devis, ADR-0034).
 *
 * <p>Ils s'appliquent aux lignes que le rapport a déjà calculées, dans le domaine. Un rapport du projet
 * tient en quelques dizaines de lignes agrégées : filtrer en mémoire ne coûte rien, et cela garde la
 * requête fixe — aucun nom de colonne ni aucune valeur venus du client n'y entrent.
 *
 * <p>Le tri des nombres est numérique (« 10 » après « 9 »), celui des textes suit l'ordre alphabétique
 * français, accents compris; les lignes égales gardent l'ordre du rapport.
 */
public record AffichageDuRapport(List<FiltreDeColonne> filtres, Optional<TriDeColonne> tri) {

    /** Au-delà, un affichage cesse d'être lisible — et cesse d'être une vue qu'on retrouve. */
    public static final int FILTRES_AU_PLUS = 10;

    public AffichageDuRapport {
        filtres = List.copyOf(filtres == null ? List.of() : filtres);
        tri = tri == null ? Optional.empty() : tri;
        if (filtres.size() > FILTRES_AU_PLUS) {
            throw new RegleMetierViolee("refus.domaine.rapport.rapport-admet-plus-10-filtres",
                    "Un rapport admet au plus 10 filtres.");
        }
    }

    /** Le rapport tel que calculé, sans filtre ni tri. */
    public static AffichageDuRapport brut() {
        return new AffichageDuRapport(List.of(), Optional.empty());
    }

    public boolean estBrut() {
        return filtres.isEmpty() && tri.isEmpty();
    }

    /** Refuse un filtre ou un tri qui nomme une colonne que ce type ne déclare pas. */
    public AffichageDuRapport pour(TypeRapport type) {
        filtres.forEach(filtre -> filtre.pour(type));
        tri.ifPresent(choisi -> choisi.rangDans(type));
        return this;
    }

    /** Les lignes retenues par tous les filtres, dans l'ordre demandé. */
    public Rapport appliquer(Rapport rapport) {
        TypeRapport type = rapport.type();
        pour(type);
        List<List<String>> lignes = new ArrayList<>();
        for (List<String> ligne : rapport.lignes()) {
            if (retient(type, ligne)) {
                lignes.add(ligne);
            }
        }
        tri.ifPresent(choisi -> lignes.sort(comparateur(type, choisi)));
        return new Rapport(type, rapport.portefeuille(), lignes, rapport.produitA());
    }

    private boolean retient(TypeRapport type, List<String> ligne) {
        for (FiltreDeColonne filtre : filtres) {
            int rang = filtre.rangDans(type);
            if (!filtre.retient(ligne.get(rang), FiltreDeColonne.estNumerique(type.colonnes().get(rang)))) {
                return false;
            }
        }
        return true;
    }

    private static Comparator<List<String>> comparateur(TypeRapport type, TriDeColonne tri) {
        int rang = tri.rangDans(type);
        Comparator<String> cellules = FiltreDeColonne.estNumerique(type.colonnes().get(rang))
                ? AffichageDuRapport::comparerDesNombres : comparateurDeTextes();
        Comparator<List<String>> parColonne = Comparator.comparing(ligne -> valeur(ligne.get(rang)), cellules);
        return tri.sens() == SensDuTri.DECROISSANT ? parColonne.reversed() : parColonne;
    }

    private static String valeur(String cellule) {
        return cellule == null ? "" : cellule;
    }

    /** Une cellule qui n'est pas un nombre (vide) se range avant tous les nombres. */
    private static int comparerDesNombres(String gauche, String droite) {
        BigDecimal premier = FiltreDeColonne.nombreOuNull(gauche);
        BigDecimal second = FiltreDeColonne.nombreOuNull(droite);
        if (premier == null || second == null) {
            return Boolean.compare(premier != null, second != null);
        }
        return premier.compareTo(second);
    }

    private static Comparator<String> comparateurDeTextes() {
        Collator collator = Collator.getInstance(Locale.CANADA_FRENCH);
        collator.setStrength(Collator.SECONDARY);
        return collator::compare;
    }
}
