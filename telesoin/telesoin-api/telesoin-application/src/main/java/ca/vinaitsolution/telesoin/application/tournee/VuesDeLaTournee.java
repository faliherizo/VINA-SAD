package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.domain.route.ReglesDeLaTraceExecutee;
import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.IssueDeLOperation;
import ca.vinaitsolution.telesoin.domain.tournee.ListesDeSaisie;
import ca.vinaitsolution.telesoin.domain.tournee.PlanDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.PreremplissageDeTournee;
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
     * @param fuseau  fuseau de l'établissement (« America/Toronto ») : l'appareil y lit la date du jour des calculs
     *                hors ligne, celle que le serveur relira au rejeu (ADR-0140)
     * @param listes  statuts, motifs et types de note que la saisie hors ligne propose
     * @param formulaires les formulaires des usagers visités, chacun une fois (critère 6.8, ADR-0118)
     * @param trajet  la route planifiée d'aujourd'hui pour la carte (critère 6.4, ADR-0104); {@code null} si la
     *                personne n'a pas été routée ce jour-là
     * @param traceExecutee le réglage du tracé de la route exécutée (critère 6.6, ADR-0207) : l'appareil ne relève
     *                      aucune position s'il est éteint
     */
    public record VuePaquet(String intervenant, LocalDate du, LocalDate au, Instant telechargeA, Instant expireA,
                            String fuseau, List<VueVisite> visites, List<VueDossier> dossiers, ListesDeSaisie listes,
                            VueTrajet trajet, List<FormulaireDeTournee> formulaires,
                            VueRecueilDeLaTrace traceExecutee) {

        /** Un paquet d'un établissement qui ne recueille pas le tracé de la route exécutée. */
        public VuePaquet(String intervenant, LocalDate du, LocalDate au, Instant telechargeA, Instant expireA,
                         String fuseau, List<VueVisite> visites, List<VueDossier> dossiers, ListesDeSaisie listes,
                         VueTrajet trajet, List<FormulaireDeTournee> formulaires) {
            this(intervenant, du, au, telechargeA, expireA, fuseau, visites, dossiers, listes, trajet, formulaires,
                    new VueRecueilDeLaTrace(false, ReglesDeLaTraceExecutee.eteinte().pasMetres()));
        }
    }

    /**
     * Le réglage du tracé de la route exécutée, tel que l'appareil l'applique (ADR-0207).
     *
     * @param recueillie vrai si l'appareil relève des positions pendant la tournée — entre l'arrivée à la première
     *                   visite et la fin de la dernière, jamais en dehors
     * @param pasMetres  pas de la grille sur laquelle l'appareil ramène déjà chaque position avant de la garder
     */
    public record VueRecueilDeLaTrace(boolean recueillie, int pasMetres) {
    }

    /**
     * La route du jour sur la carte de l'appareil : le départ, les visites numérotées dans l'ordre de la route, et le
     * tracé sur le réseau routier.
     *
     * @param trace polyligne encodée (précision 5), départ puis visites puis retour; {@code null} si la route n'en a
     *              pas, ou si une visite du tracé n'est pas emportée — la carte relie alors les visites en segments
     */
    public record VueTrajet(LocalDate jour, double departLatitude, double departLongitude, List<VueArret> arrets,
                            String trace) {
    }

    /** Une visite de la route, à son rang (1 : la première), localisée à l'adresse déjà emportée. */
    public record VueArret(String occurrence, int rang, double latitude, double longitude) {
    }

    /**
     * Une visite de l'horaire.
     *
     * @param versionDuService version du service rendu au téléchargement : la confirmation hors ligne la
     *                         renvoie, et le serveur sait ainsi si quelqu'un l'a devancée
     * @param mecanismes       mécanismes de confirmation offerts à la personne (critère 7.6, ADR-0118)
     */
    public record VueVisite(String occurrence, LocalDate jour, String debut, String fin, String mode,
                            String service, String lieu, String usager, boolean annulee, int versionDuService,
                            List<String> mecanismes) {
    }

    /**
     * Ce que la visite exige de savoir de l'usager, et rien de plus.
     *
     * @param plansALire  les plans en vigueur, élément par élément
     * @param formulaires codes des formulaires qui s'appliquent à lui, décrits au paquet
     * @param preremplissages les valeurs de son dossier que déclarent les questions de ces formulaires, datées de leur
     *                    lecture (critère 6.8, ADR-0143); aucune pour un formulaire que l'appareil ne remplit pas
     */
    public record VueDossier(String usager, String nom, String adresse, List<String> consignes,
                             List<String> plans, List<PlanDeTournee> plansALire, List<String> formulaires,
                             List<PreremplissageDeTournee> preremplissages) {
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
