package ca.vinaitsolution.telesoin.domain.libelle;

import java.util.SortedSet;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Les paramètres d'interpolation d'un libellé, écrits {@code {{nom}}} : l'interface y substitue une
 * valeur à l'affichage (critère 1.2, ADR-0087). Une surcharge qui en perdrait un afficherait un
 * libellé tronqué; une surcharge qui en inventerait un afficherait des accolades.
 */
public final class ParametresDInterpolation {

    private static final Pattern PARAMETRE = Pattern.compile("\\{\\{\\s*([A-Za-z]\\w*)\\s*}}");

    private ParametresDInterpolation() {
    }

    /** Les noms des paramètres du texte, triés, sans doublon. */
    public static SortedSet<String> de(String texte) {
        SortedSet<String> noms = new TreeSet<>();
        Matcher trouve = PARAMETRE.matcher(texte);
        while (trouve.find()) {
            noms.add(trouve.group(1));
        }
        return noms;
    }
}
