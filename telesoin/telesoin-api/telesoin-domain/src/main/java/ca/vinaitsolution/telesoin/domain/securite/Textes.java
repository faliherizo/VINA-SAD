package ca.vinaitsolution.telesoin.domain.securite;

/**
 * Règles communes aux textes du registre : un texte exigé n'est jamais blanc, et aucun n'est tronqué —
 * une circonstance coupée à 4000 caractères ne dit plus la même chose; mieux vaut refuser et la faire
 * résumer, la pièce complète étant consignée comme preuve.
 */
final class Textes {

    static final int LONGUEUR_MAXIMALE = 4000;

    private Textes() {
    }

    static String exiger(String valeur, String quoi) {
        if (valeur == null || valeur.isBlank()) {
            throw new EvenementDeSecuriteInvalide("Renseignement manquant : " + quoi + ".");
        }
        return borner(valeur.strip(), quoi);
    }

    /** Un texte facultatif blanc est absent : {@code null}, non une chaîne vide qui passerait pour une réponse. */
    static String facultatif(String valeur, String quoi) {
        return valeur == null || valeur.isBlank() ? null : borner(valeur.strip(), quoi);
    }

    private static String borner(String texte, String quoi) {
        if (texte.length() > LONGUEUR_MAXIMALE) {
            throw new EvenementDeSecuriteInvalide(
                    "%s : plus de %d caractères. Résumez, et consignez la pièce complète comme preuve."
                            .formatted(quoi, LONGUEUR_MAXIMALE));
        }
        return texte;
    }
}
