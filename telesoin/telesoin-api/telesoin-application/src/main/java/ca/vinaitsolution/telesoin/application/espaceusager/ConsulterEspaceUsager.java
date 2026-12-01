package ca.vinaitsolution.telesoin.application.espaceusager;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.mesure.DepotMesures;
import ca.vinaitsolution.telesoin.domain.mesure.DepotMesuresAttendues;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.mesure.MesureAttendue;
import ca.vinaitsolution.telesoin.domain.mesure.StatutMesureAttendue;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotQuestionnaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.ProtocoleDuSuivi;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

/**
 * Espace de l'usager : ce qu'il doit faire aujourd'hui, ce qu'il a déjà fait, et rien d'autre.
 *
 * <p>Cet écran s'adresse à une personne âgée, possiblement peu à l'aise avec le numérique, chez elle
 * (section 10.4 de l'avis). Deux principes en découlent, et ils gouvernent aussi ce que renvoie ce
 * cas d'utilisation :
 *
 * <ul>
 *   <li><strong>Une tâche à la fois, jamais une liste de données.</strong> On ne renvoie pas
 *       l'historique complet mais les échéances du jour, en clair ;</li>
 *   <li><strong>aucune information anxiogène.</strong> Les alertes déclenchées par ses propres
 *       mesures ne sont pas exposées à l'usager : leur interprétation appartient à l'équipe
 *       clinique, et un usager n'a pas à découvrir seul, un dimanche soir, qu'une valeur a
 *       déclenché une alerte critique.</li>
 * </ul>
 */
public class ConsulterEspaceUsager {

    private static final int MESURES_RECENTES = 5;
    private static final int OCCURRENCES_EXAMINEES = 60;
    private static final Duration HORIZON_TACHES = Duration.ofHours(36);

    private final DepotEpisodesSuivi depotEpisodes;
    private final DepotMesures depotMesures;
    private final DepotMesuresAttendues depotMesuresAttendues;
    private final DepotQuestionnaires depotQuestionnaires;
    private final DepotConsentements depotConsentements;
    private final Clock horloge;

    public ConsulterEspaceUsager(DepotEpisodesSuivi depotEpisodes, DepotMesures depotMesures,
                                 DepotMesuresAttendues depotMesuresAttendues,
                                 DepotQuestionnaires depotQuestionnaires,
                                 DepotConsentements depotConsentements, Clock horloge) {
        this.depotEpisodes = depotEpisodes;
        this.depotMesures = depotMesures;
        this.depotMesuresAttendues = depotMesuresAttendues;
        this.depotQuestionnaires = depotQuestionnaires;
        this.depotConsentements = depotConsentements;
        this.horloge = horloge;
    }

    /** Une mesure à prendre, formulée comme une action et non comme une donnée manquante. */
    public record Tache(String identifiant, Parametre parametre, String libelle, String unite,
                        Instant echeance, boolean enRetard) {
    }

    public record MesureFaite(Parametre parametre, String libelle, BigDecimal valeur, String unite,
                              Instant priseA) {
    }

    /**
     * Question telle qu'elle est présentée à l'usager.
     *
     * <p>Chaque option porte son code et son libellé : l'écran affiche le second et renvoie le
     * premier. Une reformulation ultérieure ne coupe donc pas la série de réponses en deux.
     */
    public record OptionDeReponse(String code, String libelle) {
    }

    /**
     * Condition d'affichage, telle que l'écran doit l'appliquer.
     *
     * <p>Elle voyage jusqu'au client parce que l'usager doit voir la question apparaître au moment
     * où il répond, sans aller-retour : sur une connexion de domicile, chaque aller-retour est une
     * seconde d'attente entre deux questions, et l'usager croit l'application bloquée. Le serveur
     * n'en délègue pas pour autant la décision — il recalcule le parcours à la soumission et refuse
     * toute réponse à une question qu'il n'a pas posée.
     */
    public record ConditionADemander(String codeQuestion, List<String> valeursAttendues) {
    }

    public record QuestionADEmander(String code, String libelle, String aide, String type,
                                    List<OptionDeReponse> choix, boolean obligatoire,
                                    ConditionADemander condition) {
    }

    public record QuestionnaireAremplir(String code, int numeroVersion, String titre,
                                        List<QuestionADEmander> questions) {
    }

    public record Espace(String usager, String codeProtocole, List<Tache> taches,
                         List<MesureFaite> dernieresMesures,
                         List<QuestionnaireAremplir> questionnaires, boolean toutEstFait) {
    }

