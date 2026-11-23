package ca.vinaitsolution.telesoin.domain.interfacage;

/**
 * Les délimiteurs d'un message HL7 v2, que MSH-1 et MSH-2 déclarent : champ, composant, répétition, échappement et
 * sous-composant. Le plus souvent {@code |^~\&}, mais l'émetteur les choisit, et le récepteur les lit.
 */
public record Delimiteurs(char champ, char composant, char repetition, char echappement, char sousComposant) {

    /** Les délimiteurs recommandés par la norme, ceux que Télésoin emploie pour ses accusés. */
    public static final Delimiteurs NORMAUX = new Delimiteurs('|', '^', '~', '\\', '&');

    /** MSH-2 tel qu'il s'écrit avec ces délimiteurs. */
    public String encodage() {
        return "" + composant + repetition + echappement + sousComposant;
    }

    /** Le texte sans ses séquences d'échappement normalisées (\F\, \S\, \T\, \R\, \E\, \.br\). */
    public String dechapper(String texte) {
        if (texte.indexOf(echappement) < 0) {
            return texte;
        }
        String e = String.valueOf(echappement);
        return texte.replace(e + "F" + e, String.valueOf(champ)).replace(e + "S" + e, String.valueOf(composant))
                .replace(e + "T" + e, String.valueOf(sousComposant)).replace(e + "R" + e, String.valueOf(repetition))
                .replace(e + ".br" + e, "\n").replace(e + "E" + e, e);
    }

    /** Le texte échappé pour tenir dans un champ, sans retour de ligne (qui séparerait les segments). */
    public String echapper(String texte) {
        String e = String.valueOf(echappement);
        return texte.replace(e, e + "E" + e).replace(String.valueOf(champ), e + "F" + e)
                .replace(String.valueOf(composant), e + "S" + e).replace(String.valueOf(sousComposant), e + "T" + e)
                .replace(String.valueOf(repetition), e + "R" + e).replace("\r", " ").replace("\n", e + ".br" + e);
    }
}
