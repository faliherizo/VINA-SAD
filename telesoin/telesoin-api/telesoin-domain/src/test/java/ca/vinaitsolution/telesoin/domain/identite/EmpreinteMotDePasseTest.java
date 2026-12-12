package ca.vinaitsolution.telesoin.domain.identite;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** US-648 — l'épreuve à vide d'un mot de passe : le même travail qu'une empreinte réelle, sans compte. */
@DisplayName("Empreinte de mot de passe : épreuve à vide (US-648)")
class EmpreinteMotDePasseTest {

    @Test
    @DisplayName("calcule une empreinte du mot de passe saisi, ou de la chaîne vide s'il manque — une fois")
    void eprouverAVide() {
        List<String> calcules = new ArrayList<>();
        EmpreinteMotDePasse empreintes = new EmpreinteMotDePasse() {
            @Override
            public String calculer(String motDePasseEnClair) {
                calcules.add(motDePasseEnClair);
                return "e:" + motDePasseEnClair;
            }

            @Override
            public boolean correspond(String motDePasseEnClair, String empreinte) {
                throw new AssertionError("aucune comparaison sans compte");
            }
        };

        empreintes.eprouverAVide("Saisi!");
        empreintes.eprouverAVide(null);

        assertThat(calcules).containsExactly("Saisi!", "");
    }
}
