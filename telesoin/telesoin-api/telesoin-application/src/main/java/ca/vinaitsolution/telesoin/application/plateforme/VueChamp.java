package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.SchemaDeConfiguration;
import java.util.List;

/**
 * Un champ de configuration, tel que l'interface en génère le formulaire (DYN-SA-05).
 *
 * <p>Le type est rendu sous son nom JSON Schema — {@code integer}, {@code boolean}, {@code string} —
 * avec {@code choix} pour une énumération : un client générique sait le lire sans connaître le
 * domaine.
 */
public record VueChamp(String cle, String type, boolean obligatoire, String defaut, Long minimum,
                       Long maximum, List<String> choix) {

    static VueChamp depuis(ChampDeConfiguration champ) {
        String type = switch (champ.type()) {
            case ENTIER -> "integer";
            case BOOLEEN -> "boolean";
            case TEXTE, CHOIX, FUSEAU -> "string";
        };
        return new VueChamp(champ.cle(), type, champ.obligatoire(), champ.defaut(), champ.minimum(),
                champ.maximum(), champ.choix());
    }

    public static List<VueChamp> de(SchemaDeConfiguration schema) {
        return schema.champs().stream().map(VueChamp::depuis).toList();
    }
}
