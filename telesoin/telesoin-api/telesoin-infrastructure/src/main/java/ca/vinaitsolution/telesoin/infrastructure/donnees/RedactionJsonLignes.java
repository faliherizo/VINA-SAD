package ca.vinaitsolution.telesoin.infrastructure.donnees;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.StreamWriteFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.List;

/**
 * Lignes JSON Lines des fichiers du paquet (Devis 22.2, ADR-0038) : un objet JSON par
 * enregistrement, une ligne par objet, terminée par un saut de ligne (LF), en UTF-8.
 *
 * <p>Pourquoi un second format à côté du CSV : le CSV ne connaît que du texte — un nombre, un booléen
 * et une absence s'y lisent selon des conventions. Ici, les types survivent : les entiers et décimaux
 * sont des nombres JSON, les booléens des booléens, l'absence un {@code null}; une chaîne vide reste
 * {@code ""}. Ce que JSON ne type pas s'écrit comme dans le CSV : dates et horodatages en ISO 8601
 * (UTC, sans fuseau, comme ils sont stockés), binaires en Base64, identifiants en texte.
 *
 * <p>Les clés suivent l'ordre des colonnes du dictionnaire; chaque objet porte toutes les colonnes
 * exportées de sa table, absentes comprises, pour qu'un relecteur n'ait pas à deviner l'absence.
 */
final class RedactionJsonLignes {

    static final String FIN_DE_LIGNE = "\n";

    /* Un décimal s'écrit sans exposant, comme dans le CSV : 1000, jamais 1E+3. */
    private static final ObjectMapper JSON = JsonMapper.builder()
            .enable(StreamWriteFeature.WRITE_BIGDECIMAL_AS_PLAIN).build();
    private static final JsonNodeFactory NOEUDS = JsonNodeFactory.withExactBigDecimals(true);

    private RedactionJsonLignes() {
    }

    /** Une ligne : l'objet des valeurs, dans l'ordre des colonnes, suivi d'un saut de ligne. */
    static String ligne(List<String> colonnes, List<Object> valeurs) {
        ObjectNode objet = NOEUDS.objectNode();
        for (int rang = 0; rang < colonnes.size(); rang++) {
            ajouter(objet, colonnes.get(rang), valeurs.get(rang));
        }
        return texte(objet) + FIN_DE_LIGNE;
    }

    private static void ajouter(ObjectNode objet, String colonne, Object valeur) {
        switch (valeur) {
            case null -> objet.putNull(colonne);
            case Boolean booleen -> objet.put(colonne, booleen);
            case Short entier -> objet.put(colonne, entier);
            case Integer entier -> objet.put(colonne, entier);
            case Long entier -> objet.put(colonne, entier);
            case BigInteger entier -> objet.put(colonne, entier);
            case BigDecimal decimal -> objet.put(colonne, decimal);
            case Float reel -> objet.put(colonne, reel);
            case Double reel -> objet.put(colonne, reel);
            default -> objet.put(colonne, RedactionCsv.texte(valeur));
        }
    }

    /* Visible des essais : le rattrapage imposé par Jackson y devient atteignable. */
    static String texte(Object contenu) {
        try {
            return JSON.writeValueAsString(contenu);
        } catch (JsonProcessingException echec) {
            throw new IllegalStateException("Ligne JSON impossible à écrire.", echec);
        }
    }
}
