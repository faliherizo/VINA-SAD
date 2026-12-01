package ca.vinaitsolution.telesoin.domain.sante;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Locale;

/**
 * Code clinique d'un problème de santé, dans sa terminologie.
 *
 * <p>Les deux composantes vont ensemble ou pas du tout : un code sans terminologie ne se résout pas —
 * « J44 » désigne une bronchopneumopathie en CIM-10 et rien du tout ailleurs.
 */
public record Codification(SystemeDeCodage systeme, String code) {

    private static final int LONGUEUR_MAXIMALE = 32;

    public Codification {
        if (systeme == null || code == null || code.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.sante.code-clinique-porte-toujours-terminologie-seul-resout",
                    "Un code clinique porte toujours sa terminologie : « {{code}} » seul ne se résout pas.",
                    ParametreDeRefus.texte("code", String.valueOf(code == null ? "" : code)));
        }
        code = code.strip().toUpperCase(Locale.ROOT);
        if (code.length() > LONGUEUR_MAXIMALE) {
            throw new RegleMetierViolee("refus.domaine.sante.code-clinique-depasse-caracteres",
                    "Un code clinique ne dépasse pas {{longueurMaximale}} caractères.",
                    ParametreDeRefus.texte("longueurMaximale", String.valueOf(LONGUEUR_MAXIMALE)));
        }
    }

    /** Clé de comparaison servant à écarter les doublons — terminologie comprise. */
    public String cle() {
        return systeme.name() + ":" + code;
    }

    @Override
    public String toString() {
        return "%s %s".formatted(systeme.libelle(), code);
    }
}
