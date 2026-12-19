package ca.vinaitsolution.telesoin.infrastructure.donnees;

import static org.assertj.core.api.Assertions.assertThat;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.util.List;

/**
 * Étapes de « Lignes CSV du paquet de données » (FONC-T07, CE-01 à CE-06).
 *
 * <p>Les valeurs sont écrites en tableau JSON dans la fonctionnalité : c'est la seule notation lisible
 * qui distingue une valeur absente ({@code null}) d'une chaîne vide ({@code ""}).
 */
public class EtapesDesLignesCsvDuPaquet {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    private List<String> valeurs;
    private String ligne;

    @Etantdonné("une ligne de valeurs {}")
    public void valeurs(String tableau) throws Exception {
        valeurs = JSON.readValue(tableau, new TypeReference<List<String>>() { });
    }

    @Quand("la ligne est rédigée pour le paquet")
    public void rediger() {
        ligne = RedactionCsv.ligne(valeurs);
    }

    @Alors("la ligne écrite est {} suivie d'une fin de ligne CRLF")
    public void ligneEcrite(String attendue) {
        assertThat(ligne).isEqualTo(attendue + "\r\n");
    }

    @Alors("la ligne écrite encadre le champ et conserve le saut de ligne")
    public void sautConserve() {
        assertThat(ligne).isEqualTo("\"ligne 1\nligne 2\"\r\n");
    }
}
