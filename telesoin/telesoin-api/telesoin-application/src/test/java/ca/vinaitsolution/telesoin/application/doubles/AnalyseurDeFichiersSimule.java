package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.antivirus.AnalyseurDeFichiers;
import ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse;
import java.util.Arrays;

/**
 * Analyseur antivirus simulé, fidèle au contrat du port (suite {@code ContratDeLAnalyseurDeFichiers}) : il reconnaît
 * le fichier d'essai EICAR où qu'il soit dans le contenu (un PDF qui le porte, pour franchir la reconnaissance du
 * format) comme une menace, tient le reste pour sain, et répond « non analysé » quand on le rend indisponible.
 */
public class AnalyseurDeFichiersSimule implements AnalyseurDeFichiers {

    public static final String SIGNATURE = "Eicar-Test-Signature";
    public static final String INDISPONIBLE = "Service antivirus indisponible (simulé).";

    private boolean disponible = true;

    public AnalyseurDeFichiersSimule rendreIndisponible() {
        disponible = false;
        return this;
    }

    @Override
    public Analyse analyser(String nomDuFichier, byte[] contenu) {
        if (!disponible) {
            return Analyse.nonAnalysee(INDISPONIBLE);
        }
        boolean infecte = contenu != null && contient(contenu, FichierDEssaiEicar.contenu());
        return infecte ? new Analyse(EtatDAnalyse.MENACE, SIGNATURE)
                : new Analyse(EtatDAnalyse.SAIN, "Aucune menace détectée (simulé).");
    }

    /** Un PDF qui porte le fichier d'essai EICAR après son en-tête : reconnu PDF, et menace pour ce double. */
    public static byte[] pdfInfecte() {
        byte[] entete = "%PDF-1.7\n".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        byte[] eicar = FichierDEssaiEicar.contenu();
        byte[] pdf = Arrays.copyOf(entete, entete.length + eicar.length);
        System.arraycopy(eicar, 0, pdf, entete.length, eicar.length);
        return pdf;
    }

    private static boolean contient(byte[] contenu, byte[] motif) {
        for (int debut = 0; debut + motif.length <= contenu.length; debut++) {
            if (Arrays.equals(contenu, debut, debut + motif.length, motif, 0, motif.length)) {
                return true;
            }
        }
        return false;
    }
}
