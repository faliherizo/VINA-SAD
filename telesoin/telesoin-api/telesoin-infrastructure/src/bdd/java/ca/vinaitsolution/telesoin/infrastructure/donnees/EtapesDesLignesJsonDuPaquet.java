package ca.vinaitsolution.telesoin.infrastructure.donnees;

import static org.assertj.core.api.Assertions.assertThat;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/**
 * Étapes de « Lignes JSON Lines du paquet de données » (lot TI 16, CE-01 à CE-06).
 *
 * <p>Chaque valeur est donnée avec le type que le pilote JDBC rend pour sa colonne : c'est ce type que
 * la rédaction doit préserver.
 */
public class EtapesDesLignesJsonDuPaquet {

    private final List<String> colonnes = new ArrayList<>();
    private final List<Object> valeurs = new ArrayList<>();
    private String ligne;

    @Etantdonné("l'enregistrement lu en base :")
    public void enregistrement(DataTable table) {
        for (Map<String, String> colonne : table.asMaps()) {
            colonnes.add(colonne.get("colonne"));
            String valeur = colonne.get("valeur") == null ? "" : colonne.get("valeur");
            valeurs.add(switch (colonne.get("type")) {
                case "absent" -> null;
                case "booléen" -> "vrai".equals(valeur);
                case "entier" -> Integer.valueOf(valeur);
                case "décimal" -> new BigDecimal(valeur);
                case "date" -> Date.valueOf(LocalDate.parse(valeur));
                case "horodatage" -> Timestamp.valueOf(LocalDateTime.parse(valeur));
                case "octets" -> HexFormat.of().parseHex(valeur.replace(" ", ""));
                default -> valeur;
            });
        }
    }

    @Etantdonné("un texte de deux lignes dans la colonne {string}")
    public void texteDeDeuxLignes(String colonne) {
        colonnes.add(colonne);
        valeurs.add("ligne 1\nligne 2");
    }

    @Quand("l'enregistrement est rédigé en JSON Lines")
    public void rediger() {
        ligne = RedactionJsonLignes.ligne(colonnes, valeurs);
    }

    @Alors("la ligne JSON écrite est {}")
    public void ligneEcrite(String attendue) {
        assertThat(ligne).isEqualTo(attendue + "\n");
    }

    @Alors("la ligne JSON ne contient qu'un saut de ligne, le dernier")
    public void unSeulSaut() {
        assertThat(ligne.indexOf('\n')).isEqualTo(ligne.length() - 1);
    }
}
