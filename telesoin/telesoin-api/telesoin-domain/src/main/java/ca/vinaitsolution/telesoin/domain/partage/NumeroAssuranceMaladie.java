package ca.vinaitsolution.telesoin.domain.partage;

import java.util.Map;

/**
 * Numéro d'assurance maladie du Québec (NAM), sous forme d'objet valeur immuable.
 *
 * <p>Format : quatre lettres (trois du nom de famille, une du prénom) suivies de huit chiffres
 * {@code AAMMJJXC} — année, mois (majoré de 50 pour le sexe féminin), jour, caractère de distinction
 * des jumeaux et chiffre de contrôle.
 *
 * <p>L'algorithme de contrôle est repris du socle {@code angular-tra}
 * ({@code sigct-ui-ng-lib/src/lib/utils/nam-validator.ts}) : chaque caractère significatif est
 * converti par une table puis pondéré, et le dernier chiffre de la somme doit correspondre au chiffre
 * de contrôle. L'ambiguïté de siècle est levée en réessayant sur l'année moins cent ans.
 *
 * <p>La construction d'une instance garantit la validité : un NAM invalide ne peut pas exister dans
 * le système.
 */
public record NumeroAssuranceMaladie(String valeur) {

    private static final int LONGUEUR = 12;

    /** Table de conversion caractère -> code, reprise telle quelle du socle existant. */
    private static final Map<Character, Integer> CODES = Map.ofEntries(
            Map.entry('A', 193), Map.entry('B', 194), Map.entry('C', 195), Map.entry('D', 196),
            Map.entry('E', 197), Map.entry('F', 198), Map.entry('G', 199), Map.entry('H', 200),
            Map.entry('I', 201), Map.entry('J', 209), Map.entry('K', 210), Map.entry('L', 211),
            Map.entry('M', 212), Map.entry('N', 213), Map.entry('O', 214), Map.entry('P', 215),
            Map.entry('Q', 216), Map.entry('R', 217), Map.entry('S', 226), Map.entry('T', 227),
            Map.entry('U', 228), Map.entry('V', 229), Map.entry('W', 230), Map.entry('X', 231),
            Map.entry('Y', 232), Map.entry('Z', 233), Map.entry('0', 240), Map.entry('1', 241),
            Map.entry('2', 242), Map.entry('3', 243), Map.entry('4', 244), Map.entry('5', 245),
            Map.entry('6', 246), Map.entry('7', 247), Map.entry('8', 248), Map.entry('9', 249));

    public NumeroAssuranceMaladie {
        valeur = normaliser(valeur);
        if (!estStructurellementValide(valeur)) {
            throw new RegleMetierViolee("refus.domaine.partage.numero-assurance-maladie-doit-comporter-quatre",
                    "Le numéro d'assurance maladie doit comporter quatre lettres suivies de huit chiffres.");
        }
        if (!chiffreDeControleEstValide(valeur)) {
            throw new RegleMetierViolee("refus.domaine.partage.chiffre-controle-numero-assurance-maladie",
                    "Le chiffre de contrôle du numéro d'assurance maladie est invalide.");
        }
    }

    /** Retire les séparateurs et met en majuscules. Accepte {@code ABCD-1234-5678} comme {@code ABCD12345678}. */
    public static String normaliser(String brut) {
        if (brut == null) {
            return "";
        }
        return brut.toUpperCase().replaceAll("[^A-Z0-9]", "");
    }

    /** Indique si une chaîne quelconque constitue un NAM valide, sans lever d'exception. */
    public static boolean estValide(String brut) {
        String normalise = normaliser(brut);
        return estStructurellementValide(normalise) && chiffreDeControleEstValide(normalise);
    }

    private static boolean estStructurellementValide(String normalise) {
        return normalise.length() == LONGUEUR && normalise.matches("^[A-Z]{4}[0-9]{8}$");
    }

    private static boolean chiffreDeControleEstValide(String n) {
        int anneeCourte = Integer.parseInt(n.substring(4, 6));
        int moisEncode = Integer.parseInt(n.substring(6, 8));
        boolean feminin = moisEncode > 50;
        int mois = feminin ? moisEncode - 50 : moisEncode;
        int jour = Integer.parseInt(n.substring(8, 10));
        char jumeau = n.charAt(10);
        int controle = Character.getNumericValue(n.charAt(11));

        if (mois < 1 || mois > 12 || jour < 1 || jour > 31) {
            return false;
        }

        String nom = n.substring(0, 4);
        char sexe = feminin ? 'F' : 'M';

        return controle == dernierChiffre(somme(nom, 1900 + anneeCourte, sexe, mois, jour, jumeau))
                || controle == dernierChiffre(somme(nom, 1800 + anneeCourte, sexe, mois, jour, jumeau));
    }

    private static int somme(String nom, int annee, char sexe, int mois, int jour, char jumeau) {
        String anneeTexte = String.valueOf(annee);
        String moisTexte = "%02d".formatted(mois);
        String jourTexte = "%02d".formatted(jour);

        int total = 0;
        total += pondere(nom.charAt(0), 1);
        total += pondere(nom.charAt(1), 3);
        total += pondere(nom.charAt(2), 7);
        total += pondere(nom.charAt(3), 9);
        total += pondere(anneeTexte.charAt(0), 1);
        total += pondere(anneeTexte.charAt(1), 7);
        total += pondere(anneeTexte.charAt(2), 1);
        total += pondere(anneeTexte.charAt(3), 3);
        total += pondere(sexe, 4);
        total += pondere(moisTexte.charAt(0), 5);
        total += pondere(moisTexte.charAt(1), 7);
        total += pondere(jourTexte.charAt(0), 6);
        total += pondere(jourTexte.charAt(1), 9);
        total += pondere(jumeau, 1);
        return total;
    }

    private static int pondere(char caractere, int poids) {
        return CODES.getOrDefault(caractere, 0) * poids;
    }

    private static int dernierChiffre(int valeur) {
        return Math.abs(valeur) % 10;
    }

    /** Sexe encodé dans le NAM. */
    public boolean estFeminin() {
        return Integer.parseInt(valeur.substring(6, 8)) > 50;
    }

    /** Présentation lisible {@code ABCD-1234-5678}, reprise du {@code NamPipe} du socle existant. */
    public String formate() {
        return valeur.substring(0, 4) + "-" + valeur.substring(4, 8) + "-" + valeur.substring(8);
    }

    @Override
    public String toString() {
        return formate();
    }
}
