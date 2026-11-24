package ca.vinaitsolution.telesoin.application.antivirus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.AnalyseurDeFichiersSimule;
import ca.vinaitsolution.telesoin.application.doubles.FichierDEssaiEicar;
import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse;
import ca.vinaitsolution.telesoin.domain.antivirus.RegleDesFichiersNonAnalyses;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** ADR-0094 : le contrôle antivirus à la réception, sous les deux règles des fichiers non analysés. */
@DisplayName("Contrôle antivirus à la réception (ADR-0094)")
class ControleAntivirusTest {

    private static final byte[] PDF = "%PDF-1.7\nRésumé".getBytes(StandardCharsets.UTF_8);

    private static ControleAntivirus controle(AnalyseurDeFichiersSimule analyseur, RegleDesFichiersNonAnalyses regle) {
        return new ControleAntivirus(analyseur, regle);
    }

    @Test
    @DisplayName("un fichier sain entre, avec son verdict, sous les deux règles")
    void sain() {
        for (RegleDesFichiersNonAnalyses regle : RegleDesFichiersNonAnalyses.values()) {
            assertThat(controle(new AnalyseurDeFichiersSimule(), regle).exigerAdmissible("a.pdf", PDF).etat())
                    .isEqualTo(EtatDAnalyse.SAIN);
        }
    }

    @Test
    @DisplayName("une menace est refusée sous les deux règles; le refus dit quoi faire et précise le journal")
    void menace() {
        for (RegleDesFichiersNonAnalyses regle : RegleDesFichiersNonAnalyses.values()) {
            assertThatThrownBy(() -> controle(new AnalyseurDeFichiersSimule(), regle)
                    .exigerAdmissible("eicar.pdf", FichierDEssaiEicar.contenu()))
                    .isInstanceOf(RegleMetierViolee.class)
                    .isInstanceOfSatisfying(FichierRefuseParLAntivirus.class, refus -> {
                        assertThat(refus.getMessage()).contains("menace").contains("Eicar-Test-Signature")
                                .contains("signalez-le");
                        assertThat(refus.analyse().estUneMenace()).isTrue();
                        assertThat(refus.precisionAuJournal())
                                .isEqualTo("Fichier refusé par l'antivirus : MENACE (Eicar-Test-Signature)")
                                .doesNotContain("eicar.pdf");
                    });
        }
    }

    @Test
    @DisplayName("un fichier non analysé entre en le signalant, ou est refusé, selon la règle")
    void nonAnalyse() {
        Analyse admise = controle(new AnalyseurDeFichiersSimule().rendreIndisponible(),
                RegleDesFichiersNonAnalyses.ACCEPTER_EN_LE_SIGNALANT).exigerAdmissible("a.pdf", PDF);
        assertThat(admise.etat()).isEqualTo(EtatDAnalyse.NON_ANALYSE);
        assertThat(admise.detail()).isEqualTo(AnalyseurDeFichiersSimule.INDISPONIBLE);

        assertThatThrownBy(() -> controle(new AnalyseurDeFichiersSimule().rendreIndisponible(),
                RegleDesFichiersNonAnalyses.REFUSER).exigerAdmissible("a.pdf", PDF))
                .isInstanceOfSatisfying(FichierRefuseParLAntivirus.class, refus -> {
                    assertThat(refus.getMessage()).contains("n'a pas pu analyser").contains("Réessayez");
                    assertThat(refus.precisionAuJournal()).startsWith("Fichier refusé par l'antivirus : NON_ANALYSE (");
                });
    }

    @Test
    @DisplayName("un refus sans détail de l'analyseur se rédige sans parenthèses")
    void sansDetail() {
        FichierRefuseParLAntivirus refus = new FichierRefuseParLAntivirus(new Analyse(EtatDAnalyse.MENACE, null));
        assertThat(refus.getMessage()).startsWith("L'antivirus a détecté une menace dans ce fichier : il est refusé.");
        assertThat(refus.precisionAuJournal()).isEqualTo("Fichier refusé par l'antivirus : MENACE");
        assertThat(new FichierRefuseParLAntivirus(Analyse.nonAnalysee("x".repeat(500))).precisionAuJournal())
                .hasSize(ca.vinaitsolution.telesoin.domain.journal.EntreeJournal.PRECISION_MAXIMALE);
    }

    @Test
    @DisplayName("l'analyseur et la règle sont obligatoires")
    void obligatoires() {
        assertThatThrownBy(() -> new ControleAntivirus(null, RegleDesFichiersNonAnalyses.REFUSER))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ControleAntivirus(new AnalyseurDeFichiersSimule(), null))
                .isInstanceOf(NullPointerException.class);
    }
}
