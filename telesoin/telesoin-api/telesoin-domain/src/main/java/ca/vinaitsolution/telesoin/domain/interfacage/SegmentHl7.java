package ca.vinaitsolution.telesoin.domain.interfacage;

import java.util.Arrays;
import java.util.List;

/**
 * Un segment HL7 v2 (ER7) : son nom et ses champs, numérotés comme la norme les numérote. Pour MSH, le champ 1 est le
 * séparateur lui-même et le champ 2 les caractères d'encodage; pour les autres segments, le champ n suit le n-ième
 * séparateur. Un champ absent se lit vide : HL7 v2 ne distingue pas l'absent du vide, sauf la valeur nulle {@code ""}.
 */
public record SegmentHl7(String nom, List<String> champs, Delimiteurs delimiteurs) {

    public SegmentHl7 {
        champs = List.copyOf(champs);
    }

    /** Le champ brut, échappements compris; vide s'il n'existe pas. */
    public String brut(int numero) {
        int rang = "MSH".equals(nom) ? numero - 1 : numero;
        if ("MSH".equals(nom) && numero == 1) {
            return String.valueOf(delimiteurs.champ());
        }
        return rang >= 1 && rang < champs.size() ? champs.get(rang) : "";
    }

    /** Le premier composant de la première répétition du champ, déséchappé. */
    public String champ(int numero) {
        return composant(numero, 1);
    }

    /** Le composant (à partir de 1) de la première répétition du champ, déséchappé. */
    public String composant(int numero, int composant) {
        List<String> repetitions = repetitions(numero);
        return repetitions.isEmpty() ? "" : composantDe(repetitions.getFirst(), composant);
    }

    /** Les répétitions du champ, brutes; aucune si le champ est vide. */
    public List<String> repetitions(int numero) {
        String brut = brut(numero);
        if (brut.isEmpty()) {
            return List.of();
        }
        return Arrays.asList(brut.split(java.util.regex.Pattern.quote(String.valueOf(delimiteurs.repetition())), -1));
    }

    /** Le composant (à partir de 1) d'une répétition, déséchappé; vide s'il n'existe pas. */
    public String composantDe(String repetition, int composant) {
        String[] composants = repetition.split(java.util.regex.Pattern.quote(String.valueOf(delimiteurs.composant())),
                -1);
        if (composant < 1 || composant > composants.length) {
            return "";
        }
        String premier = composants[composant - 1];
        int sous = premier.indexOf(delimiteurs.sousComposant());
        return delimiteurs.dechapper(sous < 0 ? premier : premier.substring(0, sous));
    }
}
