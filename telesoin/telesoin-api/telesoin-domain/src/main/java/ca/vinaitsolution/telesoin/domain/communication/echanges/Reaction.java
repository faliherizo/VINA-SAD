package ca.vinaitsolution.telesoin.domain.communication.echanges;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * Les réactions à un message : un ensemble fermé (ADR-0182, repris du module d'Urgences-Santé).
 *
 * <p>Fermé, parce qu'une réaction libre deviendrait un second canal de messages, que le journal ne consignerait pas
 * comme tel. L'interface les nomme en mots, jamais par leur seule icône.
 */
public enum Reaction {
    POUCE("pouce"),
    FAIT("fait"),
    MERCI("merci"),
    REGARDE("regarde");

    private final String code;

    Reaction(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    /** La réaction d'un code reçu; un code inconnu est refusé en nommant ceux qui existent. */
    public static Reaction de(String code) {
        return Arrays.stream(values()).filter(reaction -> reaction.code.equals(code)).findFirst()
                .orElseThrow(() -> new RegleMetierViolee("refus.domaine.communication.echanges.reaction-inconnue",
                        "Réaction inconnue : choisissez parmi {{reactions}}.",
                        ParametreDeRefus.texte("reactions",
                                Arrays.stream(values()).map(Reaction::code).collect(Collectors.joining(", ")))));
    }
}
