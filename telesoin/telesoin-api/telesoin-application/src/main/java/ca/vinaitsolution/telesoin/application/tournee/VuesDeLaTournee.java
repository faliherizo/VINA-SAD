package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.domain.tournee.IssueDeLOperation;
import ca.vinaitsolution.telesoin.domain.tournee.ListesDeSaisie;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Ce que l'application mobile de l'intervenant reçoit (ADR-0050) : des vues à plat, heures locales de
 * l'établissement et libellés résolus. Un champ sans objet est {@code null}.
 */
public final class VuesDeLaTournee {

    private VuesDeLaTournee() {
    }

    /**
     * Le paquet de tournée.
     *
     * @param expireA instant où l'appareil doit l'avoir effacé, réseau ou non (critère 16.11)
     * @param listes  statuts, motifs et types de note que la saisie hors ligne propose
     */
    public record VuePaquet(String intervenant, LocalDate du, LocalDate au, Instant telechargeA, Instant expireA,
                            List<VueVisite> visites, List<VueDossier> dossiers, ListesDeSaisie listes) {
    }

    /**
     * Une visite de l'horaire.
     *
     * @param versionDuService version du service rendu au téléchargement : la confirmation hors ligne la
     *                         renvoie, et le serveur sait ainsi si quelqu'un l'a devancée
     */
    public record VueVisite(String occurrence, LocalDate jour, String debut, String fin, String mode,
                            String service, String lieu, String usager, boolean annulee, int versionDuService) {
    }

    /** Ce que la visite exige de savoir de l'usager, et rien de plus. */
    public record VueDossier(String usager, String nom, String adresse, List<String> consignes,
                             List<String> plans) {
    }

    /**
     * Ce qu'il est advenu d'une saisie.
     *
     * @param dejaRecue vrai si la saisie avait déjà été reçue : rien n'a été rejoué, l'issue est celle de
     *                  la première réception
     */
    public record VueResultat(String identifiantClient, IssueDeLOperation issue, boolean dejaRecue, String motif,
                              String tache) {
    }

    /** L'issue de chaque saisie du lot, dans l'ordre du lot. */
    public record VueSynchronisation(List<VueResultat> resultats) {
    }
}
