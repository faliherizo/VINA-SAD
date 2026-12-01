package ca.vinaitsolution.telesoin.application.assistance;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.assistance.AssistanceIndisponible;
import ca.vinaitsolution.telesoin.application.plateforme.MoteursDIa;
import ca.vinaitsolution.telesoin.domain.assistance.AssistantConversationnel;
import ca.vinaitsolution.telesoin.domain.plateforme.LieuDeTraitement;
import ca.vinaitsolution.telesoin.domain.plateforme.MoteurDIa;
import ca.vinaitsolution.telesoin.domain.assistance.QuestionDuDomicile;
import ca.vinaitsolution.telesoin.domain.assistance.QuestionDuDomicile.ElementDuDossier;
import ca.vinaitsolution.telesoin.domain.assistance.ReponseAssistant;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.education.DepotEducation;
import ca.vinaitsolution.telesoin.domain.education.RemiseFiche;
import ca.vinaitsolution.telesoin.domain.interpretation.ConsentementALAideAutomatisee;
import ca.vinaitsolution.telesoin.domain.interpretation.DepotConsentementsDAideAutomatisee;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.mesure.DepotMesuresAttendues;
import ca.vinaitsolution.telesoin.domain.mesure.MesureAttendue;
import ca.vinaitsolution.telesoin.domain.mesure.StatutMesureAttendue;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.ProtocoleDuSuivi;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Assistant conversationnel du domicile — section 10.6 de l'avis.
 *
 * <p>Il répond à ce qu'une personne se demande en ouvrant son application : quand est ma prochaine
 * mesure, qu'est-ce que mon équipe m'a écrit, que disait la fiche qu'on m'a remise. Rien de plus.
 * Tout ce qui touche à son état va à l'équipe, avec un message déjà rédigé pour qu'elle n'ait pas à
 * le retaper.
 *
 * <p><strong>Ce que ce cas d'utilisation assemble est exactement ce qui peut sortir de la
 * plateforme.</strong> L'adaptateur ne connaît aucun dépôt : il ne peut pas aller chercher ce qu'on
 * ne lui donne pas. Le périmètre se lit donc ici, dans une seule méthode, plutôt que d'être réparti
 * entre un port et son implantation.
 *
 * <p>Deux barrières précèdent l'assemblage, et aucune ne suffit seule : le <strong>titre d'accès au
 * dossier</strong>, qui décide si cette personne peut lire ce dossier-là, et le
 * <strong>consentement à l'aide automatisée</strong>, qui décide si un traitement automatisé peut
 * s'y appliquer. Un proche dûment consenti n'ouvre pas pour autant le droit d'y faire passer un
 * modèle ; c'est l'usager qui en décide, et lui seul.
 */
public class PoserUneQuestion {

    /** Occurrences examinées pour dire « votre prochaine mesure » : au-delà, c'est de l'historique. */
    private static final int OCCURRENCES_EXAMINEES = 20;

    /** Fiches citables : les dernières remises, celles dont la personne se souvient. */
    private static final int FICHES_EXAMINEES = 10;

    /** Dit à la personne qui pose sa question, devant la raison que le registre donne. */
    static final String USAGE_REFUSE = "L'assistant retenu par l'établissement est un modèle d'intelligence "
            + "artificielle, et il ne peut pas répondre ici";

    private final MoteursDIa<AssistantConversationnel> assistants;
    private final DepotEpisodesSuivi depotEpisodes;
    private final DepotMesuresAttendues depotMesuresAttendues;
    private final DepotEducation depotEducation;
    private final DepotConsentements depotConsentements;
    private final DepotConsentementsDAideAutomatisee depotConsentementsDAide;
    private final Clock horloge;

