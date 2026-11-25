package ca.vinaitsolution.telesoin.domain.antivirus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le verdict d'une analyse antivirus (ADR-0094) : un état obligatoire, un détail borné. */
@DisplayName("Analyse antivirus d'un fichier reçu (ADR-0094)")
class AnalyseTest {

    @Test
    @DisplayName("l'état est obligatoire; un détail vide s'efface, un détail long est tronqué à 500 caractères")
    void detail() {
        assertThatThrownBy(() -> new Analyse(null, "x")).isInstanceOf(NullPointerException.class);
        assertThat(new Analyse(EtatDAnalyse.SAIN, null).detail()).isNull();
        assertThat(new Analyse(EtatDAnalyse.SAIN, "   ").detail()).isNull();
        assertThat(new Analyse(EtatDAnalyse.SAIN, " ClamAV 1.4 ").detail()).isEqualTo("ClamAV 1.4");
        assertThat(new Analyse(EtatDAnalyse.MENACE, "y".repeat(501)).detail()).hasSize(Analyse.DETAIL_MAXIMAL);
        assertThat(new Analyse(EtatDAnalyse.MENACE, "y".repeat(500)).detail()).hasSize(500);
    }

    @Test
    @DisplayName("une analyse dit si elle a trouvé une menace, ou si le fichier n'a pas été analysé")
    void etats() {
        Analyse non = Analyse.nonAnalysee("Service indisponible");
        assertThat(non.etat()).isEqualTo(EtatDAnalyse.NON_ANALYSE);
        assertThat(non.detail()).isEqualTo("Service indisponible");
        assertThat(non.estNonAnalysee()).isTrue();
        assertThat(non.estUneMenace()).isFalse();
        Analyse menace = new Analyse(EtatDAnalyse.MENACE, "Eicar-Test-Signature");
        assertThat(menace.estUneMenace()).isTrue();
        assertThat(menace.estNonAnalysee()).isFalse();
        Analyse saine = new Analyse(EtatDAnalyse.SAIN, null);
        assertThat(saine.estUneMenace()).isFalse();
        assertThat(saine.estNonAnalysee()).isFalse();
    }
}
