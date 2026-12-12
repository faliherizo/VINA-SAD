package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.SchemaDeConfiguration;
import java.util.List;
import java.util.function.Function;

/**
 * Un champ de configuration, tel que l'interface en génère le formulaire (DYN-SA-05).
 *
 * <p>Le type est rendu sous son nom JSON Schema — {@code integer}, {@code boolean}, {@code string} —
 * avec {@code choix} pour une énumération : un client générique sait le lire sans connaître le
 * domaine.
 */
public record VueChamp(String cle, String type, boolean obligatoire, String defaut, Long minimum,
                       Long maximum, List<String> choix, String libelle) {

    static VueChamp depuis(ChampDeConfiguration champ, Function<String, String> libelle) {
        String type = switch (champ.type()) {
            case ENTIER -> "integer";
            case BOOLEEN -> "boolean";
            case TEXTE, CHOIX, FUSEAU -> "string";
        };
        return new VueChamp(champ.cle(), type, champ.obligatoire(), champ.defaut(), champ.minimum(),
                champ.maximum(), champ.choix(), libelle.apply(champ.cle()));
    }

    /** Le même champ, réduit aux choix que la plateforme offre (US-636, ADR-0242). */
    public VueChamp offrant(List<String> offerts) {
        return new VueChamp(cle, type, obligatoire, defaut, minimum, maximum, List.copyOf(offerts), libelle);
    }

    /** Les champs du schéma, chacun nommé par sa clé. */
    public static List<VueChamp> de(SchemaDeConfiguration schema) {
        return de(schema, Function.identity());
    }

    /** Les champs du schéma, chacun nommé par ce que la fonction donne à sa clé — un libellé lisible. */
    public static List<VueChamp> de(SchemaDeConfiguration schema, Function<String, String> libelle) {
        return schema.champs().stream().map(champ -> depuis(champ, libelle)).toList();
    }
}