    /** Un seul assistant, que tout établissement emploie : ce qu'il déclare de lui-même décide de la garde. */
    public PoserUneQuestion(AssistantConversationnel assistant, DepotEpisodesSuivi depotEpisodes,
                            DepotMesuresAttendues depotMesuresAttendues,
                            DepotEducation depotEducation, DepotConsentements depotConsentements,
                            DepotConsentementsDAideAutomatisee depotConsentementsDAide,
                            Clock horloge) {
        this(MoteursDIa.unique("assistant", assistant, PoserUneQuestion::decrire, null, etablissement -> horloge),
                depotEpisodes, depotMesuresAttendues, depotEducation, depotConsentements, depotConsentementsDAide,
                horloge);
    }

    /**
     * @param assistants les assistants offerts; chaque établissement emploie celui qu'il a retenu (ADR-0027)
     */
    public PoserUneQuestion(MoteursDIa<AssistantConversationnel> assistants, DepotEpisodesSuivi depotEpisodes,
                            DepotMesuresAttendues depotMesuresAttendues,
                            DepotEducation depotEducation, DepotConsentements depotConsentements,
                            DepotConsentementsDAideAutomatisee depotConsentementsDAide,
                            Clock horloge) {
        this.assistants = assistants;
        this.depotEpisodes = depotEpisodes;
        this.depotMesuresAttendues = depotMesuresAttendues;
        this.depotEducation = depotEducation;
        this.depotConsentements = depotConsentements;
        this.depotConsentementsDAide = depotConsentementsDAide;
        this.horloge = horloge;
    }

    /** Ce que l'écran affiche : la réponse, sa provenance, et qui l'a rédigée. */
    public record VueReponse(String texte, List<String> sources, boolean orienteVersLEquipe,
                             String motifDOrientation, String messageProposeALEquipe,
                             String signature) {
    }

    @Journalise(ActeJournalise.POSER_UNE_QUESTION)
    public VueReponse executer(ContexteAutorisation contexte, IdentifiantUsager usager,
                               String question) {
        Instant maintenant = horloge.instant();

        AccesAuDossier.exiger(contexte, usager, AccesAuDossier.Action.CONSULTER,
                depotConsentements.dontBeneficie(contexte.identifiantUtilisateur()), maintenant);
        AssistantConversationnel assistant = assistants.exigerPour(contexte.etablissement(), USAGE_REFUSE);
        exigerLeConsentementALAide(contexte, usager, assistant);

        EpisodeSuivi episode = depotEpisodes.episodeOuvertDe(contexte, usager)
                .orElseThrow(() -> new AccesRefuse("refus.application.assistance.aucun-suivi-ouvert-dossier-lequel-repondre",
                        "Aucun suivi ouvert : il n'y a pas de dossier sur lequel répondre."));
        contexte.exigerMemeEtablissement(episode.etablissement());

        ReponseAssistant reponse = assistant.repondre(new QuestionDuDomicile(question,
                episode.protocole().map(ProtocoleDuSuivi::code).orElse(null), roleDuDemandeur(contexte),
                assemblerLeDossier(contexte, usager, maintenant), maintenant));

        return new VueReponse(reponse.texte(), reponse.sources(), reponse.orienteVersLEquipe(),
                reponse.motifDOrientation(), reponse.messageProposeALEquipe(),
                assistant.signature());
    }

