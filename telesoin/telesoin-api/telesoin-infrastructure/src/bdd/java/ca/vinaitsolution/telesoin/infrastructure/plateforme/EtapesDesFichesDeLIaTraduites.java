package ca.vinaitsolution.telesoin.infrastructure.plateforme;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Quand;
import java.util.Optional;

/** Étapes de « Fiches des systèmes d'IA dans la langue choisie » (US-488, CE-01 à CE-03). */
public class EtapesDesFichesDeLIaTraduites {

    private final TraductionParRessources traduction = new TraductionParRessources();
    private Optional<String> lu;

    @Quand("on lit {string} en {string}")
    public void lire(String cle, String langue) {
        lu = traduction.traduire(cle, new LangueDeLibelle(langue));
    }

    @Alors("on lit {string}")
    public void onLit(String texte) {
        assertThat(lu).contains(texte);
    }

    @Alors("rien n'est rédigé dans cette langue")
    public void rien() {
        assertThat(lu).isEmpty();
    }
}
