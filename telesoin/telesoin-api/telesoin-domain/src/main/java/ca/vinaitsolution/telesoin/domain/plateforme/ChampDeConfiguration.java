package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Un champ du schéma de configuration qu'un module déclare (DYN-SA-05).
 *
 * <p>Les valeurs sont conservées sous une forme canonique textuelle — « 30 », « true », « local » :
 * c'est ce qui permet de les persister sans dépendre d'un type de colonne propre à une base, et de
 * comparer deux configurations sans ambiguïté.
 *
 * @param defaut valeur appliquée quand l'établissement n'en fixe pas; obligatoire pour un champ
 *               obligatoire, sinon un établissement nouvellement activé serait invalide
 */
public record ChampDeConfiguration(String cle, TypeDeChamp type, boolean obligatoire, String defaut,
                                   Long minimum, Long maximum, List<String> choix) {

    private static final Pattern CLE = Pattern.compile("[a-z][a-zA-Z0-9]{0,62}");
    private static final int LONGUEUR_TEXTE = 500;

    public ChampDeConfiguration {
        if (cle == null || !CLE.matcher(cle).matches()) {
            throw new ConfigurationInvalide("refus.domaine.plateforme.cle-champ-invalide",
                    "Clé de champ invalide : « {{cle}} ».",
                    ParametreDeRefus.texte("cle", String.valueOf(cle)));
        }
        if (type == null) {
            throw new ConfigurationInvalide("refus.domaine.plateforme.champ-declare-type",
                    "Le champ « {{cle}} » déclare son type.",
                    ParametreDeRefus.texte("cle", String.valueOf(cle)));
        }
        choix = choix == null ? List.of() : List.copyOf(choix);
        if (type == TypeDeChamp.CHOIX && choix.isEmpty()) {
            throw new ConfigurationInvalide("refus.domaine.plateforme.champ-declare-choix",
                    "Le champ « {{cle}} » déclare ses choix.",
                    ParametreDeRefus.texte("cle", String.valueOf(cle)));
        }
        if (minimum != null && maximum != null && minimum > maximum) {
            throw new ConfigurationInvalide("refus.domaine.plateforme.bornes-inversees",
                    "Bornes inversées pour « {{cle}} ».",
                    ParametreDeRefus.texte("cle", String.valueOf(cle)));
        }
        if (obligatoire && defaut == null) {
            throw new ConfigurationInvalide("refus.domaine.plateforme.champ-obligatoire-declare-valeur-defaut",
                    "Le champ obligatoire « {{cle}} » déclare une valeur par défaut.",
                    ParametreDeRefus.texte("cle", String.valueOf(cle)));
        }
        if (defaut != null) {
            defaut = canoniser(cle, type, minimum, maximum, choix, defaut);
        }
    }

    public static ChampDeConfiguration entier(String cle, long minimum, long maximum, long defaut) {
        return new ChampDeConfiguration(cle, TypeDeChamp.ENTIER, true, Long.toString(defaut), minimum,
                maximum, List.of());
    }

    public static ChampDeConfiguration booleen(String cle, boolean defaut) {
        return new ChampDeConfiguration(cle, TypeDeChamp.BOOLEEN, true, Boolean.toString(defaut), null,
                null, List.of());
    }

    public static ChampDeConfiguration choix(String cle, String defaut, String... choix) {
        return new ChampDeConfiguration(cle, TypeDeChamp.CHOIX, true, defaut, null, null, List.of(choix));
    }

    public static ChampDeConfiguration fuseau(String cle, String defaut) {
        return new ChampDeConfiguration(cle, TypeDeChamp.FUSEAU, true, defaut, null, null, List.of());
    }

    public static ChampDeConfiguration texteFacultatif(String cle) {
        return new ChampDeConfiguration(cle, TypeDeChamp.TEXTE, false, null, null, null, List.of());
    }

    /** Valeur canonique, ou refus expliqué. */
    public String valider(String brute) {
        return canoniser(cle, type, minimum, maximum, choix, brute);
    }

    private static String canoniser(String cle, TypeDeChamp type, Long minimum, Long maximum,
                                    List<String> choix, String brute) {
        if (brute == null || brute.isBlank()) {
            throw new ConfigurationInvalide("refus.domaine.plateforme.vide",
                    "« {{cle}} » est vide.",
                    ParametreDeRefus.texte("cle", String.valueOf(cle)));
        }
        String valeur = brute.strip();
        return switch (type) {
            case ENTIER -> entierBorne(cle, minimum, maximum, valeur);
            case BOOLEEN -> booleen(cle, valeur);
            case CHOIX -> parmi(cle, choix, valeur);
            case TEXTE -> texte(cle, valeur);
            case FUSEAU -> fuseauDeRegion(cle, valeur);
        };
    }

    private static String entierBorne(String cle, Long minimum, Long maximum, String valeur) {
        long nombre;
        try {
            nombre = Long.parseLong(valeur);
        } catch (NumberFormatException e) {
            throw new ConfigurationInvalide("refus.domaine.plateforme.attend-nombre-entier-non",
                    "« {{cle}} » attend un nombre entier, non « {{valeur}} ».",
                    ParametreDeRefus.texte("cle", String.valueOf(cle)),
                    ParametreDeRefus.texte("valeur", String.valueOf(valeur)));
        }
        if ((minimum != null && nombre < minimum) || (maximum != null && nombre > maximum)) {
            throw new ConfigurationInvalide("refus.domaine.plateforme.compris-entre",
                    "« {{cle}} » doit être compris entre {{minimum}} et {{maximum}}.",
                    ParametreDeRefus.texte("cle", String.valueOf(cle)),
                    ParametreDeRefus.nombre("minimum", minimum == null ? Long.MIN_VALUE : minimum),
                    ParametreDeRefus.nombre("maximum", maximum == null ? Long.MAX_VALUE : maximum));
        }
        return Long.toString(nombre);
    }

    private static String booleen(String cle, String valeur) {
        String minuscule = valeur.toLowerCase(Locale.ROOT);
        if (!minuscule.equals("true") && !minuscule.equals("false")) {
            throw new ConfigurationInvalide("refus.domaine.plateforme.attend-vrai-faux",
                    "« {{cle}} » attend vrai ou faux.",
                    ParametreDeRefus.texte("cle", String.valueOf(cle)));
        }
        return minuscule;
    }

    private static String parmi(String cle, List<String> choix, String valeur) {
        if (!choix.contains(valeur)) {
            throw new ConfigurationInvalide("refus.domaine.plateforme.attend-valeurs",
                    "« {{cle}} » attend l'une des valeurs {{choix}}.",
                    ParametreDeRefus.texte("cle", String.valueOf(cle)),
                    ParametreDeRefus.texte("choix", String.valueOf(choix)));
        }
        return valeur;
    }

    /**
     * Un fuseau de région, jamais un décalage fixe : « -05:00 » ignorerait le passage à l'heure
     * avancée, et les dates d'effet basculeraient d'une heure la moitié de l'année.
     */
    private static String fuseauDeRegion(String cle, String valeur) {
        ZoneId zone;
        try {
            zone = ZoneId.of(valeur);
        } catch (DateTimeException e) {
            zone = null;
        }
        if (zone == null || !zone.getId().contains("/")) {
            throw new ConfigurationInvalide("refus.domaine.plateforme.attend-fuseau-horaire-region-exemple-america-toronto",
                    "« {{cle}} » attend un fuseau horaire de région, par exemple America/Toronto, non « "
                    + "{{valeur}} ».",
                    ParametreDeRefus.texte("cle", String.valueOf(cle)),
                    ParametreDeRefus.texte("valeur", String.valueOf(valeur)));
        }
        return zone.getId();
    }

    private static String texte(String cle, String valeur) {
        if (valeur.length() > LONGUEUR_TEXTE) {
            throw new ConfigurationInvalide("refus.domaine.plateforme.depasse-caracteres",
                    "« {{cle}} » dépasse {{longueurTexte}} caractères.",
                    ParametreDeRefus.texte("cle", String.valueOf(cle)),
                    ParametreDeRefus.nombre("longueurTexte", LONGUEUR_TEXTE));
        }
        return valeur;
    }
}
