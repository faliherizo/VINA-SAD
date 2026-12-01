package ca.vinaitsolution.telesoin.application.mesure;

import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.alerte.DepotAlertes;
import ca.vinaitsolution.telesoin.domain.alerte.SignalementAlerte;
import ca.vinaitsolution.telesoin.domain.mesure.DepotMesures;
import ca.vinaitsolution.telesoin.domain.mesure.DepotMesuresAttendues;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.mesure.MesureAttendue;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.mesure.StatutMesureAttendue;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.protocole.DepotProtocoles;
import ca.vinaitsolution.telesoin.domain.protocole.JeuDeSeuils;
import ca.vinaitsolution.telesoin.domain.protocole.MoteurDeRegles;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.RegleAlerte;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotQuestionnaires;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Enregistrement d'une mesure parvenue à la plateforme, quel que soit son canal d'arrivée :
 * transmission automatique d'un appareil, saisie d'un usager ou d'un proche, relais téléphonique ou
 * report de carnet.
 *
 * <p>C'est la tranche verticale centrale du système. Elle enchaîne :
 *
 * <ol>
 *   <li>la vérification qu'un épisode de suivi est bien ouvert ;</li>
 *   <li>l'enregistrement de la mesure en écriture seule ;</li>
 *   <li>le rapprochement avec l'occurrence attendue — d'où découle la distinction mesure non prise /
 *       mesure non transmise (question 5 de l'avis) ;</li>
 *   <li>l'évaluation des règles avec le paramétrage <strong>daté à l'heure de prise</strong> ;</li>
 *   <li>la génération des alertes, chacune portant le seuil recopié (question 15).</li>
 * </ol>
 *
 * <p>Le point le plus facile à manquer est le quatrième : une mesure retransmise après trois jours
 * de coupure doit être évaluée avec les seuils de l'époque, pas avec ceux d'aujourd'hui.
 */
public class EnregistrerMesureRecue {

    /**
     * Nombre de réponses relues pour évaluer une règle qui en observe.
     *
     * <p>Assez pour couvrir la fenêtre la plus longue admise — trente jours —, borné pour qu'un
     * usager très assidu ne fasse pas charger des centaines de lignes à chaque mesure reçue.
     */
    private static final int REPONSES_OBSERVEES = 100;

    private final DepotMesures depotMesures;
    private final DepotMesuresAttendues depotMesuresAttendues;
    private final DepotAlertes depotAlertes;
    private final DepotEpisodesSuivi depotEpisodes;
    private final DepotProtocoles depotProtocoles;
    private final DepotQuestionnaires depotQuestionnaires;
    private final Clock horloge;

    public EnregistrerMesureRecue(DepotMesures depotMesures, DepotMesuresAttendues depotMesuresAttendues,
                                  DepotAlertes depotAlertes, DepotEpisodesSuivi depotEpisodes,
                                  DepotProtocoles depotProtocoles, Clock horloge,
                                  DepotQuestionnaires depotQuestionnaires) {
        this.depotQuestionnaires = depotQuestionnaires;
        this.depotMesures = depotMesures;
        this.depotMesuresAttendues = depotMesuresAttendues;
        this.depotAlertes = depotAlertes;
        this.depotEpisodes = depotEpisodes;
        this.depotProtocoles = depotProtocoles;
        this.horloge = horloge;
    }

    /** Mesure entrante, déjà normalisée par l'adaptateur d'appareil. */
    public record Commande(
            IdentifiantUsager usager,
            Parametre parametre,
            BigDecimal valeur,
            Instant priseA,
            String numeroSerieAppareil,
            ModeCollecte modeCollecte) {
    }

    public record Resultat(
            UUID identifiantMesure,
            Optional<UUID> occurrenceRapprochee,
            Optional<StatutMesureAttendue> statutOccurrence,
            List<UUID> alertesGenerees,
            Duration delaiDeTransmission) {
    }

    public Resultat executer(Commande commande) {
        Instant maintenant = horloge.instant();

        EpisodeSuivi episode = depotEpisodes.episodeOuvert(commande.usager())
                .orElseThrow(() -> new RegleMetierViolee("refus.application.mesure.aucun-episode-suivi-ouvert-usager-mesure-peut",
                        "Aucun épisode de suivi ouvert pour cet usager : la mesure ne peut pas être rattachée."));

        if (!episode.etat().estEnCours()) {
            throw new RegleMetierViolee("refus.application.mesure.suivi-usager-suspendu-aucune-mesure-attendue-actuellement",
                    "Le suivi de cet usager est suspendu — aucune mesure n'est attendue actuellement.");
        }

        ContexteAutorisation contexte = ContexteAutorisation.systeme(episode.etablissement());

        Mesure mesure = construire(commande, episode, maintenant);
        depotMesures.enregistrer(mesure);

        Optional<MesureAttendue> occurrence = rapprocher(mesure, maintenant);

        List<UUID> alertes = evaluerEtGenererAlertes(contexte, episode, mesure, maintenant);

        return new Resultat(
                mesure.identifiant(),
                occurrence.map(MesureAttendue::identifiant),
                occurrence.map(MesureAttendue::statut),
                alertes,
                mesure.delaiDeTransmission());
    }

    private Mesure construire(Commande commande, EpisodeSuivi episode, Instant maintenant) {
        if (!Mesure.heureDePrisePlausible(commande.priseA(), maintenant)) {
            throw new RegleMetierViolee("refus.application.mesure.heure-prise-declaree-depasse-heure-serveur-plus",
                    "L'heure de prise déclarée dépasse l'heure du serveur de plus de {{avanceToleree}} minutes : la date de l'appareil est à corriger, faute de quoi ses mesures se rangeraient au mauvais jour.",
                    ParametreDeRefus.texte("avanceToleree", String.valueOf(Mesure.AVANCE_TOLEREE.toMinutes())));
        }
        return commande.modeCollecte().estInstrumentale()
                ? Mesure.automatique(commande.usager(), episode.etablissement(), commande.parametre(),
                        commande.valeur(), commande.priseA(), maintenant, commande.numeroSerieAppareil())
                : Mesure.saisie(commande.usager(), episode.etablissement(), commande.parametre(),
                        commande.valeur(), commande.priseA(), maintenant, commande.modeCollecte());
    }

    /**
     * Rattache la mesure à l'occurrence attendue dont la fenêtre contient son heure de prise. Les
     * candidates sont triées par proximité d'échéance : une mesure ne doit pas être attribuée à une
     * occurrence lointaine lorsqu'une plus proche existe.
     */
    private Optional<MesureAttendue> rapprocher(Mesure mesure, Instant maintenant) {
        List<MesureAttendue> candidates = depotMesuresAttendues
                .candidatesPourRapprochement(mesure.usager(), mesure.parametre(), mesure.priseA())
                .stream()
                .sorted(java.util.Comparator.comparing(candidate ->
                        Duration.between(candidate.echeance(), mesure.priseA()).abs()))
                .toList();

        for (MesureAttendue candidate : candidates) {
            if (candidate.rapprocher(mesure, maintenant)) {
                depotMesuresAttendues.enregistrer(candidate);
                return Optional.of(candidate);
            }
        }
        return Optional.empty();
    }

    private List<UUID> evaluerEtGenererAlertes(ContexteAutorisation contexte, EpisodeSuivi episode,
                                               Mesure mesure, Instant maintenant) {
        // Paramétrage DATÉ À L'HEURE DE PRISE : une mesure retransmise s'évalue avec les seuils
        // qui s'appliquaient au moment où elle a été prise (décision d'architecture AD-03).
        Optional<JeuDeSeuils> seuils = depotProtocoles.seuilsEnVigueur(mesure.usager(), mesure.priseA());
        if (seuils.isEmpty()) {
            return List.of();
        }

        List<RegleAlerte> regles = episode.protocole()
                .map(protocole -> depotProtocoles.reglesApplicables(protocole.code(), protocole.version()))
                .orElse(List.of());
        if (regles.isEmpty()) {
            return List.of();
        }

        MoteurDeRegles.Historique historique = new MoteurDeRegles.Historique(
                depotMesures.historique(contexte, mesure.usager(), mesure.parametre(),
                        mesure.priseA().minus(Duration.ofDays(30)), mesure.priseA()),
                reponsesRecentes(contexte, mesure.usager(), regles));

        List<UUID> identifiants = new ArrayList<>();
        for (MoteurDeRegles.Declenchement declenchement
                : MoteurDeRegles.evaluer(regles, mesure, seuils.get(), historique)) {
            SignalementAlerte signalement = new SignalementAlerte(
                    mesure.usager(),
                    episode.etablissement(),
                    declenchement.regle().code(),
                    declenchement.explication(),
                    declenchement.niveau(),
                    mesure.parametre(),
                    mesure.valeur(),
                    declenchement.seuilApplique(),
                    declenchement.numeroVersionSeuils(),
                    mesure.identifiant(),
                    episode.equipeResponsable().orElse(null));
            Alerte alerte = Alerte.generer(signalement, maintenant);
            depotAlertes.enregistrer(alerte);
            identifiants.add(alerte.identifiant());
        }
        return List.copyOf(identifiants);
    }
    /**
     * Réponses récentes, chargées seulement si une règle en observe.
     *
     * <p>Deux raisons de conditionner : la très grande majorité des protocoles n'a aucune règle sur
     * réponse, et une lecture supplémentaire à chaque mesure reçue se paie sur le chemin le plus
     * fréquenté de la plateforme. C'est aussi la garantie qu'ajouter cette fonction ne ralentit
     * personne qui ne s'en sert pas.
     */
    private List<MoteurDeRegles.ReponseObservee> reponsesRecentes(ContexteAutorisation contexte,
                                                                  IdentifiantUsager usager,
                                                                  List<RegleAlerte> regles) {
        boolean auMoinsUneRegleSurReponse = regles.stream()
                .anyMatch(regle -> regle instanceof RegleAlerte.ReponseAuQuestionnaire);
        if (!auMoinsUneRegleSurReponse) {
            return List.of();
        }

        return depotQuestionnaires.reponsesDe(contexte, usager, REPONSES_OBSERVEES).stream()
                .flatMap(reponse -> reponse.reponses().entrySet().stream()
                        .map(entree -> new MoteurDeRegles.ReponseObservee(
                                reponse.codeQuestionnaire(), entree.getKey(), entree.getValue(),
                                reponse.repondueA())))
                .toList();
    }

}
