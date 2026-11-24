package ca.vinaitsolution.telesoin.application.antivirus;

import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.antivirus.AnalyseurDeFichiers;
import ca.vinaitsolution.telesoin.domain.antivirus.RegleDesFichiersNonAnalyses;
import java.util.Objects;

/**
 * Le contrôle antivirus d'un fichier à sa réception (critères 3.7 et 8.4, ADR-0094) : l'analyseur configuré rend son
 * verdict, la règle de la plateforme dit si le fichier entre. Une menace est toujours refusée; un fichier non analysé
 * l'est si la règle le veut, sinon il entre et son état est conservé. Le refus est une règle métier violée, rédigée,
 * et précise son entrée de journal du verdict.
 */
public class ControleAntivirus {

    private final AnalyseurDeFichiers analyseur;
    private final RegleDesFichiersNonAnalyses regle;

    public ControleAntivirus(AnalyseurDeFichiers analyseur, RegleDesFichiersNonAnalyses regle) {
        this.analyseur = Objects.requireNonNull(analyseur, "analyseur");
        this.regle = Objects.requireNonNull(regle, "regle");
    }

    /** Le verdict d'un fichier admis; {@link FichierRefuseParLAntivirus} sinon. */
    public Analyse exigerAdmissible(String nomDuFichier, byte[] contenu) {
        Analyse analyse = analyseur.analyser(nomDuFichier, contenu);
        if (!regle.admet(analyse)) {
            throw new FichierRefuseParLAntivirus(analyse);
        }
        return analyse;
    }
}
