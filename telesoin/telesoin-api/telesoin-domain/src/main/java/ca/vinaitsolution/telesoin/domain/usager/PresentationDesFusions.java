package ca.vinaitsolution.telesoin.domain.usager;

import java.util.Arrays;
import java.util.List;

/**
 * Ce que l'on montre à qui ouvre un dossier fusionné (critère 19.7, US-637, ADR-0243) : l'établissement le choisit par
 * paramètre (DYN-05). Une fusion logique n'efface ni ne déplace rien (ADR-0065) : le dossier versé demeure, et la
 * présentation dit seulement comment on y arrive.
 */
public enum PresentationDesFusions {

    /** Le dossier versé mène au dossier conservé, avec un avis de la fusion : le défaut. */
    REDIRECTION("redirection"),
    /** Le dossier conservé montre aussi le contenu des dossiers versés, chacun étiqueté de sa source. */
    VUE_REGROUPEE("vue-regroupee");

    private final String code;

    PresentationDesFusions(String code) {
        this.code = code;
    }

    /** Le code du paramètre de l'établissement. */
    public String code() {
        return code;
    }

    /** Les codes, dans l'ordre où l'écran des paramètres les propose. */
    public static List<String> codes() {
        return Arrays.stream(values()).map(PresentationDesFusions::code).toList();
    }

    /** La présentation que nomme ce code. */
    public static PresentationDesFusions deCode(String code) {
        return Arrays.stream(values()).filter(presentation -> presentation.code.equals(code)).findFirst()
                .orElseThrow(() -> new PresentationDesFusionsInconnue(code));
    }
}
