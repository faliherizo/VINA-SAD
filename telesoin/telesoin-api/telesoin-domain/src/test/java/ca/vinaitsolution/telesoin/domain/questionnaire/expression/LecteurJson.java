package ca.vinaitsolution.telesoin.domain.questionnaire.expression;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lecteur JSON minimal, réservé aux cas partagés : le domaine ne dépend d'aucune bibliothèque, pas
 * même en test, et le fichier ne contient que des objets, des tableaux, des chaînes, des entiers et
 * des booléens.
 */
final class LecteurJson {

    private final String texte;
    private int curseur;

    private LecteurJson(String texte) {
        this.texte = texte;
    }

    static Object lire(String texte) {
        LecteurJson lecteur = new LecteurJson(texte);
        Object valeur = lecteur.valeur();
        lecteur.espaces();
        if (lecteur.curseur != texte.length()) {
            throw new IllegalArgumentException("JSON : contenu après la valeur, position " + lecteur.curseur);
        }
        return valeur;
    }

    private Object valeur() {
        espaces();
        char courant = texte.charAt(curseur);
        if (courant == '{') {
            return objet();
        }
        if (courant == '[') {
            return tableau();
        }
        if (courant == '"') {
            return chaine();
        }
        if (texte.startsWith("true", curseur)) {
            curseur += 4;
            return Boolean.TRUE;
        }
        if (texte.startsWith("false", curseur)) {
            curseur += 5;
            return Boolean.FALSE;
        }
        int debut = curseur;
        while (curseur < texte.length() && "-0123456789".indexOf(texte.charAt(curseur)) >= 0) {
            curseur++;
        }
        return Integer.parseInt(texte.substring(debut, curseur));
    }

    private Map<String, Object> objet() {
        Map<String, Object> objet = new LinkedHashMap<>();
        curseur++;
        espaces();
        if (texte.charAt(curseur) == '}') {
            curseur++;
            return objet;
        }
        do {
            espaces();
            String cle = chaine();
            espaces();
            attendre(':');
            objet.put(cle, valeur());
            espaces();
        } while (texte.charAt(curseur++) == ',');
        return objet;
    }

    private List<Object> tableau() {
        List<Object> tableau = new ArrayList<>();
        curseur++;
        espaces();
        if (texte.charAt(curseur) == ']') {
            curseur++;
            return tableau;
        }
        do {
            tableau.add(valeur());
            espaces();
        } while (texte.charAt(curseur++) == ',');
        return tableau;
    }

    private String chaine() {
        attendre('"');
        StringBuilder resultat = new StringBuilder();
        while (texte.charAt(curseur) != '"') {
            char courant = texte.charAt(curseur++);
            if (courant != '\\') {
                resultat.append(courant);
                continue;
            }
            char echappe = texte.charAt(curseur++);
            switch (echappe) {
                case 'n' -> resultat.append('\n');
                case 't' -> resultat.append('\t');
                case 'r' -> resultat.append('\r');
                case 'u' -> {
                    resultat.append((char) Integer.parseInt(texte.substring(curseur, curseur + 4), 16));
                    curseur += 4;
                }
                default -> resultat.append(echappe);
            }
        }
        curseur++;
        return resultat.toString();
    }

    private void attendre(char attendu) {
        if (texte.charAt(curseur) != attendu) {
            throw new IllegalArgumentException("JSON : « " + attendu + " » attendu, position " + curseur);
        }
        curseur++;
    }

    private void espaces() {
        while (curseur < texte.length() && Character.isWhitespace(texte.charAt(curseur))) {
            curseur++;
        }
    }
}
