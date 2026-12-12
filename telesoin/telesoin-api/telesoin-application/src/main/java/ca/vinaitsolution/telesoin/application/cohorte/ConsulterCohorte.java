package ca.vinaitsolution.telesoin.application.cohorte;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.organisation.PorteeDesEquipes;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.suivi.CritereCohorte;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.ProtocoleDuSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Cohorte des usagers suivis : recherche, filtrage et parcours paginé (section 10.1 de l'avis).
 *
 * <p>Écran manquant jusqu'ici : le tableau de bord ne montrait que les alertes, c'est-à-dire les
 * usagers qui vont mal. Un intervenant a aussi besoin de voir <em>qui il suit</em> — dont les usagers
 * silencieux, qui ne déclenchent rien précisément parce qu'ils ne transmettent plus.
 *
 * <p>La lecture est paginée en base. À quatre cents usagers, tout charger tiendrait encore en
 * mémoire ; c'est justement pourquoi il faut le décider maintenant, tant que le volume pardonne.
 *
 * <p><strong>Portée</strong> (FONC-T01). À portée d'équipe, la cohorte ne compte que les épisodes
 * dont l'équipe responsable est une équipe active de la personne, filtrés dans la même requête que
 * la page : le total affiché est celui des usagers qu'elle peut ouvrir.
 */
public class ConsulterCohorte {

    private static final String CONSULTER = "telesurveillance.cohorte.consulter";

    /** En deçà, une recherche nommerait la moitié de la cohorte : les suggestions attendent trois caractères. */
    public static final int CARACTERES_MINIMUM = 3;

    /** Un sélecteur propose, il ne liste pas : au-delà de dix, on précise la saisie plutôt que de parcourir. */
    public static final int SUGGESTIONS_MAXIMUM = 10;

    private final DepotEpisodesSuivi depotEpisodes;
    private final DepotUsagers depotUsagers;
    private final PorteeDesEquipes portee;
    private final Clock horloge;

    public ConsulterCohorte(DepotEpisodesSuivi depotEpisodes, DepotUsagers depotUsagers,
                            PorteeDesEquipes portee, Clock horloge) {
        this.depotEpisodes = depotEpisodes;
        this.depotUsagers = depotUsagers;
        this.portee = portee;
        this.horloge = horloge;
    }

    /**
     * Ligne de cohorte : ce qu'il faut pour décider s'il faut ouvrir le dossier, et rien de plus.
     *
     * @param nomAffichage nom de la personne, ou {@code null} si aucune fiche ne la porte au
     *                     registre. L'écran n'affichait que des identifiants techniques : une liste
     *                     de quatre cents « 1111…1111 » ne se parcourt pas, et l'on ne reconnaît
     *                     personne. Nul ne travaille sur un identifiant, sauf à l'avoir copié.
     */
    public record LigneCohorte(String identifiantEpisode, String usager, String nomAffichage,
                               String codeProtocole, EtatSuivi etat, String libelleEtat,
                               Instant activeA, long joursDeSuivi, boolean suiviInterrompu) {
    }

    @Journalise(ActeJournalise.CONSULTER_COHORTE)
    public Page<LigneCohorte> executer(ContexteAutorisation contexte, CritereCohorte criteres,
                                       Pagination pagination) {
        contexte.exigerPermission("telesurveillance.cohorte.consulter",
                Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INSCRIPTION);
        Instant maintenant = horloge.instant();

        Page<EpisodeSuivi> page = depotEpisodes.cohorte(contexte, parNom(contexte, criteres),
                portee.de(contexte, CONSULTER), pagination);

        // Les noms sont lus en une fois pour la page entière : une lecture par ligne produirait
        // vingt-cinq allers-retours pour afficher un écran.
        Map<String, String> nomsParUsager = depotUsagers.parIdentifiants(contexte,
                        page.elements().stream().map(EpisodeSuivi::usager).distinct().toList())
                .stream()
                .collect(Collectors.toMap(usager -> usager.identifiant().toString(),
                        Usager::nomAffichage));

        return page.transformer(episode -> versLigne(episode, nomsParUsager, maintenant));
    }

    /**
     * Les usagers suivis que l'on peut rattacher à une tâche, un appareil ou un objet (US-635, ADR-0239) : la même
     * lecture que la cohorte — même permission, même portée d'équipe, mêmes suivis en cours —, mais à partir de
     * trois caractères et pour dix lignes au plus. Le seuil est tenu ici, et non seulement à l'écran : une adresse
     * appelée à la main ne parcourt pas la cohorte lettre par lettre.
     */
    @Journalise(ActeJournalise.CONSULTER_COHORTE)
    public List<LigneCohorte> suggerer(ContexteAutorisation contexte, String saisie) {
        contexte.exigerPermission(CONSULTER,
                Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INSCRIPTION);
        String cherche = saisie == null ? "" : saisie.strip();
        if (cherche.length() < CARACTERES_MINIMUM) {
            return List.of();
        }
        CritereCohorte criteres = new CritereCohorte(cherche, CritereCohorte.enCours().etats(), null);
        return executer(contexte, criteres, new Pagination(0, SUGGESTIONS_MAXIMUM)).elements();
    }

    /**
     * Le terme saisi est le plus souvent un nom. Le nom est au registre, non sur l'épisode : on y cherche le terme, et
     * les usagers qui y répondent rejoignent le critère. Un identifiant collé tel quel n'a pas besoin du registre.
     */
    private CritereCohorte parNom(ContexteAutorisation contexte, CritereCohorte criteres) {
        if (criteres.termeEventuel().isEmpty() || criteres.usagerExact().isPresent()) {
            return criteres;
        }
        Set<IdentifiantUsager> nommes = depotUsagers.rechercher(contexte, criteres.termeEventuel().get(),
                        new Pagination(0, Pagination.TAILLE_MAXIMALE))
                .elements().stream().map(Usager::identifiant).collect(Collectors.toSet());
        return criteres.avecUsagersNommes(nommes);
    }

    private LigneCohorte versLigne(EpisodeSuivi episode, Map<String, String> noms,
                                   Instant maintenant) {
        return new LigneCohorte(
                episode.identifiant().toString(),
                episode.usager().toString(),
                // Absent plutôt qu'inventé : un épisode de suivi peut précéder le registre, et
                // afficher « Inconnu » laisserait croire à une fiche vide plutôt qu'absente.
                noms.get(episode.usager().toString()),
                episode.protocole().map(ProtocoleDuSuivi::code).orElse(null),
                episode.etat(),
                episode.etat().libelle(),
                episode.activeA(),
                episode.dureeEffective(maintenant).toDays(),
                episode.estInterrompu());
    }
}
