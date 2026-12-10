package ca.vinaitsolution.telesoin.application.antivirus;

import ca.vinaitsolution.telesoin.application.journal.PrecisionAuJournal;
import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.partage.MotifDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Un fichier refusé à sa réception par le contrôle antivirus (ADR-0094) : une menace détectée, ou un fichier non
 * analysé que la règle de la plateforme refuse. Le message dit à l'expéditeur quoi faire; l'entrée de journal de la
 * tentative est précisée du verdict, jamais du contenu ni du nom du fichier.
 */
public class FichierRefuseParLAntivirus extends RegleMetierViolee implements PrecisionAuJournal {

    private final transient Analyse analyse;

    public FichierRefuseParLAntivirus(Analyse analyse) {
        super(motif(analyse));
        this.analyse = analyse;
    }

    public Analyse analyse() {
        return analyse;
    }

    @Override
    public String precisionAuJournal() {
        String precision = "Fichier refusé par l'antivirus : " + analyse.etat().name() + precision(analyse);
        // Le journal borne sa précision; un détail long de l'analyseur est tronqué, jamais rejeté.
        return precision.length() > EntreeJournal.PRECISION_MAXIMALE
                ? precision.substring(0, EntreeJournal.PRECISION_MAXIMALE) : precision;
    }

    private static MotifDeRefus motif(Analyse analyse) {
        ParametreDeRefus precision = ParametreDeRefus.texte("precision", precision(analyse));
        if (analyse.estUneMenace()) {
            return MotifDeRefus.de("refus.application.antivirus.menace-detectee",
                    "L'antivirus a détecté une menace dans ce fichier{{precision}} : il est refusé. Ne le transmettez "
                            + "pas; signalez-le à la sécurité de l'information.", precision);
        }
        return MotifDeRefus.de("refus.application.antivirus.fichier-non-analyse",
                "L'antivirus n'a pas pu analyser ce fichier{{precision}} : il est refusé. Réessayez dans quelques "
                        + "minutes.", precision);
    }

    private static String precision(Analyse analyse) {
        return analyse.detail() == null ? "" : " (" + analyse.detail() + ")";
    }
}