    @Journalise(ActeJournalise.CONSULTER_L_ESPACE_USAGER)
    public Espace executer(ContexteAutorisation contexte, IdentifiantUsager usager) {
        Instant maintenant = horloge.instant();

        AccesAuDossier.exiger(contexte, usager, AccesAuDossier.Action.CONSULTER,
                depotConsentements.dontBeneficie(contexte.identifiantUtilisateur()), maintenant);

        EpisodeSuivi episode = depotEpisodes.episodeOuvertDe(contexte, usager)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.espaceusager.aucun-suivi-cours-usager",
                        "Aucun suivi en cours pour cet usager."));

        List<Tache> taches = tachesDuMoment(contexte, usager, maintenant);

        return new Espace(
                usager.toString(),
                episode.protocole().map(ProtocoleDuSuivi::code).orElse(null),
                taches,
                dernieresMesures(contexte, usager),
                questionnaires(episode, maintenant),
                taches.isEmpty());
    }

    /**
     * Échéances de la fenêtre courante : celles déjà dépassées sans donnée, et celles à venir dans
     * les prochaines heures. Au-delà, afficher une échéance n'aide pas — elle encombre.
     */
    private List<Tache> tachesDuMoment(ContexteAutorisation contexte, IdentifiantUsager usager,
                                       Instant maintenant) {
        Instant limite = maintenant.plus(HORIZON_TACHES);

        return depotMesuresAttendues.recentesDe(contexte, usager, OCCURRENCES_EXAMINEES).stream()
                .filter(occurrence -> occurrence.statut() == StatutMesureAttendue.PLANIFIEE
                        || occurrence.statut() == StatutMesureAttendue.NON_PRISE)
                .filter(occurrence -> occurrence.echeance().isBefore(limite))
                .sorted(Comparator.comparing(MesureAttendue::echeance))
                .map(occurrence -> new Tache(
                        occurrence.identifiant().toString(),
                        occurrence.parametre(),
                        occurrence.parametre().libelle(),
                        occurrence.parametre().uniteCanonique().symbole(),
                        occurrence.echeance(),
                        maintenant.isAfter(occurrence.fenetre().fin())))
                .toList();
    }

    private List<MesureFaite> dernieresMesures(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return depotMesures.dernieresMesures(contexte, usager, MESURES_RECENTES).stream()
                .sorted(Comparator.comparing(Mesure::priseA).reversed())
                .map(mesure -> new MesureFaite(
                        mesure.parametre(),
                        mesure.parametre().libelle(),
                        mesure.valeur(),
                        mesure.unite().symbole(),
                        mesure.priseA()))
                .toList();
    }

    private List<QuestionnaireAremplir> questionnaires(EpisodeSuivi episode, Instant maintenant) {
        // Une prise en charge sans protocole (ADR-0166) n'appelle aucun questionnaire de télésuivi.
        return episode.protocole().stream()
                .flatMap(protocole -> depotQuestionnaires.pourProtocole(episode.etablissement(),
                        new DepotQuestionnaires.VersionDeProtocole(protocole.code(), protocole.version()),
                        maintenant).stream())
                // Un protocole peut rattacher une grille d'évaluation de l'intervenant : elle n'est
                // pas une tâche du jour de l'usager.
                .filter(version -> version.destination() == Destination.USAGER)
                // Lot A3 (ADR-0032) : la publication refuse déjà de destiner à l'usager un formulaire
                // enrichi; ce filtre garantit, en défense, que l'application mobile ne reçoit jamais
                // ce qu'elle ne sait pas rendre.
                .filter(version -> !version.estEnrichie())
                .map(this::versQuestionnaire)
                .toList();
    }

    private QuestionnaireAremplir versQuestionnaire(VersionQuestionnaire version) {
        return new QuestionnaireAremplir(
                version.code(),
                version.numeroVersion(),
                version.titre(),
                version.questions().stream().map(this::versQuestion).toList());
    }

    private QuestionADEmander versQuestion(Question question) {
        return new QuestionADEmander(question.code(), question.libelle(),
                question.texteDAide().orElse(null), question.type().name(),
                question.choix().stream()
                        .map(choix -> new OptionDeReponse(choix.code(), choix.libelle())).toList(),
                question.obligatoire(),
                question.conditionEventuelle()
                        .map(condition -> new ConditionADemander(condition.codeQuestion(),
                                List.copyOf(condition.valeursAttendues())))
                        .orElse(null));
    }
}
