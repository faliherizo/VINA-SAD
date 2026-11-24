package ca.vinaitsolution.telesoin.application.antivirus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import ca.vinaitsolution.telesoin.application.doubles.FichierDEssaiEicar;
import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.antivirus.AnalyseurDeFichiers;
import ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port {@link AnalyseurDeFichiers} (ADR-0094), exécuté contre chaque implémentation — l'analyseur non
 * branché, le double simulé et l'adaptateur ClamAV contre un {@code clamd} réel en conteneur : même comportement
 * observable, erreurs comprises. Un analyseur qui ne rend pas de verdict ({@link #rendUnVerdict()} faux) répond « non
 * analysé » partout; aucun ne répond jamais « sain » pour une menace, ni « menace » pour un fichier sain, ni ne lève
 * d'exception parce que le service manque.
 */
public abstract class ContratDeLAnalyseurDeFichiers {

    protected static final byte[] PDF_SAIN = "%PDF-1.7\nCompte rendu de visite".getBytes(StandardCharsets.UTF_8);

    protected abstract AnalyseurDeFichiers analyseur();

    /** Le même analyseur, privé de son service (hôte injoignable, service arrêté). */
    protected abstract AnalyseurDeFichiers analyseurIndisponible();

    /** Vrai si l'analyseur se prononce réellement (sain ou menace); faux s'il répond toujours « non analysé ». */
    protected abstract boolean rendUnVerdict();

    @Test
    @DisplayName("un fichier sain n'est jamais une menace : sain si l'analyseur se prononce, non analysé sinon")
    void sain() {
        Analyse analyse = analyseur().analyser("compte-rendu.pdf", PDF_SAIN);

        assertThat(analyse.etat()).isEqualTo(rendUnVerdict() ? EtatDAnalyse.SAIN : EtatDAnalyse.NON_ANALYSE);
    }

    @Test
    @DisplayName("le fichier d'essai EICAR n'est jamais sain : une menace nommée si l'analyseur se prononce")
    void eicar() {
        Analyse analyse = analyseur().analyser("eicar.com", FichierDEssaiEicar.contenu());

        assertThat(analyse.etat()).isEqualTo(rendUnVerdict() ? EtatDAnalyse.MENACE : EtatDAnalyse.NON_ANALYSE);
        assertThat(analyse.detail()).isNotBlank();
    }

    @Test
    @DisplayName("un fichier vide ou sans nom s'analyse sans erreur, et n'est pas une menace")
    void limites() {
        assertThatCode(() -> analyseur().analyser(null, new byte[0])).doesNotThrowAnyException();
        assertThat(analyseur().analyser(null, new byte[0]).estUneMenace()).isFalse();
    }

    @Test
    @DisplayName("sans service, l'analyse ne lève rien : non analysé, avec la raison")
    void indisponible() {
        Analyse analyse = analyseurIndisponible().analyser("compte-rendu.pdf", PDF_SAIN);

        assertThat(analyse.etat()).isEqualTo(EtatDAnalyse.NON_ANALYSE);
        assertThat(analyse.detail()).isNotBlank();
        assertThat(analyseurIndisponible().analyser("eicar.com", FichierDEssaiEicar.contenu()).etat())
                .isEqualTo(EtatDAnalyse.NON_ANALYSE);
    }
}
