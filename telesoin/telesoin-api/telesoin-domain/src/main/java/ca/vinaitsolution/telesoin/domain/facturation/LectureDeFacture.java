package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * La lecture d'une facture de prestataire au format d'échange TFP1 (critère 9.1, ADR-0067) — format d'hypothèse, en
 * attendant celui des prestataires de l'organisme : un fichier texte, séparateur « ; », une première ligne
 * {@code nam;date;service;quantite;montant}, puis une ligne par service (date AAAA-MM-JJ, quantité et montant en
 * dollars, virgule ou point décimal). Chaque ligne fautive est dite, avec son numéro; aucune n'est devinée.
 */
public final class LectureDeFacture {

    public static final String ENTETE = "nam;date;service;quantite;montant";
    public static final int LIGNES_MAXIMUM = 10_000;

    private LectureDeFacture() {
    }

    /** Les lignes lues, et les erreurs de celles qui ne se lisent pas. */
    public record Lecture(List<LigneDeFacture> lignes, List<String> erreurs) {

        public Lecture {
            lignes = List.copyOf(lignes);
            erreurs = List.copyOf(erreurs);
        }
    }

    public static Lecture lire(String contenu) {
        List<String> brutes = contenu == null ? List.of()
                : contenu.lines().map(String::strip).filter(ligne -> !ligne.isEmpty()).toList();
        if (brutes.isEmpty() || !ENTETE.equalsIgnoreCase(brutes.getFirst().replace(" ", ""))) {
            return new Lecture(List.of(), List.of("La première ligne doit être « " + ENTETE + " »."));
        }
        if (brutes.size() - 1 > LIGNES_MAXIMUM) {
            return new Lecture(List.of(), List.of("Une facture tient au plus 10 000 lignes."));
        }
        List<LigneDeFacture> lignes = new ArrayList<>();
        List<String> erreurs = new ArrayList<>();
        for (int numero = 1; numero < brutes.size(); numero++) {
            try {
                lignes.add(ligne(numero, brutes.get(numero)));
            } catch (RegleMetierViolee | DateTimeParseException | NumberFormatException | ArithmeticException fautive) {
                erreurs.add("Ligne " + (numero + 1) + " : " + raison(fautive));
            }
        }
        if (lignes.isEmpty() && erreurs.isEmpty()) {
            erreurs.add("La facture ne porte aucune ligne.");
        }
        return new Lecture(lignes, erreurs);
    }

    private static LigneDeFacture ligne(int rang, String brute) {
        String[] champs = brute.split(";", -1);
        if (champs.length != 5) {
            throw new RegleMetierViolee("cinq champs sont attendus, séparés par « ; ».");
        }
        return new LigneDeFacture(rang, champs[0].strip().replace(" ", "").toUpperCase(java.util.Locale.ROOT),
                LocalDate.parse(champs[1].strip()), champs[2].strip(), decimal(champs[3]),
                decimal(champs[4]).movePointRight(2).setScale(0, java.math.RoundingMode.UNNECESSARY).longValueExact());
    }

    private static BigDecimal decimal(String valeur) {
        return new BigDecimal(valeur.strip().replace(',', '.'));
    }

    private static String raison(RuntimeException fautive) {
        return switch (fautive) {
            case DateTimeParseException date -> "date illisible (AAAA-MM-JJ attendue).";
            case NumberFormatException nombre -> "quantité ou montant illisible.";
            case ArithmeticException arrondi -> "montant de plus de deux décimales.";
            default -> fautive.getMessage();
        };
    }
}
