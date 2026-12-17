package ca.vinaitsolution.telesoin.application.assistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.TypesDeBeneficiaireDEssai;
import ca.vinaitsolution.telesoin.domain.assistance.AssistanceIndisponible;
import ca.vinaitsolution.telesoin.domain.assistance.AssistantConversationnel;
import ca.vinaitsolution.telesoin.domain.assistance.QuestionDuDomicile;
import ca.vinaitsolution.telesoin.domain.assistance.ReponseAssistant;
import ca.vinaitsolution.telesoin.domain.education.FicheEducative;
import ca.vinaitsolution.telesoin.domain.education.RemiseFiche;
import ca.vinaitsolution.telesoin.domain.interpretation.ConsentementALAideAutomatisee;
import ca.vinaitsolution.telesoin.domain.mesure.MesureAttendue;
import ca.vinaitsolution.telesoin.domain.mesure.PlanificationMesure;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Assistant conversationnel — ce que le cas d'utilisation autorise et transmet.
 *
 * <p>Deux barrières le précèdent, et aucune ne suffit seule : le <strong>titre d'accès</strong>
 * décide qui peut lire ce dossier, le <strong>consentement à l'aide automatisée</strong> décide si
 * un traitement automatisé peut s'y appliquer. Un proche dûment consenti n'ouvre pas pour autant le
 * droit d'y faire passer un modèle — c'est l'usager qui en décide, et lui seul.
 */
@DisplayName("Poser une question à l'assistant")
class PoserUneQuestionTest {

    private static final IdentifiantEtablissement CIUSSS =
            IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");

    /** Retient ce qu'on lui a transmis : c'est le périmètre de sortie qui est éprouvé. */
    private static final class AssistantEspion implements AssistantConversationnel {

        private QuestionDuDomicile recue;
        private boolean distant;
        private RuntimeException panne;
        private ReponseAssistant rendue;

        @Override
        public ReponseAssistant repondre(QuestionDuDomicile question) {
            this.recue = question;
            if (panne != null) {
                throw panne;
            }
            if (rendue != null) {
                return rendue;
            }
            return ReponseAssistant.appuyee("Votre mesure est à 8 h.",
                    List.of("vos mesures attendues"));
        }

        @Override
        public String signature() {
            return "assistant d'essai";
        }

        @Override
        public boolean transmetHorsDuParc() {
            return distant;
        }

        @Override
        public boolean estFondeSurUnModele() {
            return false;
        }
    }

    private AssistantEspion assistant;
    private DepotsEnMemoire.MesuresAttendues attendues;
    private DepotsEnMemoire.Education education;
    private DepotsEnMemoire.Consentements consentements;
    private DepotsEnMemoire.ConsentementsDAide consentementsDAide;
    private PoserUneQuestion poser;

    private static ContexteAutorisation usager() {
        return new ContexteAutorisation(USAGER.toString(), CIUSSS, Set.of(),
                Set.of(ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_USAGER));
    }

    private void consentir(boolean accorde, boolean distantAutorise) {
        consentementsDAide.enregistrer(new ConsentementALAideAutomatisee(USAGER, CIUSSS, accorde,
                distantAutorise, MAINTENANT.minus(Duration.ofDays(10)), "inf.tremblay", null));
    }

    private static DepotsEnMemoire.Episodes episodesOuverts() {
        DepotsEnMemoire.Episodes episodes = new DepotsEnMemoire.Episodes();
        episodes.enregistrer(EpisodeSuivi.activer(new OuvertureEpisode(USAGER, CIUSSS, "MPOC-STD", 1, null),
                MAINTENANT.minus(Duration.ofDays(30)), "pilote.clinique"));
        return episodes;
    }

