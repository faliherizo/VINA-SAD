package ca.vinaitsolution.telesoin.domain.alerte;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Ce qu'un signalement refuse d'être.
 *
 * <p>Un signalement incomplet produit une alerte qu'on ne sait ni acheminer (sans établissement) ni
 * justifier après coup (sans code de règle). Le défaut ne se voit qu'au moment de rendre compte
 * d'une décision clinique — trop tard.
 */
class SignalementAlerteTest {

    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantEtablissement CIUSSS =
            new IdentifiantEtablissement("SQ-CN");

    private static SignalementAlerte signalement(IdentifiantUsager usager,
            IdentifiantEtablissement etablissement, String codeRegle, NiveauAlerte niveau,
            Parametre parametre, Seuil seuil) {
        return new SignalementAlerte(usager, etablissement, codeRegle,
                "Saturation sous la borne basse", niveau, parametre, new BigDecimal("88"), seuil,
                3, UUID.randomUUID(), new IdentifiantEquipe(UUID.randomUUID()));
    }

    @Test
    @DisplayName("un signalement porte toujours son usager et son établissement")
    void exigeUsagerEtEtablissement() {
        assertThatThrownBy(() -> signalement(null, CIUSSS, "SPO2_BAS", NiveauAlerte.URGENTE,
                Parametre.SATURATION_OXYGENE, null))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("usager");
        assertThatThrownBy(() -> signalement(USAGER, null, "SPO2_BAS", NiveauAlerte.URGENTE,
                Parametre.SATURATION_OXYGENE, null))
                .as("sans établissement, l'alerte ne saurait à quelle cloison elle appartient")
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("établissement");
    }

    @Test
    @DisplayName("un signalement porte le code de la règle qui l'a produit")
    void exigeLeCodeDeLaRegle() {
        /*
         * C'est ce code qui permet, des mois plus tard, d'expliquer pourquoi l'alerte est partie —
         * exigence de traçabilité clinique, pas confort de mise au point.
         */
        assertThatThrownBy(() -> signalement(USAGER, CIUSSS, "  ", NiveauAlerte.URGENTE,
                Parametre.SATURATION_OXYGENE, null))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("code de la règle");
        assertThatThrownBy(() -> signalement(USAGER, CIUSSS, null, NiveauAlerte.URGENTE,
                Parametre.SATURATION_OXYGENE, null))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("le niveau et le paramètre observé sont obligatoires")
    void exigeNiveauEtParametre() {
        assertThatThrownBy(() -> signalement(USAGER, CIUSSS, "SPO2_BAS", null,
                Parametre.SATURATION_OXYGENE, null))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("niveau");
        assertThatThrownBy(() -> signalement(USAGER, CIUSSS, "SPO2_BAS", NiveauAlerte.URGENTE,
                null, null))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("paramètre");
    }

    @Test
    @DisplayName("le seuil appliqué est facultatif : une règle d'absence de mesure n'en a pas")
    void leSeuilEstFacultatif() {
        SignalementAlerte sansSeuil = signalement(USAGER, CIUSSS, "AUCUNE_MESURE_48H",
                NiveauAlerte.VIGILANCE, Parametre.SATURATION_OXYGENE, null);
        Seuil seuil = new Seuil(new BigDecimal("92"), new BigDecimal("100"));
        SignalementAlerte avecSeuil = signalement(USAGER, CIUSSS, "SPO2_BAS", NiveauAlerte.URGENTE,
                Parametre.SATURATION_OXYGENE, seuil);

        assertThat(sansSeuil.seuilEventuel()).isEmpty();
        assertThat(avecSeuil.seuilEventuel()).contains(seuil);
    }
}
