package ca.vinaitsolution.telesoin.infrastructure.securite;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * L'état de fédération : ce qui lie un retour à la demande qui l'a provoqué.
 *
 * <p>Un état prévisible ou répété permettrait à un tiers de faire aboutir chez nous une
 * autorisation obtenue ailleurs. On ne peut pas éprouver l'imprévisibilité d'un tirage ; on peut
 * éprouver qu'il ne se répète pas et qu'il porte assez de matière pour ne pas se deviner.
 */
class GenerateurDEtatSecuriseTest {

    private final GenerateurDEtatSecurise generateur = new GenerateurDEtatSecurise();

    @Test
    void deux_etats_ne_se_repetent_pas() {
        Set<String> tires = new HashSet<>();
        for (int essai = 0; essai < 1_000; essai++) {
            tires.add(generateur.etat());
        }
        assertThat(tires).hasSize(1_000);
    }

    @Test
    void l_etat_porte_assez_de_matiere_pour_ne_pas_se_deviner() {
        // 256 bits en base 64 sans remplissage : 43 caractères. En deçà, l'état deviendrait
        // énumérable, et le lien entre la demande et son retour ne prouverait plus rien.
        assertThat(generateur.etat()).hasSize(43);
    }

    @Test
    void l_etat_voyage_sans_dommage_dans_une_adresse() {
        // L'alphabet de base 64 ordinaire contient « + » et « / », que l'encodage d'adresse
        // transforme. La variante pour adresses évite ce détour, où un état se déforme et ne
        // concorde plus au retour.
        assertThat(generateur.etat()).matches("[A-Za-z0-9_-]+");
    }
}
