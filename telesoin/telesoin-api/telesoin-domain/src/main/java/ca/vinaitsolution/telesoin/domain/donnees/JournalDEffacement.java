package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Journal d'effacement d'une instruction exécutée (annexe 10.23.06 A, « Traçabilité et audit de
 * l'effacement ») : la date, l'heure et la méthode, les données effacées, les systèmes concernés, et
 * l'identité de qui l'a fait.
 *
 * <p>Il est conservé au moins {@value #ANNEES_DE_CONSERVATION} ans : « Ces journaux doivent être
 * conservés pendant une période minimale de 3 ans » (annexe 10.23.06 A). La date jusqu'à laquelle il
 * doit l'être y est inscrite; rien ne le purge, la durée étant un minimum.
 *
 * <p>Le fuseau de l'établissement y est inscrit avec l'exécution (DYN-05) : c'est lui qui dit quel
 * jour elle a eu lieu, et à quelle heure l'attestation la date. La destruction de fin de contrat
 * efface les paramètres de l'établissement — son fuseau compris —; relu plus tard, le journal ne doit
 * pas changer de jour avec le fuseau de la plateforme.
 *
 * @param executeePar compte de l'exploitation qui a exécuté la destruction
 * @param fuseau      fuseau de l'établissement au moment de l'exécution
 */
public record JournalDEffacement(InstructionDeDestruction instruction, String executeePar, Effacement effacement,
                                 LocalDate conserverJusquAu, ZoneId fuseau) {

    public static final int ANNEES_DE_CONSERVATION = 3;

    /**
     * Ce que fait réellement l'effaceur, et rien de plus. Les mots comptent : une « suppression »
     * n'est pas un « effacement physique » au sens du NIST SP 800-88, et l'attestation ne doit pas
     * laisser croire le contraire.
     */
    public static final String METHODE = "Suppression logique (instruction SQL DELETE, en une transaction) des "
            + "lignes visées dans la base PostgreSQL de la plateforme, avec empreinte SHA-256 du contenu effacé et "
            + "recomptage nul par la même sélection avant validation. Aucune réécriture des supports (NIST SP "
            + "800-88 « Clear » ou « Purge ») n'est faite par l'application : l'espace libéré dans les fichiers de "
            + "la base n'est pas réécrit par ce traitement.";

    /** Le système concerné par ce traitement, et lui seul. */
    public static final String SYSTEME = "Base de données PostgreSQL de production de la plateforme (schéma applicatif).";

    public JournalDEffacement {
        if (instruction == null || effacement == null || conserverJusquAu == null || fuseau == null) {
            throw new RegleMetierViolee(
                    "Un journal d'effacement porte son instruction, son effacement, sa conservation et son fuseau.");
        }
        if (executeePar == null || executeePar.isBlank()) {
            throw new RegleMetierViolee("Un journal d'effacement nomme qui a exécuté la destruction.");
        }
    }

    /**
     * Établit le journal d'un effacement achevé.
     *
     * @throws EffacementIncomplet si le recomptage a encore trouvé une ligne : on n'inscrit pas une
     *                             destruction qui n'a pas eu lieu
     */
    public static JournalDEffacement etablir(InstructionDeDestruction instruction, String executeePar,
                                             Effacement effacement, ZoneId fuseau) {
        if (effacement == null || !effacement.complet()) {
            throw new EffacementIncomplet("Des lignes visées demeurent après l'effacement; rien n'est inscrit.");
        }
        LocalDate executeLe = LocalDate.ofInstant(effacement.fin(), fuseau);
        return new JournalDEffacement(instruction, executeePar, effacement, executeLe.plusYears(ANNEES_DE_CONSERVATION),
                fuseau);
    }

    /** Le jour civil de l'exécution, au calendrier de l'établissement. */
    public LocalDate executeeLe() {
        return LocalDate.ofInstant(effacement.fin(), fuseau);
    }
}