    /**
     * Ce que l'assistant reçoit du dossier — et rien d'autre.
     *
     * <p>Volontairement étroit. Ni valeurs de mesures, ni alertes, ni problèmes de santé : la
     * question à laquelle cet assistant répond est « qu'est-ce qu'on attend de moi », non « comment
     * vais-je ». Lui donner les valeurs l'inviterait à les commenter, et commenter une saturation
     * est un acte clinique que personne n'a relu.
     */
    private List<ElementDuDossier> assemblerLeDossier(ContexteAutorisation contexte,
                                                      IdentifiantUsager usager, Instant maintenant) {
        List<ElementDuDossier> elements = new ArrayList<>();

        depotMesuresAttendues.recentesDe(contexte, usager, OCCURRENCES_EXAMINEES).stream()
                .filter(occurrence -> occurrence.statut() == StatutMesureAttendue.PLANIFIEE
                        || occurrence.statut() == StatutMesureAttendue.NON_PRISE)
                .sorted(Comparator.comparing(MesureAttendue::echeance))
                .forEach(occurrence -> elements.add(new ElementDuDossier(
                        "vos mesures attendues",
                        "%s, attendue le %s%s".formatted(
                                occurrence.parametre().libelle(),
                                occurrence.echeance(),
                                maintenant.isAfter(occurrence.fenetre().fin())
                                        ? " — déjà passée" : ""))));

        /*
         * La fiche est relue dans la version *remise*, non dans la version courante.
         *
         * C'est tout l'intérêt d'avoir consigné le numéro de version au moment de la remise : une
         * personne à qui l'on a remis la version 2 d'une consigne d'oxygénothérapie doit s'entendre
         * répondre ce que disait la version 2. Lui citer la version 4, publiée depuis, lui ferait
         * suivre une consigne qu'on ne lui a jamais donnée.
         */
        depotEducation.remisesDe(contexte, usager).stream()
                .sorted(Comparator.comparing(RemiseFiche::remiseA).reversed())
                .limit(FICHES_EXAMINEES)
                .forEach(remise -> depotEducation
                        .fiche(contexte, remise.codeFiche(), remise.numeroVersion())
                        .ifPresent(fiche -> elements.add(new ElementDuDossier(
                                "la fiche « %s » qui vous a été remise".formatted(fiche.titre()),
                                fiche.contenu()))));

        return elements;
    }

    /** Le rôle oriente le ton, non le droit : celui-ci a déjà été tranché plus haut. */
    private String roleDuDemandeur(ContexteAutorisation contexte) {
        if (contexte.possede(Role.ROLE_TS_USAGER)) {
            return "la personne suivie elle-même";
        }
        if (contexte.possede(Role.ROLE_TS_PROCHE)) {
            return "un proche aidant qui l'accompagne";
        }
        if (contexte.possede(Role.ROLE_TS_MILIEU_VIE)) {
            return "le personnel de son milieu de vie";
        }
        return "une personne soignante";
    }

    /**
     * Le consentement est évalué contre l'assistant effectivement configuré.
     *
     * <p>Même règle que pour l'aide à l'interprétation, et pour la même raison : une personne peut
     * accepter un traitement local et refuser que ses données quittent l'établissement. Changer
     * d'assistant ne doit pas contourner ce refus en silence.
     */
    private void exigerLeConsentementALAide(ContexteAutorisation contexte, IdentifiantUsager usager,
                                            AssistantConversationnel assistant) {
        Optional<ConsentementALAideAutomatisee> decision =
                depotConsentementsDAide.pour(contexte, usager);
        if (decision.isEmpty()) {
            throw new AccesRefuse("refus.application.assistance.aucune-decision-consentement-aide-automatisee-consignee-personne",
                    "Aucune décision de consentement à l'aide automatisée n'est consignée pour "
                            + "cette personne. L'assistant ne répond pas sans elle.");
        }
        if (!decision.get().autorise(assistant.transmetHorsDuParc())) {
            throw assistant.transmetHorsDuParc() && decision.get().accorde()
                    ? new AccesRefuse("refus.application.assistance.aide-acceptee-sans-sortie-des-donnees",
                    "Cette personne accepte une aide automatisée, mais refuse que ses données "
                            + "sortent de l'établissement. L'assistant retenu transmet hors du "
                            + "parc : il ne répond pas.")
                    : new AccesRefuse("refus.application.assistance.aide-automatisee-refusee",
                    "Cette personne a refusé l'aide automatisée sur son dossier.");
        }
    }

    private static MoteurDIa decrire(AssistantConversationnel assistant) {
        return new MoteurDIa("assistant-unique", assistant.signature(), "plateforme",
                LieuDeTraitement.dansLaPlateforme(), assistant.estFondeSurUnModele(), assistant.transmetHorsDuParc());
    }
}
