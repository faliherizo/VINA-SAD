package ca.vinaitsolution.telesoin.domain.organisation;

/**
 * Valeur d'un paramètre en un lieu et un jour, avec sa provenance (ADR-0024).
 *
 * <p>La provenance n'est pas un détail d'affichage : « 25 » ne dit pas si quelqu'un l'a décidé pour
 * ce CLSC ou si c'est la valeur de tout l'établissement. Sans elle, l'administration ne saurait pas
 * ce que changerait une modification au niveau de l'établissement.
 *
 * @param niveau     {@code UNITE}, {@code TERRITOIRE}, {@code ETABLISSEMENT} ou {@code DEFAUT}
 * @param codeSource code du territoire ou de l'unité qui fixe la valeur, vide aux deux autres niveaux
 */
public record ValeurResolue(String cle, String valeur, String niveau, String codeSource) {

    public static final String ETABLISSEMENT = "ETABLISSEMENT";
    public static final String DEFAUT = "DEFAUT";

    static ValeurResolue de(CibleDeSurcharge cible, String cle, String valeur) {
        return new ValeurResolue(cle, valeur, cible.niveau(), cible.code());
    }
}
