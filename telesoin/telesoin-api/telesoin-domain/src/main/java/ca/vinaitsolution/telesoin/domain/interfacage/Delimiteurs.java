package ca.vinaitsolution.telesoin.domain.interfacage;

import java.util.Optional;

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

    /**
     * Le texte sans ses séquences d'échappement normalisées (\F\, \S\, \T\, \R\, \E\, \.br\), lu en un seul passage de
     * gauche à droite : un caractère rendu par une séquence n'est jamais relu, si bien que {@code \E\F\E\} redonne le
     * texte littéral {@code \F\}. Un caractère d'échappement qui n'ouvre pas une séquence connue (\H\, \X0D\, ou
     * sans fermeture) est gardé tel quel, et la lecture reprend juste après lui.
     */
    public String dechapper(String texte) {
        if (texte.indexOf(echappement) < 0) {
            return texte;
        }
        StringBuilder lu = new StringBuilder(texte.length());
        int position = 0;
        while (position < texte.length()) {
            int ouverture = texte.indexOf(echappement, position);
            if (ouverture < 0) {
                return lu.append(texte, position, texte.length()).toString();
            }
            lu.append(texte, position, ouverture);
            int fermeture = texte.indexOf(echappement, ouverture + 1);
            Optional<String> rendu = fermeture < 0 ? Optional.empty()
                    : sequence(texte.substring(ouverture + 1, fermeture));
            lu.append(rendu.orElse(String.valueOf(echappement)));
            position = rendu.isPresent() ? fermeture + 1 : ouverture + 1;
        }
        return lu.toString();
    }

    private Optional<String> sequence(String nom) {
        return Optional.ofNullable(switch (nom) {
            case "F" -> String.valueOf(champ);
            case "S" -> String.valueOf(composant);
            case "T" -> String.valueOf(sousComposant);
            case "R" -> String.valueOf(repetition);
            case "E" -> String.valueOf(echappement);
            case ".br" -> "\n";
            default -> null;
        });
    }

    /** Le texte échappé pour tenir dans un champ, sans retour de ligne (qui séparerait les segments). */
    public String echapper(String texte) {
        String e = String.valueOf(echappement);
        return texte.replace(e, e + "E" + e).replace(String.valueOf(champ), e + "F" + e)
                .replace(String.valueOf(composant), e + "S" + e).replace(String.valueOf(sousComposant), e + "T" + e)
                .replace(String.valueOf(repetition), e + "R" + e).replace("\r", " ").replace("\n", e + ".br" + e);
    }
}
