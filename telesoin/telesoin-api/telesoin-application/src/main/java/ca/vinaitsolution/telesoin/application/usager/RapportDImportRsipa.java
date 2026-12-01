package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.usager.EvaluationRsipaLue;
import ca.vinaitsolution.telesoin.domain.usager.FichierRsipa;
import ca.vinaitsolution.telesoin.domain.usager.FormatDImportRsipa;
import ca.vinaitsolution.telesoin.domain.usager.IssueRsipa;
import ca.vinaitsolution.telesoin.domain.usager.MotifRsipa;
import ca.vinaitsolution.telesoin.domain.usager.RapportRsipa;
import ca.vinaitsolution.telesoin.domain.usager.ScoreSmaf;
import ca.vinaitsolution.telesoin.domain.usager.UsagerApparie;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * Le compte rendu d'un essai à blanc ou d'un versement d'un fichier du RSIPA, tel que l'écran le montre (ADR-0177) :
 * pour chaque ligne, son issue, son motif, l'usager ou les candidats, et ce qu'elle apporte. Le NAM et l'identifiant
 * lus ne sont pas recopiés : l'usager se reconnaît à sa fiche.
 *
 * @param versionDuFormat la version du format qui a lu le fichier (0 : le gabarit d'hypothèse)
 */
public record RapportDImportRsipa(String nomDuFichier, String empreinteDuFichier, int versionDuFormat, Comptes comptes,
                                  List<Ligne> lignes) {

    /** Les comptes du fichier; {@code versees} n'est pas nul qu'après un versement. */
    public record Comptes(int lignes, long aVerser, long dejaVersees, long ambigues, long rejetees, long versees) {
    }

    /** Un usager de l'établissement, reconnaissable. */
    public record Usager(String identifiant, String nom, String prenom, LocalDate naissance) {

        static Usager de(UsagerApparie apparie) {
            return new Usager(apparie.usager().toString(), apparie.nom(), apparie.prenom(), apparie.naissance());
        }
    }

    /** Ce que la ligne apporte au dossier. */
    public record Evaluation(LocalDate evalueeLe, int profil, BigDecimal score, String type) {

        static Evaluation de(EvaluationRsipaLue lue) {
            return new Evaluation(lue.contenu().evalueeLe(), lue.contenu().profil().rang(),
                    lue.contenu().score().map(ScoreSmaf::valeur).orElse(null),
                    lue.contenu().precisions().type().orElse(null));
        }
    }

    /**
     * Une ligne du fichier.
     *
     * @param versee vrai si ce geste l'a versée au dossier
     */
    public record Ligne(int numero, IssueRsipa.Nature issue, MotifRsipa motif, Usager usager, List<Usager> candidats,
                        Evaluation evaluation, boolean versee) {
    }

    static RapportDImportRsipa de(FichierRsipa fichier, FormatDImportRsipa format, RapportRsipa rapport,
                                  Set<String> versees) {
        List<Ligne> lignes = rapport.lignes().stream().map(ligne -> ligne(ligne, versees)).toList();
        return new RapportDImportRsipa(fichier.nom(), fichier.empreinte(), format.version(), new Comptes(lignes.size(),
                rapport.compte(IssueRsipa.Nature.A_VERSER), rapport.compte(IssueRsipa.Nature.DEJA_VERSEE),
                rapport.compte(IssueRsipa.Nature.AMBIGUE), rapport.compte(IssueRsipa.Nature.REJETEE),
                lignes.stream().filter(Ligne::versee).count()), lignes);
    }

    private static Ligne ligne(RapportRsipa.Ligne ligne, Set<String> versees) {
        IssueRsipa issue = ligne.issue();
        return new Ligne(ligne.lue().numero(), issue.nature(), issue.motif().orElse(null),
                issue.usager().map(Usager::de).orElse(null), issue.candidats().stream().map(Usager::de).toList(),
                ligne.lue().evaluation().map(Evaluation::de).orElse(null),
                ligne.lue().evaluation().filter(lue -> versees.contains(lue.empreinte())).isPresent());
    }
}