    @BeforeEach
    void preparer() {
        assistant = new AssistantEspion();
        attendues = new DepotsEnMemoire.MesuresAttendues();
        education = new DepotsEnMemoire.Education();
        consentements = new DepotsEnMemoire.Consentements();
        consentementsDAide = new DepotsEnMemoire.ConsentementsDAide();

        DepotsEnMemoire.Episodes episodes = new DepotsEnMemoire.Episodes();
        episodes.enregistrer(EpisodeSuivi.activer(
                new OuvertureEpisode(USAGER, CIUSSS, "MPOC-STD", 1, null),
                MAINTENANT.minus(Duration.ofDays(30)), "pilote.clinique"));

        poser = new PoserUneQuestion(assistant, episodes, attendues, education, consentements,
                consentementsDAide, Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("sans décision de consentement consignée, l'assistant ne répond pas")
    void sansConsentement() {
        /*
         * Le silence n'est pas un consentement. C'est la même règle que pour l'aide à
         * l'interprétation, et pour la même raison : un consentement présumé est le défaut
         * qu'aucune vérification a posteriori ne rattrape — la donnée est partie.
         */
        assertThatThrownBy(() -> poser.executer(usager(), USAGER, "Quand est ma mesure ?"))
                .isInstanceOf(AccesRefuse.class)
                .hasMessageContaining("Aucune décision de consentement");
    }

    @Test
    @DisplayName("un refus de l'aide automatisée ferme l'assistant")
    void consentementRefuse() {
        consentir(false, false);

        assertThatThrownBy(() -> poser.executer(usager(), USAGER, "Quand est ma mesure ?"))
                .isInstanceOf(AccesRefuse.class)
                .hasMessageContaining("a refusé l'aide automatisée");
    }

    @Test
    @DisplayName("accepter le local et refuser le distant ferme un assistant distant")
    void refusDuDistant() {
        /*
         * Le consentement est évalué contre l'assistant *effectivement configuré*. Changer
         * d'assistant ne doit pas contourner en silence un refus déjà exprimé : c'est toute la
         * raison pour laquelle l'assistant déclare lui-même ce qu'il fait sortir.
         */
        consentir(true, false);
        assistant.distant = true;

        assertThatThrownBy(() -> poser.executer(usager(), USAGER, "Quand est ma mesure ?"))
                .isInstanceOf(AccesRefuse.class)
                .hasMessageContaining("sortent de l'établissement");
    }

    @Test
    @DisplayName("un proche sans consentement d'accès n'atteint pas l'assistant")
    void procheSansTitre() {
        // Le consentement à l'aide ne remplace pas le titre d'accès : ce sont deux décisions, et
        // l'assistant exige les deux.
        consentir(true, true);
        ContexteAutorisation proche = new ContexteAutorisation("proche.inconnu", CIUSSS, Set.of(),
                Set.of(ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_PROCHE));

        assertThatThrownBy(() -> poser.executer(proche, USAGER, "Quand est sa mesure ?"))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("ce qui part à l'assistant se limite aux attentes et aux fiches remises")
    void perimetreDeSortie() {
        /*
         * Le périmètre se lit dans un seul endroit, et ce test l'y épingle. Ni valeurs de mesures,
         * ni alertes, ni problèmes de santé : la question à laquelle cet assistant répond est
         * « qu'attend-on de moi », non « comment vais-je ». Lui donner les valeurs l'inviterait à
         * les commenter, et commenter une saturation est un acte clinique que personne n'a relu.
         */
        consentir(true, false);
        attendues.enregistrer(MesureAttendue.planifier(new PlanificationMesure(USAGER, CIUSSS,
                Parametre.SATURATION_OXYGENE, MAINTENANT.plus(Duration.ofHours(2)),
                Duration.ofHours(2), 1)));
        education.publierFiche(new FicheEducative("MPOC-SOUFFLE", 2, CIUSSS,
                "Mieux respirer au quotidien", "Résumé", "Contenu de la version 2", "fr",
                MAINTENANT.minus(Duration.ofDays(20)), "pilote.clinique"));
        education.enregistrerRemise(new RemiseFiche(UUID.randomUUID(), USAGER, CIUSSS,
                "MPOC-SOUFFLE", 2, "inf.tremblay", MAINTENANT.minus(Duration.ofDays(5)), null));

        poser.executer(usager(), USAGER, "Quand est ma prochaine mesure ?");

        assertThat(assistant.recue.dossier())
                .extracting(QuestionDuDomicile.ElementDuDossier::source)
                .containsExactlyInAnyOrder("vos mesures attendues",
                        "la fiche « Mieux respirer au quotidien » qui vous a été remise");
        assertThat(assistant.recue.codeProtocole()).isEqualTo("MPOC-STD");
        assertThat(assistant.recue.roleDuDemandeur()).isEqualTo("la personne suivie elle-même");
    }

    @Test
    @DisplayName("aucun identifiant direct ne franchit la frontière")
    void aucunIdentifiantDirect() {
        // Un modèle distant reçoit des renseignements de santé — c'est ce que le consentement
        // autorise — mais jamais de quoi les rattacher à une personne.
        consentir(true, true);
        assistant.distant = true;
        attendues.enregistrer(MesureAttendue.planifier(new PlanificationMesure(USAGER, CIUSSS,
                Parametre.SATURATION_OXYGENE, MAINTENANT.plus(Duration.ofHours(2)),
                Duration.ofHours(2), 1)));

        poser.executer(usager(), USAGER, "Quand est ma prochaine mesure ?");

        String toutCeQuiSort = assistant.recue.question() + assistant.recue.codeProtocole()
                + assistant.recue.roleDuDemandeur()
                + assistant.recue.dossier().stream()
                        .map(element -> element.source() + element.contenu())
                        .reduce("", String::concat);

        assertThat(toutCeQuiSort).doesNotContain(USAGER.toString()).doesNotContain("11111111");
    }

    @Test
    @DisplayName("la fiche est citée dans la version remise, non dans la version courante")
    void versionRemise() {
        /*
         * Une personne à qui l'on a remis la version 2 d'une consigne d'oxygénothérapie doit
         * s'entendre répondre ce que disait la version 2. Lui citer la version 4, publiée depuis,
         * lui ferait suivre une consigne qu'on ne lui a jamais donnée.
         */
        consentir(true, false);
        education.publierFiche(new FicheEducative("MPOC-SOUFFLE", 2, CIUSSS, "Consigne",
                "Résumé v2", "Ce que disait la version 2", "fr",
                MAINTENANT.minus(Duration.ofDays(60)), "pilote.clinique"));
        education.publierFiche(new FicheEducative("MPOC-SOUFFLE", 4, CIUSSS, "Consigne",
                "Résumé v4", "Ce que dit la version 4", "fr",
                MAINTENANT.minus(Duration.ofDays(2)), "pilote.clinique"));
        education.enregistrerRemise(new RemiseFiche(UUID.randomUUID(), USAGER, CIUSSS,
                "MPOC-SOUFFLE", 2, "inf.tremblay", MAINTENANT.minus(Duration.ofDays(50)), null));

        poser.executer(usager(), USAGER, "Que disait la fiche ?");

        assertThat(assistant.recue.dossier())
                .extracting(QuestionDuDomicile.ElementDuDossier::contenu)
                .containsExactly("Ce que disait la version 2");
    }

    @Test
    @DisplayName("la réponse rendue porte la signature de l'assistant qui l'a écrite")
    void signatureRendue() {
        // Personne ne doit s'y tromper : la réponse vient d'une aide automatisée, et l'écran le dit
        // à côté du texte, non dans une mention légale que personne ne lit.
        consentir(true, false);

        PoserUneQuestion.VueReponse vue = poser.executer(usager(), USAGER, "Quand ?");

        assertThat(vue.signature()).isEqualTo("assistant d'essai");
        assertThat(vue.texte()).isEqualTo("Votre mesure est à 8 h.");
        assertThat(vue.sources()).containsExactly("vos mesures attendues");
        assertThat(vue.orienteVersLEquipe()).isFalse();
    }

    @Test
    @DisplayName("une question de santé part à l'équipe dans les mots de la personne, jamais dans ceux du modèle")
    void messageALEquipeDeLaPersonne() {
        // Le brouillon d'un modèle peut prêter à la personne une réassurance qu'elle n'a pas écrite :
        // l'équipe le lirait comme venant d'elle.
        consentir(true, false);
        assistant.rendue = ReponseAssistant.versLEquipe("Votre équipe est mieux placée pour répondre.",
                "La question touche votre état de santé.",
                "Selon les mesures, vous n'êtes pas en danger.");

        PoserUneQuestion.VueReponse vue = poser.executer(usager(), USAGER,
                "Je suis essoufflée depuis ce matin, est-ce normal ?");

        assertThat(vue.orienteVersLEquipe()).isTrue();
        assertThat(vue.motifDOrientation()).isEqualTo("La question touche votre état de santé.");
        assertThat(vue.messageProposeALEquipe())
                .isEqualTo("Je suis essoufflée depuis ce matin, est-ce normal ?");
    }

    @Test
    @DisplayName("une réponse appuyée sur le dossier ne propose aucun message à l'équipe")
    void aucunMessageSansOrientation() {
        consentir(true, false);

        assertThat(poser.executer(usager(), USAGER, "Quand ?").messageProposeALEquipe()).isNull();
    }

    @Test
    @DisplayName("ADR-0027 : un modèle retenu sans autorisation écrite ne répond pas, et rien ne lui est transmis")
    void modeleSansAutorisation() {
        consentir(true, true);
        ca.vinaitsolution.telesoin.domain.plateforme.DepotAutorisationsIa registreVide =
                new ca.vinaitsolution.telesoin.domain.plateforme.DepotAutorisationsIa() {
                    @Override
                    public ca.vinaitsolution.telesoin.domain.plateforme.RegistreDesAutorisationsIa de(
                            ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement etablissement) {
                        return ca.vinaitsolution.telesoin.domain.plateforme.RegistreDesAutorisationsIa.vide(etablissement);
                    }

                    @Override
                    public void inscrire(ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement etablissement,
                                         ca.vinaitsolution.telesoin.domain.plateforme.AutorisationIa autorisation) {
                        throw new UnsupportedOperationException();
                    }

                    @Override
                    public void ajouterDecision(java.util.UUID autorisation,
                                                ca.vinaitsolution.telesoin.domain.plateforme.DecisionDeLOrganisme d) {
                        throw new UnsupportedOperationException();
                    }
                };
        DepotsEnMemoire.Episodes episodes = new DepotsEnMemoire.Episodes();
        episodes.enregistrer(EpisodeSuivi.activer(new OuvertureEpisode(USAGER, CIUSSS, "MPOC-STD", 1, null),
                MAINTENANT.minus(Duration.ofDays(30)), "pilote.clinique"));
        PoserUneQuestion parUnModele = new PoserUneQuestion(
                ca.vinaitsolution.telesoin.application.plateforme.MoteursDIa.unique("assistant", assistant,
                        espion -> new ca.vinaitsolution.telesoin.domain.plateforme.MoteurDIa("assistant-essai",
                                espion.signature(), "Fournisseur d'essai (fictif)",
                                new ca.vinaitsolution.telesoin.domain.plateforme.LieuDeTraitement("CA", "Essai"),
                                true, true),
                        registreVide, etablissement -> Clock.fixed(MAINTENANT, ZoneOffset.UTC)),
                episodes, attendues, education, consentements, consentementsDAide,
                etablissement -> Clock.fixed(MAINTENANT, ZoneOffset.UTC));

        assertThatThrownBy(() -> parUnModele.executer(usager(), USAGER, "Quand est ma mesure ?"))
                .isInstanceOf(ca.vinaitsolution.telesoin.domain.plateforme.AutorisationIaRequise.class)
                .hasMessageStartingWith(PoserUneQuestion.USAGE_REFUSE)
                .hasMessageContaining("aucune autorisation écrite");
        assertThat(assistant.recue).as("aucune donnée assemblée ni transmise").isNull();
    }

    @Test
    @DisplayName("sans suivi ouvert, l'assistant ne répond pas : il n'y a pas de dossier")
    void sansSuiviOuvert() {
        // Le consentement peut survivre à la fin du suivi. Répondre quand même ferait parler d'un
        // dossier clos comme s'il était en cours.
        consentir(true, false);
        PoserUneQuestion sansEpisode = new PoserUneQuestion(assistant, new DepotsEnMemoire.Episodes(),
                attendues, education, consentements, consentementsDAide,
                Clock.fixed(MAINTENANT, ZoneOffset.UTC));

        assertThatThrownBy(() -> sansEpisode.executer(usager(), USAGER, "Quand ?"))
                .isInstanceOf(AccesRefuse.class)
                .hasMessageContaining("Aucun suivi ouvert");
    }

    @Test
    @DisplayName("le rôle du demandeur est transmis, parce qu'il change le ton, non le droit")
    void roleTransmis() {
        /*
         * « Votre mesure » et « sa mesure » ne s'adressent pas à la même personne. Le droit, lui,
         * a déjà été tranché plus haut par le titre d'accès : ce champ ne rouvre rien.
         */
        consentir(true, false);
        consentements.enregistrer(
                ca.vinaitsolution.telesoin.domain.consentement.Consentement.accorder(USAGER, CIUSSS,
                        new ca.vinaitsolution.telesoin.domain.consentement.Consentement.Beneficiaire(
                                "proche.demonstration",
                                TypesDeBeneficiaireDEssai.PROCHE_AIDANT,
                                ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement
                                        .consultationSeule()),
                        MAINTENANT.minus(Duration.ofDays(5)), "agent.inscription"));

        ContexteAutorisation proche = new ContexteAutorisation("proche.demonstration", CIUSSS,
                Set.of(), Set.of(ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_PROCHE));

        poser.executer(proche, USAGER, "Quand est sa mesure ?");

        assertThat(assistant.recue.roleDuDemandeur()).isEqualTo("un proche aidant qui l'accompagne");
    }

    @Test
    @DisplayName("le dossier d'un autre établissement est refusé, même si le dépôt le rend")
    void episodeEtranger() {
        /*
         * Seconde barrière, éprouvée avec un dépôt qui fuit : la première — le filtre du dépôt —
         * ne peut pas se vérifier elle-même.
         */
        consentir(true, false);
        IdentifiantEtablissement ailleurs = IdentifiantEtablissement.abitibiTemiscamingue();
        EpisodeSuivi etranger = EpisodeSuivi.activer(
                new OuvertureEpisode(USAGER, ailleurs, "MPOC-ABI", 1, null),
                MAINTENANT.minus(Duration.ofDays(10)), "pilote.abitibi");

        PoserUneQuestion surUnDepotQuiFuit = new PoserUneQuestion(assistant,
                new DepotsEnMemoire.Episodes() {
                    @Override
                    public java.util.Optional<EpisodeSuivi> episodeOuvertDe(
                            ContexteAutorisation contexte, IdentifiantUsager usager) {
                        return java.util.Optional.of(etranger);
                    }
                },
                attendues, education, consentements, consentementsDAide,
                Clock.fixed(MAINTENANT, ZoneOffset.UTC));

        assertThatThrownBy(() -> surUnDepotQuiFuit.executer(usager(), USAGER, "Quand ?"))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("une occurrence déjà passée est signalée comme telle")
    void occurrencePassee() {
        // « Attendue à 8 h » et « attendue à 8 h, déjà passée » n'appellent pas la même réponse.
        consentir(true, false);
        attendues.enregistrer(MesureAttendue.planifier(new PlanificationMesure(USAGER, CIUSSS,
                Parametre.SATURATION_OXYGENE, MAINTENANT.minus(Duration.ofDays(1)),
                Duration.ofHours(2), 1)));

        poser.executer(usager(), USAGER, "Quand ?");

        assertThat(assistant.recue.dossier())
                .singleElement()
                .extracting(QuestionDuDomicile.ElementDuDossier::contenu)
                .asString()
                .contains("déjà passée");
    }

    @Test
    @DisplayName("l'échéance se dit en français, à l'heure de l'établissement, jamais en instant universel")
    void echeanceEnClair() {
        // 15 h en temps universel, c'est 10 h à Québec : l'instant brut donnait une heure fausse, en chiffres ISO.
        consentir(true, false);
        attendues.enregistrer(MesureAttendue.planifier(new PlanificationMesure(USAGER, CIUSSS,
                Parametre.SATURATION_OXYGENE, Instant.parse("2027-11-15T15:00:00Z"), Duration.ofHours(2), 1)));
        PoserUneQuestion aQuebec = new PoserUneQuestion(assistant, episodesOuverts(), attendues, education,
                consentements, consentementsDAide, Clock.fixed(MAINTENANT, java.time.ZoneId.of("America/Toronto")));

        aQuebec.executer(usager(), USAGER, "Quand ?");

        assertThat(assistant.recue.dossier()).singleElement()
                .extracting(QuestionDuDomicile.ElementDuDossier::contenu).asString()
                .isEqualTo("Saturation en oxygène, attendue le lundi 15 novembre à 10 h 00");
    }

    @Test
    @DisplayName("une mesure non prise reste dans ce qui est attendu, elle ne disparaît pas")
    void mesureNonPriseRetenue() {
        /*
         * « Non prise » n'est pas « annulée ». Une personne qui a manqué sa mesure d'hier doit
         * pouvoir se l'entendre rappeler ; la retirer de ce qui est attendu ferait répondre « rien
         * à faire » à quelqu'un qui a justement quelque chose à rattraper.
         */
        consentir(true, false);
        attendues.enregistrer(MesureAttendue.reconstituer(UUID.randomUUID(),
                new PlanificationMesure(USAGER, CIUSSS, Parametre.SATURATION_OXYGENE,
                        MAINTENANT.minus(Duration.ofDays(1)), Duration.ofHours(2), 1),
                new ca.vinaitsolution.telesoin.domain.mesure.EtatPersisteOccurrence(
                        ca.vinaitsolution.telesoin.domain.mesure.StatutMesureAttendue.NON_PRISE,
                        null, null, null)));

        poser.executer(usager(), USAGER, "Ai-je quelque chose à rattraper ?");

        assertThat(assistant.recue.dossier()).hasSize(1);
    }

    @Test
    @DisplayName("le personnel d'un milieu de vie est nommé pour ce qu'il est")
    void roleMilieuDeVie() {
        consentir(true, false);
        consentements.enregistrer(
                ca.vinaitsolution.telesoin.domain.consentement.Consentement.accorder(USAGER, CIUSSS,
                        new ca.vinaitsolution.telesoin.domain.consentement.Consentement.Beneficiaire(
                                "rpa.demonstration",
                                TypesDeBeneficiaireDEssai.PERSONNEL_MILIEU_VIE,
                                ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement
                                        .consultationSeule()),
                        MAINTENANT.minus(Duration.ofDays(5)), "agent.inscription"));

        ContexteAutorisation milieu = new ContexteAutorisation("rpa.demonstration", CIUSSS,
                Set.of(), Set.of(ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_MILIEU_VIE));

        poser.executer(milieu, USAGER, "Qu'attend-on d'elle ?");

        assertThat(assistant.recue.roleDuDemandeur()).isEqualTo("le personnel de son milieu de vie");
    }

    @Test
    @DisplayName("une panne de l'assistant remonte telle quelle, sans réponse inventée")
    void panneRemontee() {
        // L'écran dira que le service manque et proposera d'écrire à l'équipe. Rattraper avec un
        // autre assistant afficherait une signature qui ne correspond pas à ce qui a répondu.
        consentir(true, false);
        assistant.panne = new AssistanceIndisponible("modèle injoignable");

        assertThatThrownBy(() -> poser.executer(usager(), USAGER, "Quand ?"))
                .isInstanceOf(AssistanceIndisponible.class);
    }
}
