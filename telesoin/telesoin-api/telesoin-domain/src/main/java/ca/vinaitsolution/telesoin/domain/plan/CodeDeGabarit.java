package ca.vinaitsolution.telesoin.domain.plan;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.regex.Pattern;

/**
 * Le code d'un gabarit, d'une section ou d'un champ (ADR-0142) : stable, cité par les plans et les fichiers
 * d'import, il tient en minuscules, chiffres et traits d'union.
 */
final class CodeDeGabarit {

    private static final Pattern CODE = Pattern.compile("[a-z0-9][a-z0-9-]{0,63}");

    private CodeDeGabarit() {
    }

    static String exiger(String code) {
        if (code == null || !CODE.matcher(code).matches()) {
            throw new RegleMetierViolee("refus.domaine.plan.code-gabarit-minuscules-chiffres-traits",
                    "Le code « {{code}} » ne convient pas : 1 à 64 minuscules, chiffres ou traits d'union.",
                    ParametreDeRefus.texte("code", code));
        }
        return code;
    }
}
