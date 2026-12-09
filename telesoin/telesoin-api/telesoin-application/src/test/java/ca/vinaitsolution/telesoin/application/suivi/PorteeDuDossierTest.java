package ca.vinaitsolution.telesoin.application.suivi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.communication.ConsulterMaMessagerie;
import ca.vinaitsolution.telesoin.application.communication.MessagerieAvecLUsager;
import ca.vinaitsolution.telesoin.application.dossier.VoletsDuTelesuivi;
import ca.vinaitsolution.telesoin.application.rappel.ConsulterMesRappels;
import ca.vinaitsolution.telesoin.application.rappel.HoraireDesRappels;
import ca.vinaitsolution.telesoin.application.communication.PasserUnAppel;
import ca.vinaitsolution.telesoin.application.communication.EchangerDesMessages;
import ca.vinaitsolution.telesoin.application.doubles.CyclesDeVieDEssai;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.TypesDeBeneficiaireDEssai;
import ca.vinaitsolution.telesoin.application.education.GererLeContenuEducatif;
import ca.vinaitsolution.telesoin.application.espaceusager.SaisirMesureParUsager;
import ca.vinaitsolution.telesoin.application.interpretation.ConsulterLesSyntheses;
import ca.vinaitsolution.telesoin.application.interpretation.InterpreterLeDossier;
import ca.vinaitsolution.telesoin.application.interpretation.RedacteurSousAutorisation;
import ca.vinaitsolution.telesoin.application.interpretation.RetenirUneRecommandation;
import ca.vinaitsolution.telesoin.application.interpretation.StatuerUneSynthese;
import ca.vinaitsolution.telesoin.application.intervention.DocumenterUneIntervention;
import ca.vinaitsolution.telesoin.application.mesure.EnregistrerMesureRecue;
import ca.vinaitsolution.telesoin.application.organisation.PorteeDesEquipes;
import ca.vinaitsolution.telesoin.application.sante.ConsulterLaChronologie;
import ca.vinaitsolution.telesoin.application.sante.ConsulterLeDossierDeSante;
import ca.vinaitsolution.telesoin.application.sante.ResumerLeDossierDeSante;
import ca.vinaitsolution.telesoin.application.sante.TenirLaListeDesProblemes;
import ca.vinaitsolution.telesoin.application.sante.TenirLeProfilMedicamenteux;
import ca.vinaitsolution.telesoin.application.sante.TenirLesAllergies;
import ca.vinaitsolution.telesoin.application.sante.TenirLesConsultations;
import ca.vinaitsolution.telesoin.domain.communication.Message;
import ca.vinaitsolution.telesoin.domain.communication.SessionAppel;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.interpretation.ConsentementALAideAutomatisee;
import ca.vinaitsolution.telesoin.domain.interpretation.DonneesAInterpreter;
import ca.vinaitsolution.telesoin.domain.interpretation.InterpreteClinique;
import ca.vinaitsolution.telesoin.domain.interpretation.NiveauDePreoccupation;
import ca.vinaitsolution.telesoin.domain.interpretation.Observation;
import ca.vinaitsolution.telesoin.domain.interpretation.RevueProfessionnelle;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.InscriptionsDesUsagers;
import ca.vinaitsolution.telesoin.domain.partage.UsagerHorsDeLEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.UsagerInscrit;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * FONC-T01 — portée d'équipe sur les autres lectures du dossier d'un usager : santé, chronologie,
 * notes d'intervention, messagerie, rappels, appels, éducation, aide à l'interprétation.
 *
 * <p>Chaque lecture est éprouvée sur les quatre mêmes usagers : celui de l'équipe de la personne (lu),
 * celui d'une autre équipe (refusé, ou absent de la liste et de ses compteurs), celui qu'aucune équipe
 * ne suit et celui sans suivi ouvert (fermés au rôle d'équipe). Le même rôle à la portée de
 * l'établissement lit tout, comme avant.
 */
@DisplayName("Dossier d'un usager — portée d'équipe (FONC-T01)")
class PorteeDuDossierTest {

    private static final Instant MAINTENANT = Instant.parse("2026-11-18T15:00:00Z");
    private static final Clock HORLOGE = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
    private static final IdentifiantEtablissement CAPITALE = new IdentifiantEtablissement("SQ-CN");
    private static final IdentifiantEquipe EST = new IdentifiantEquipe(UUID.randomUUID());
    private static final IdentifiantEquipe OUEST = new IdentifiantEquipe(UUID.randomUUID());
    private static final IdentifiantUsager DE_L_EST = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantUsager DE_L_OUEST = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantUsager SANS_EQUIPE = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantUsager SANS_SUIVI = new IdentifiantUsager(UUID.randomUUID());
    private static final List<IdentifiantUsager> HORS_DE_SES_EQUIPES = List.of(DE_L_OUEST, SANS_EQUIPE, SANS_SUIVI);
    /** Un autre établissement, dont la personne n'a pas l'usager inscrit (C-2026-006). */
    private static final IdentifiantEtablissement ABITIBI = new IdentifiantEtablissement("SQ-AT");
    private static final IdentifiantUsager INCONNU = new IdentifiantUsager(UUID.randomUUID());
    /** Les quatre usagers sont inscrits dans la Capitale, et nulle part ailleurs. */
    private static final InscriptionsDesUsagers INSCRIPTIONS = (contexte, usager) ->
            contexte.etablissement().equals(CAPITALE) && !usager.equals(INCONNU);

    private static final String CONSULTER = "dossier-sante.dossier.consulter";
    private static final String CONSIGNER = "dossier-sante.dossier.consigner";
    private static final String ALLERGIES = "dossier-sante.allergies.consigner";
    private static final DocumenterUneIntervention.Rectification RECTIFIEE =
            new DocumenterUneIntervention.Rectification("Rectifiée", "Erreur de saisie");
    private static final String LIRE_LES_SYNTHESES = "telesurveillance.interpretations.consulter";
    private static final String STATUER = "telesurveillance.interpretations.statuer";
    private static final String MESSAGES = "communication.messages.echanger";
    private static final String REMETTRE = "education.fiches.remettre";
    private static final Set<String> PERMISSIONS = Set.of(CONSULTER, CONSIGNER, ALLERGIES, LIRE_LES_SYNTHESES, STATUER,
            MESSAGES, REMETTRE);

    private final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    private DepotsEnMemoire.Episodes episodes;
    private DepotsEnMemoire.Consentements consentements;
    private DepotsEnMemoire.Syntheses syntheses;
    private DepotsEnMemoire.Communication communication;
    private PorteeDesEquipes equipes;
    private PorteeDuDossier portee;
    private final List<IdentifiantUsager> bornesLues = new java.util.ArrayList<>();

    @BeforeEach
    void preparer() {
        episodes = new DepotsEnMemoire.Episodes();
        consentements = new DepotsEnMemoire.Consentements();
        syntheses = new DepotsEnMemoire.Syntheses(episodes);
        communication = new DepotsEnMemoire.Communication(episodes);
        DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
        organisation.enregistrerEquipe(Equipe.constituer(EST, CAPITALE, "PS-EST", "Équipe Est", Set.of("parc.roy")));
        organisation.enregistrerEquipe(Equipe.constituer(OUEST, CAPITALE, "PS-OUEST", "Équipe Ouest",
                Set.of("parc.ly")));
        equipes = new PorteeDesEquipes(organisation);
        portee = new PorteeDuDossier(equipes, new PorteeDuDossier.Registres(episodes, consentements, INSCRIPTIONS),
                (contexte, usager) -> bornesLues.add(usager), HORLOGE);

        suivre(DE_L_EST, EST);
        suivre(DE_L_OUEST, OUEST);
        suivre(SANS_EQUIPE, null);
    }

    private void suivre(IdentifiantUsager usager, IdentifiantEquipe equipe) {
        episodes.enregistrer(EpisodeSuivi.activer(new OuvertureEpisode(usager, CAPITALE, "MPOC-STD", 1, equipe),
                MAINTENANT.minus(Duration.ofDays(10)), "pilote"));
    }

    /** Une personne qui tient les permissions du dossier d'un rôle personnalisé, limité ou non à ses équipes. */
    private static ContexteAutorisation personnalise(boolean limiteALEquipe) {
        ContexteAutorisation resolu = new ContexteAutorisation("parc.roy", CAPITALE, Set.of(), Set.of(Role.ROLE_TS_PARC))
                .avecPermissions(PERMISSIONS);
        return limiteALEquipe ? resolu.avecPortee(PERMISSIONS) : resolu;
    }

    private static ContexteAutorisation dEquipe() {
        return personnalise(true);
    }

    private static ContexteAutorisation dEtablissement() {
        return personnalise(false);
    }

    /** La lecture s'ouvre sur l'usager de son équipe, se ferme sur les autres; à l'établissement, tout s'ouvre. */
    private static void decide(Consumer<ContexteAutorisationEtUsager> lecture) {
        assertThatCode(() -> lecture.accept(new ContexteAutorisationEtUsager(dEquipe(), DE_L_EST)))
                .doesNotThrowAnyException();
        for (IdentifiantUsager ailleurs : HORS_DE_SES_EQUIPES) {
            assertThatThrownBy(() -> lecture.accept(new ContexteAutorisationEtUsager(dEquipe(), ailleurs)))
                    .as("usager %s", ailleurs).isInstanceOf(AccesRefuse.class);
            assertThatCode(() -> lecture.accept(new ContexteAutorisationEtUsager(dEtablissement(), ailleurs)))
                    .doesNotThrowAnyException();
        }
    }

    private record ContexteAutorisationEtUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
    }

    @Nested
    @DisplayName("La borne territoriale (US-600, ADR-0197)")
    class LaBorneTerritoriale {

        @Test
        @DisplayName("elle s'ajoute à la portée d'équipe, après elle, pour la lecture comme pour l'écriture")
        void apresLEquipe() {
            portee.exigerLAcces(dEquipe(), DE_L_EST, AccesAuDossier.Action.CONSULTER);
            portee.exiger(dEquipe(), CONSIGNER, DE_L_EST);
            assertThat(bornesLues).containsExactly(DE_L_EST, DE_L_EST);

            bornesLues.clear();
            assertThatThrownBy(() -> portee.exiger(dEquipe(), CONSIGNER, DE_L_OUEST)).isInstanceOf(AccesRefuse.class);
            assertThat(bornesLues).as("hors de ses équipes, le refus d'équipe passe d'abord").isEmpty();
        }

        @Test
        @DisplayName("elle ne borne pas les rôles qui s'exercent sur l'établissement entier")
        void pasALEtablissement() {
            portee.exigerLAcces(dEtablissement(), DE_L_OUEST, AccesAuDossier.Action.CONSULTER);
            portee.exiger(dEtablissement(), CONSIGNER, DE_L_OUEST);
            assertThat(bornesLues).isEmpty();
        }

        @Test
        @DisplayName("son refus remonte tel quel, motif territorial compris")
        void refus() {
            PorteeDuDossier bornee = new PorteeDuDossier(equipes,
                    new PorteeDuDossier.Registres(episodes, consentements, INSCRIPTIONS), (contexte, usager) -> {
                        throw new AccesRefuse("refus.domaine.organisation.usager-reside-hors-de-vos-territoires",
                                "cet usager réside hors de vos territoires.");
                    }, HORLOGE);

            assertThatThrownBy(() -> bornee.exigerLAcces(dEquipe(), DE_L_EST, AccesAuDossier.Action.CONSULTER))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("vos territoires");
            assertThatCode(() -> bornee.exigerLAcces(dEtablissement(), DE_L_EST, AccesAuDossier.Action.CONSULTER))
                    .doesNotThrowAnyException();
        }
    }

    @Nested
    @DisplayName("La règle")
    class LaRegle {

        @Test
        @DisplayName("le titre d'accès s'ouvre au rôle d'équipe sur les seuls usagers de ses équipes")
        void titreDAcces() {
            decide(cas -> portee.exigerLAcces(cas.contexte(), cas.usager(), AccesAuDossier.Action.CONSULTER));
            assertThatThrownBy(() -> portee.exigerLAcces(dEquipe(), DE_L_OUEST, AccesAuDossier.Action.CONSULTER))
                    .as("le refus dit pourquoi").hasMessageContaining("vos équipes");
        }

        @Test
        @DisplayName("une permission d'équipe se refuse hors de ses équipes en le disant")
        void permission() {
            portee.exiger(dEquipe(), CONSIGNER, DE_L_EST);
            portee.exiger(dEtablissement(), CONSIGNER, SANS_SUIVI);

            assertThatThrownBy(() -> portee.exiger(dEquipe(), CONSIGNER, DE_L_OUEST))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("vos équipes");
            assertThatThrownBy(() -> portee.exiger(dEquipe(), CONSIGNER, SANS_SUIVI)).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("à la portée de l'établissement, l'épisode n'est même pas lu")
        void sansLecture() {
            PorteeDuDossier sansEpisodes = new PorteeDuDossier(equipes,
                    new PorteeDuDossier.Registres((DepotEpisodesSuivi) null, consentements, INSCRIPTIONS),
                    (contexte, usager) -> bornesLues.add(usager), HORLOGE);

            assertThatCode(() -> sansEpisodes.exiger(dEtablissement(), CONSIGNER, DE_L_EST)).doesNotThrowAnyException();
            assertThatCode(() -> sansEpisodes.exigerLAcces(dEtablissement(), DE_L_EST,
                    AccesAuDossier.Action.CONSULTER)).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("l'usager lui-même et le proche consenti gardent leur titre, sans portée d'équipe")
        void autresTitres() {
            ContexteAutorisation luiMeme = new ContexteAutorisation(DE_L_OUEST.toString(), CAPITALE, Set.of(),
                    Set.of(Role.ROLE_TS_USAGER)).avecPermissions(Set.of(MESSAGES));
            ContexteAutorisation proche = new ContexteAutorisation("louise.proche", CAPITALE, Set.of(),
                    Set.of(Role.ROLE_TS_PROCHE)).avecPermissions(Set.of(MESSAGES));
            consentements.enregistrer(Consentement.accorder(DE_L_OUEST, CAPITALE,
                    new Consentement.Beneficiaire("louise.proche", TypesDeBeneficiaireDEssai.PROCHE_AIDANT,
                            PorteeConsentement.soutienComplet()),
                    MAINTENANT.minus(Duration.ofDays(1)), "inf.tremblay"));

            assertThatCode(() -> portee.exigerLAcces(luiMeme, DE_L_OUEST, AccesAuDossier.Action.CONSULTER))
                    .doesNotThrowAnyException();
            assertThatCode(() -> portee.exigerLAcces(proche, DE_L_OUEST, AccesAuDossier.Action.CONSULTER))
                    .doesNotThrowAnyException();
            assertThatThrownBy(() -> portee.exigerLAcces(proche, DE_L_EST, AccesAuDossier.Action.CONSULTER))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("un acte de soin ne s'accomplit pas avec les seules permissions de lecture")
        void acteDeSoin() {
            assertThatThrownBy(() -> portee.exigerLAcces(dEquipe(), DE_L_EST, AccesAuDossier.Action.ECRIRE_UN_MESSAGE))
                    .isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Dossier de santé et chronologie")
    class Sante {

        private final DepotsEnMemoire.Problemes problemes = new DepotsEnMemoire.Problemes();
        private final DepotsEnMemoire.Allergies allergies = new DepotsEnMemoire.Allergies();
        private final DepotsEnMemoire.Medication medication = new DepotsEnMemoire.Medication();

        private TenirLaListeDesProblemes listeDesProblemes() {
            return new TenirLaListeDesProblemes(problemes, portee, HORLOGE);
        }

        private TenirLesAllergies volet() {
            return new TenirLesAllergies(allergies, portee, referentiels.consultation(), HORLOGE);
        }

        @Test
        @DisplayName("problèmes, allergies, médication et consultations : lus sur son équipe, refusés ailleurs")
        void volets() {
            TenirLeProfilMedicamenteux profil = new TenirLeProfilMedicamenteux(new TenirLeProfilMedicamenteux.Sources(
                    medication, allergies, new DepotsEnMemoire.Produits(), portee, referentiels.consultation()), HORLOGE);
            TenirLesConsultations consultations = new TenirLesConsultations(new TenirLesConsultations.Sources(
                    new DepotsEnMemoire.Consultations(), problemes, medication, allergies, portee,
                    referentiels.consultation()), HORLOGE);

            decide(cas -> listeDesProblemes().consulter(cas.contexte(), cas.usager()));
            decide(cas -> volet().consulter(cas.contexte(), cas.usager()));
            decide(cas -> profil.consulter(cas.contexte(), cas.usager()));
            decide(cas -> consultations.consulter(cas.contexte(), cas.usager()));
        }

        @Test
        @DisplayName("chronologie : refusée entière hors de ses équipes")
        void chronologie() {
            ConsulterLaChronologie chronologie = new ConsulterLaChronologie(new ConsulterLaChronologie.Depots(
                    problemes, allergies, medication, new DepotsEnMemoire.Consultations(),
                    new VoletsDuTelesuivi(new DepotsEnMemoire.Mesures(), new DepotsEnMemoire.Alertes(), syntheses)),
                    portee, referentiels.consultation());

            decide(cas -> chronologie.executer(cas.contexte(), cas.usager()));
        }

        @Test
        @DisplayName("consigner et résoudre un problème, déclarer les allergies : sur son équipe seulement")
        void ecritures() {
            assertThat(listeDesProblemes().consigner(dEquipe(), probleme(DE_L_EST)).statut()).isNotBlank();
            assertThatThrownBy(() -> listeDesProblemes().consigner(dEquipe(), probleme(DE_L_OUEST)))
                    .isInstanceOf(AccesRefuse.class);
            UUID deLOuest = UUID.fromString(listeDesProblemes().consigner(dEtablissement(), probleme(DE_L_OUEST))
                    .identifiant());
            assertThatThrownBy(() -> listeDesProblemes().resoudre(dEquipe(),
                    new TenirLaListeDesProblemes.Resolution(deLOuest, MAINTENANT))).isInstanceOf(AccesRefuse.class);

            assertThatCode(() -> volet().declarerAucuneAllergieConnue(dEquipe(), DE_L_EST)).doesNotThrowAnyException();
            assertThatThrownBy(() -> volet().declarerAucuneAllergieConnue(dEquipe(), SANS_EQUIPE))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(problemes.duDossier(dEtablissement(), DE_L_OUEST)).hasSize(1);
        }

        private TenirLaListeDesProblemes.Consignation probleme(IdentifiantUsager usager) {
            return new TenirLaListeDesProblemes.Consignation(usager, "Insuffisance cardiaque", null, null,
                    MAINTENANT.minus(Duration.ofDays(30)), null);
        }
    }

    @Nested
    @DisplayName("Notes d'intervention")
    class Notes {

        private final DepotsEnMemoire.Interventions interventions = new DepotsEnMemoire.Interventions();

        private DocumenterUneIntervention documenter() {
            return new DocumenterUneIntervention(new DocumenterUneIntervention.Sources(interventions, episodes,
                    referentiels.consultation()), portee, HORLOGE);
        }

        private DocumenterUneIntervention.CommandeNote note(IdentifiantUsager usager) {
            return new DocumenterUneIntervention.CommandeNote(usager,
                    referentiels.typeDIntervention(CAPITALE, "APPEL_TELEPHONIQUE"), "Appel de suivi", 10, null, null);
        }

        @Test
        @DisplayName("les notes d'un usager : page et total sur son équipe, refus ailleurs")
        void lecture() {
            documenter().consigner(dEtablissement(), note(DE_L_EST));
            documenter().consigner(dEtablissement(), note(DE_L_OUEST));

            assertThat(documenter().notesDe(dEquipe(), DE_L_EST, Pagination.premiere()).total()).isEqualTo(1);
            decide(cas -> documenter().notesDe(cas.contexte(), cas.usager(), Pagination.premiere()));
        }

        @Test
        @DisplayName("consigner et rectifier : sur son équipe seulement")
        void ecritures() {
            assertThat(documenter().consigner(dEquipe(), note(DE_L_EST))).isNotBlank();
            assertThatThrownBy(() -> documenter().consigner(dEquipe(), note(DE_L_OUEST)))
                    .isInstanceOf(AccesRefuse.class);
            String deLOuest = documenter().consigner(dEtablissement(), note(DE_L_OUEST));

            assertThatThrownBy(() -> documenter().rectifier(dEquipe(), deLOuest, RECTIFIEE))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(documenter().rectifier(dEtablissement(), deLOuest, RECTIFIEE)).isNotBlank();
        }
    }

    @Nested
    @DisplayName("Messagerie")
    class Messagerie {

        private void ecrire(IdentifiantUsager usager) {
            communication.enregistrerMessage(Message.envoyer(usager, CAPITALE, usager.toString(),
                    Message.RoleAuteur.USAGER, "Bonjour", MAINTENANT));
        }

        @Test
        @DisplayName("le fil d'un usager et sa lecture : sur son équipe seulement")
        void fil() {
            EchangerDesMessages echanger = new EchangerDesMessages(new EchangerDesMessages.Sources(communication, episodes,
                    (contexte, auteurs) -> Map.of()), portee, HORLOGE,
                    new MessagerieAvecLUsager((contexte, fonctionnalite) -> true));
            ecrire(DE_L_OUEST);
            UUID deLOuest = communication.messages.getFirst().identifiant();

            decide(cas -> echanger.fil(cas.contexte(), cas.usager(), Pagination.premiere()));
            assertThatThrownBy(() -> echanger.marquerLu(dEquipe(), deLOuest)).isInstanceOf(AccesRefuse.class);
            assertThatCode(() -> echanger.marquerLu(dEtablissement(), deLOuest)).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("ma messagerie : seuls les fils de ses équipes, et leurs non-lus")
        void maMessagerie() {
            for (IdentifiantUsager usager : List.of(DE_L_EST, DE_L_OUEST, SANS_EQUIPE)) {
                ecrire(usager);
            }
            ConsulterMaMessagerie messagerie = new ConsulterMaMessagerie(new ConsulterMaMessagerie.Sources(
                    communication, consentements, new DepotsEnMemoire.Usagers(), (contexte, auteurs) -> Map.of()), equipes, HORLOGE,
                    new MessagerieAvecLUsager((contexte, fonctionnalite) -> true));

            ConsulterMaMessagerie.Resume deSonEquipe = messagerie.executer(dEquipe());
            assertThat(deSonEquipe.conversations()).extracting(ConsulterMaMessagerie.VueConversation::usager)
                    .containsExactly(DE_L_EST.toString());
            assertThat(deSonEquipe.messagesNonLus()).isEqualTo(1);
            assertThat(messagerie.executer(dEtablissement()).messagesNonLus()).isEqualTo(3);
        }
    }

    @Nested
    @DisplayName("Aide à l'interprétation")
    class Interpretation {

        private SyntheseClinique synthese(IdentifiantUsager usager) {
            SyntheseClinique synthese = new SyntheseClinique(UUID.randomUUID(), usager, CAPITALE,
                    SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, MAINTENANT,
                    MAINTENANT.minus(Duration.ofDays(3)), MAINTENANT, 4, NiveauDePreoccupation.A_SURVEILLER,
                    "Saturation en baisse.", "Vos mesures sont à surveiller.",
                    List.of(new Observation("Saturation", "Baisse de 3 points", "4 mesures")), List.of(), List.of(),
                    "local-1", null);
            syntheses.enregistrer(synthese);
            return synthese;
        }

        @Test
        @DisplayName("la file d'interprétation ne retient que les usagers de ses équipes")
        void file() {
            synthese(DE_L_EST);
            synthese(DE_L_OUEST);
            synthese(SANS_EQUIPE);
            synthese(SANS_SUIVI);
            ConsulterLesSyntheses consulter = new ConsulterLesSyntheses(syntheses, portee, HORLOGE);

            assertThat(consulter.enAttenteDeRevue(dEquipe(), 1)).extracting(ConsulterLesSyntheses.VueSynthese::usager)
                    .containsExactly(DE_L_EST.toString());
            assertThat(consulter.enAttenteDeRevue(dEtablissement(), 10)).hasSize(4);
        }

        @Test
        @DisplayName("une synthèse, et celles d'un usager : lues sur son équipe, refusées ailleurs")
        void lecture() {
            ConsulterLesSyntheses consulter = new ConsulterLesSyntheses(syntheses, portee, HORLOGE);

            decide(cas -> consulter.deLUsager(cas.contexte(), cas.usager(), 10));
            decide(cas -> consulter.parIdentifiant(cas.contexte(), synthese(cas.usager()).identifiant()));
        }

        @Test
        @DisplayName("statuer et retenir une suite : sur son équipe seulement")
        void revue() {
            StatuerUneSynthese statuer = new StatuerUneSynthese(syntheses, portee, HORLOGE);
            RetenirUneRecommandation retenir = new RetenirUneRecommandation(new RetenirUneRecommandation.Depots(
                    syntheses, episodes, new DepotsEnMemoire.Taches()), new CyclesDeVieDEssai(HORLOGE).cycles(),
                    portee, HORLOGE);
            UUID deLEst = synthese(DE_L_EST).identifiant();
            UUID deLOuest = synthese(DE_L_OUEST).identifiant();

            assertThatThrownBy(() -> statuer.executer(dEquipe(), new StatuerUneSynthese.Commande(deLOuest,
                    RevueProfessionnelle.Statut.VALIDEE, null))).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> retenir.executer(dEquipe(), new RetenirUneRecommandation.Commande(deLOuest, 0)))
                    .isInstanceOf(AccesRefuse.class);
            // Sur son équipe, la portée laisse passer : seule la règle de la synthèse non validée refuse.
            assertThatThrownBy(() -> retenir.executer(dEquipe(), new RetenirUneRecommandation.Commande(deLEst, 0)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(statuer.executer(dEquipe(), new StatuerUneSynthese.Commande(deLEst,
                    RevueProfessionnelle.Statut.VALIDEE, null)).estStatuee()).isTrue();
        }
    }

    @Nested
    @DisplayName("Rappels, appels et éducation d'un usager")
    class LecturesVoisines {

        private final DepotsEnMemoire.Education education = new DepotsEnMemoire.Education();

        private PasserUnAppel appels() {
            return new PasserUnAppel(new PasserUnAppel.Sources(new DepotsEnMemoire.Appels(), portee,
                    new DepotsEnMemoire.JetonsMedia(), referentiels.consultation()), HORLOGE);
        }

        private GererLeContenuEducatif fiches() {
            return new GererLeContenuEducatif(education, portee, HORLOGE);
        }

        /** Une fiche publiée par le pilotage, rôle de départ aux permissions non résolues. */
        private void publier() {
            fiches().publier(new ContexteAutorisation("pilote", CAPITALE, Set.of(), Set.of(Role.ROLE_TS_PILOTAGE)),
                    new GererLeContenuEducatif.CommandePublication("MPOC-SOUFFLE", "Souffle", "Résumé", "Texte", "fr"));
        }

        @Test
        @DisplayName("les rappels d'un usager : lus sur son équipe, refusés ailleurs en le disant")
        void rappels() {
            ConsulterMesRappels rappels = new ConsulterMesRappels(new DepotsEnMemoire.MesuresAttendues(), portee,
                    new HoraireDesRappels(new DepotsEnMemoire.Reglages(), etablissement -> HORLOGE), HORLOGE);

            decide(cas -> rappels.executer(cas.contexte(), cas.usager()));
            assertThatThrownBy(() -> rappels.executer(dEquipe(), DE_L_OUEST)).hasMessageContaining("vos équipes");
        }

        @Test
        @DisplayName("l'historique et les appels ouverts d'un usager : sur son équipe seulement")
        void appelsDUnUsager() {
            decide(cas -> appels().historique(cas.contexte(), cas.usager(), Pagination.premiere()));
            decide(cas -> appels().appelsOuvertsDe(cas.contexte(), cas.usager()));
        }

        @Test
        @DisplayName("ouvrir un appel ne s'accomplit pas avec les seules permissions de lecture, même sur son équipe")
        void ouvrirUnAppel() {
            UUID nature = referentiels.valeur(CAPITALE, SessionAppel.REFERENTIEL_DE_LA_NATURE, "SUIVI_PROGRAMME");

            assertThatThrownBy(() -> appels().ouvrir(dEquipe(), DE_L_EST, nature, false, null))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> appels().ouvrir(dEtablissement(), DE_L_EST, nature, false, null))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("les fiches remises d'un usager, et leur lecture : sur son équipe seulement")
        void fichesRemises() {
            publier();
            String deLOuest = fiches().remettre(dEtablissement(), DE_L_OUEST, "MPOC-SOUFFLE");

            decide(cas -> fiches().mesFiches(cas.contexte(), cas.usager()));
            assertThat(fiches().mesFiches(dEtablissement(), DE_L_OUEST)).hasSize(1);
            assertThatThrownBy(() -> fiches().marquerLue(dEquipe(), deLOuest)).hasMessageContaining("vos équipes");
            assertThatCode(() -> fiches().marquerLue(dEtablissement(), deLOuest)).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("remettre une fiche : à l'usager de son équipe seulement")
        void remettre() {
            publier();

            assertThat(fiches().remettre(dEquipe(), DE_L_EST, "MPOC-SOUFFLE")).isNotBlank();
            for (IdentifiantUsager ailleurs : HORS_DE_SES_EQUIPES) {
                assertThatThrownBy(() -> fiches().remettre(dEquipe(), ailleurs, "MPOC-SOUFFLE"))
                        .as("usager %s", ailleurs).isInstanceOf(AccesRefuse.class);
            }
            assertThat(fiches().remettre(dEtablissement(), SANS_SUIVI, "MPOC-SOUFFLE")).isNotBlank();
        }
    }

    @Nested
    @DisplayName("Porte du soin : les vues de l'équipe exigent leur permission")
    class PorteDuSoin {

        private final DepotsEnMemoire.Problemes problemes = new DepotsEnMemoire.Problemes();
        private final DepotsEnMemoire.Allergies allergies = new DepotsEnMemoire.Allergies();
        private final DepotsEnMemoire.Medication medication = new DepotsEnMemoire.Medication();
        private final ContexteAutorisation luiMeme = new ContexteAutorisation(DE_L_EST.toString(), CAPITALE, Set.of(),
                Set.of(Role.ROLE_TS_USAGER));

        private TenirLaListeDesProblemes listeDesProblemes() {
            return new TenirLaListeDesProblemes(problemes, portee, HORLOGE);
        }

        private ConsulterLeDossierDeSante dossierDeSante() {
            return new ConsulterLeDossierDeSante(listeDesProblemes(),
                    new TenirLesAllergies(allergies, portee, referentiels.consultation(), HORLOGE),
                    new TenirLeProfilMedicamenteux(new TenirLeProfilMedicamenteux.Sources(medication, allergies,
                            new DepotsEnMemoire.Produits(), portee, referentiels.consultation()), HORLOGE),
                    new TenirLesConsultations(new TenirLesConsultations.Sources(new DepotsEnMemoire.Consultations(),
                            problemes, medication, allergies, portee, referentiels.consultation()), HORLOGE));
        }

        private static ContexteAutorisation deDepart(Role role) {
            return new ContexteAutorisation("compte." + role.name(), CAPITALE, Set.of(), Set.of(role));
        }

        @Test
        @DisplayName("le dossier de santé : lu sur son équipe, refusé ailleurs, rôles de départ inchangés")
        void vueDEnsemble() {
            decide(cas -> dossierDeSante().executer(cas.contexte(), cas.usager()));

            assertThat(dossierDeSante().executer(deDepart(Role.ROLE_TS_INTERVENANT), DE_L_OUEST).problemes()).isEmpty();
            assertThatCode(() -> dossierDeSante().executer(deDepart(Role.ROLE_TS_PILOTAGE), SANS_SUIVI))
                    .doesNotThrowAnyException();
            assertThatThrownBy(() -> dossierDeSante().executer(deDepart(Role.ROLE_TS_INSCRIPTION), DE_L_EST))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("l'usager lit ses volets dans « Ma santé », non la vue de l'équipe ni sa chronologie")
        void usagerLuiMeme() {
            ConsulterLaChronologie chronologie = new ConsulterLaChronologie(new ConsulterLaChronologie.Depots(
                    problemes, allergies, medication, new DepotsEnMemoire.Consultations(),
                    new VoletsDuTelesuivi(new DepotsEnMemoire.Mesures(), new DepotsEnMemoire.Alertes(), syntheses)),
                    portee, referentiels.consultation());

            assertThatCode(() -> listeDesProblemes().consulter(luiMeme, DE_L_EST)).doesNotThrowAnyException();
            assertThatThrownBy(() -> dossierDeSante().executer(luiMeme, DE_L_EST))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining(CONSULTER);
            assertThatThrownBy(() -> chronologie.executer(luiMeme, DE_L_EST))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining(CONSULTER);
            assertThatCode(() -> chronologie.executer(deDepart(Role.ROLE_TS_PILOTAGE), DE_L_EST))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("les synthèses entières d'un usager ne s'ouvrent pas à l'usager lui-même")
        void synthesesEntieres() {
            ConsulterLesSyntheses consulter = new ConsulterLesSyntheses(syntheses, portee, HORLOGE);

            assertThatThrownBy(() -> consulter.deLUsager(luiMeme, DE_L_EST, 10))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining(LIRE_LES_SYNTHESES);
            assertThatCode(() -> consulter.pourLUsager(luiMeme, DE_L_EST, 10)).doesNotThrowAnyException();
            assertThatCode(() -> consulter.deLUsager(deDepart(Role.ROLE_TS_PILOTAGE), DE_L_OUEST, 10))
                    .doesNotThrowAnyException();
        }
    }

    @Nested
    @DisplayName("Écriture : l'usager doit être inscrit dans l'établissement de la session (C-2026-006)")
    class Ecriture {

        /** Le même rôle de départ, dans un autre établissement que celui où l'usager est inscrit. */
        private static ContexteAutorisation dUnAutreEtablissement() {
            return new ContexteAutorisation("inf.gagnon", ABITIBI, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT))
                    .avecPermissions(PERMISSIONS);
        }

        /** L'intervenante, rôle de départ : chaque acte de soin lui est ouvert, dans tout établissement. */
        private static ContexteAutorisation intervenanteA(IdentifiantEtablissement etablissement) {
            return new ContexteAutorisation("inf.gagnon", etablissement, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT));
        }

        @Test
        @DisplayName("inscrit : la preuve rend l'usager et l'établissement de la session")
        void inscrit() {
            UsagerInscrit preuve = portee.exigerLEcriture(dEtablissement(), CONSIGNER, SANS_SUIVI);

            assertThat(preuve.usager()).isEqualTo(SANS_SUIVI);
            assertThat(preuve.etablissement()).isEqualTo(CAPITALE);
            assertThat(portee.exigerLEcriture(dEquipe(), CONSIGNER, DE_L_EST).usager()).isEqualTo(DE_L_EST);
        }

        @Test
        @DisplayName("l'usager d'un autre établissement : introuvable, même au rôle de départ qui passe la portée")
        void autreEtablissement() {
            assertThatCode(() -> portee.exiger(dUnAutreEtablissement(), CONSIGNER, DE_L_EST))
                    .as("la portée seule ne voyait rien").doesNotThrowAnyException();
            assertThatThrownBy(() -> portee.exigerLEcriture(dUnAutreEtablissement(), CONSIGNER, DE_L_EST))
                    .isInstanceOf(UsagerHorsDeLEtablissement.class).hasMessage("Usager introuvable.");
        }

        @Test
        @DisplayName("un identifiant inconnu partout : le même refus, qui ne révèle rien")
        void inconnu() {
            assertThatThrownBy(() -> portee.exigerLEcriture(dEtablissement(), CONSIGNER, INCONNU))
                    .isInstanceOf(UsagerHorsDeLEtablissement.class).hasMessage("Usager introuvable.");
        }

        @Test
        @DisplayName("la portée d'équipe se juge d'abord : hors de ses équipes, le refus dit pourquoi")
        void porteeDAbord() {
            assertThatThrownBy(() -> portee.exigerLEcriture(dEquipe(), CONSIGNER, DE_L_OUEST))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("vos équipes");
        }

        @Test
        @DisplayName("un acte de soin sur l'usager d'un autre établissement : introuvable")
        void acteDeSoin() {
            for (AccesAuDossier.Action acte : List.of(AccesAuDossier.Action.ECRIRE_UN_MESSAGE,
                    AccesAuDossier.Action.PARTICIPER_A_UN_APPEL, AccesAuDossier.Action.SAISIR_UNE_MESURE,
                    AccesAuDossier.Action.DEMANDER_UNE_SYNTHESE)) {
                assertThatThrownBy(() -> portee.exigerLAcces(intervenanteA(ABITIBI), DE_L_EST, acte))
                        .as("acte %s", acte).isInstanceOf(UsagerHorsDeLEtablissement.class);
                assertThatCode(() -> portee.exigerLAcces(intervenanteA(CAPITALE), DE_L_EST, acte))
                        .as("acte %s dans son établissement", acte).doesNotThrowAnyException();
            }
        }

        @Test
        @DisplayName("les lectures déclarées n'interrogent pas les inscriptions : la sécurité des lignes les cloisonne")
        void lecturesSansInscription() {
            PorteeDuDossier sansRegistre = new PorteeDuDossier(equipes, new PorteeDuDossier.Registres(episodes,
                    consentements, (contexte, usager) -> {
                        throw new AssertionError("une lecture n'interroge pas les inscriptions");
                    }), (contexte, usager) -> bornesLues.add(usager), HORLOGE);

            assertThatCode(() -> sansRegistre.exigerLAcces(dUnAutreEtablissement(), DE_L_EST,
                    AccesAuDossier.Action.CONSULTER)).doesNotThrowAnyException();
            assertThatCode(() -> sansRegistre.exigerLAcces(dUnAutreEtablissement(), DE_L_EST,
                    AccesAuDossier.Action.LIRE_UNE_SYNTHESE)).doesNotThrowAnyException();
        }
    }

    @Nested
    @DisplayName("Actes de soin : chacun sa permission, bornée à l'équipe (FONC-T01)")
    class ActesDeSoin {

        private static final String ECRIRE = "communication.messages.ecrire-au-dossier";
        private static final String PARTICIPER = "communication.appels.participer";
        private static final String SAISIR = "telesurveillance.mesures.saisir-pour-autrui";
        private static final String DEMANDER = "telesurveillance.interpretations.demander";

        private final DepotsEnMemoire.Appels depotAppels = new DepotsEnMemoire.Appels();
        private final ContexteAutorisation luiMeme = new ContexteAutorisation(DE_L_EST.toString(), CAPITALE,
                Set.of(), Set.of(Role.ROLE_TS_USAGER)).avecPermissions(Set.of(MESSAGES));
        private final ContexteAutorisation proche = new ContexteAutorisation("louise.proche", CAPITALE, Set.of(),
                Set.of(Role.ROLE_TS_PROCHE)).avecPermissions(Set.of(MESSAGES));

        @BeforeEach
        void consentir() {
            consentements.enregistrer(Consentement.accorder(DE_L_EST, CAPITALE,
                    new Consentement.Beneficiaire("louise.proche", TypesDeBeneficiaireDEssai.PROCHE_AIDANT,
                            PorteeConsentement.soutienComplet()),
                    MAINTENANT.minus(Duration.ofDays(1)), "inf.tremblay"));
        }

        /** Un rôle personnalisé qui ne porte que la permission de cet acte, limité ou non à ses équipes. */
        private static ContexteAutorisation avecLActe(String permission, boolean limiteALEquipe) {
            ContexteAutorisation resolu = new ContexteAutorisation("parc.roy", CAPITALE, Set.of(),
                    Set.of(Role.ROLE_TS_PARC)).avecPermissions(Set.of(permission));
            return limiteALEquipe ? resolu.avecPortee(Set.of(permission)) : resolu;
        }

        private static ContexteAutorisation intervenante() {
            return new ContexteAutorisation("inf.tremblay", CAPITALE, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT));
        }

        /**
         * L'acte s'accomplit sur l'usager de son équipe, se refuse ailleurs en disant pourquoi, se refuse
         * sans la permission — même aux permissions de lecture du dossier; l'intervenante, rôle de départ,
         * l'accomplit partout, et le rôle personnalisé d'établissement aussi.
         */
        private void decideLActe(String permission, Consumer<ContexteAutorisationEtUsager> acte) {
            assertThatCode(() -> acte.accept(new ContexteAutorisationEtUsager(avecLActe(permission, true), DE_L_EST)))
                    .doesNotThrowAnyException();
            for (IdentifiantUsager ailleurs : HORS_DE_SES_EQUIPES) {
                assertThatThrownBy(() -> acte.accept(new ContexteAutorisationEtUsager(avecLActe(permission, true),
                        ailleurs))).as("usager %s", ailleurs).isInstanceOf(AccesRefuse.class)
                        .hasMessageContaining("vos équipes");
            }
            assertThatThrownBy(() -> acte.accept(new ContexteAutorisationEtUsager(dEquipe(), DE_L_EST)))
                    .as("sans la permission").isInstanceOf(AccesRefuse.class).hasMessageContaining("Aucun titre");
            assertThatThrownBy(() -> acte.accept(new ContexteAutorisationEtUsager(dEtablissement(), DE_L_OUEST)))
                    .as("sans la permission, à l'établissement").isInstanceOf(AccesRefuse.class);
            assertThatCode(() -> acte.accept(new ContexteAutorisationEtUsager(avecLActe(permission, false),
                    DE_L_OUEST))).doesNotThrowAnyException();
            assertThatCode(() -> acte.accept(new ContexteAutorisationEtUsager(intervenante(), DE_L_OUEST)))
                    .doesNotThrowAnyException();
        }

        private PasserUnAppel appels() {
            return new PasserUnAppel(new PasserUnAppel.Sources(depotAppels, portee, new DepotsEnMemoire.JetonsMedia(),
                    referentiels.consultation()), HORLOGE);
        }

        private UUID nature(String code) {
            return referentiels.valeur(CAPITALE, SessionAppel.REFERENTIEL_DE_LA_NATURE, code);
        }

        @Test
        @DisplayName("écrire au dossier : communication.messages.ecrire-au-dossier, sur son équipe seulement")
        void ecrire() {
            EchangerDesMessages echanger = new EchangerDesMessages(new EchangerDesMessages.Sources(communication, episodes,
                    (contexte, auteurs) -> Map.of()), portee, HORLOGE,
                    new MessagerieAvecLUsager((contexte, fonctionnalite) -> true));

            decideLActe(ECRIRE, cas -> echanger.envoyer(cas.contexte(), cas.usager(), "Bonjour"));
            assertThatCode(() -> echanger.envoyer(luiMeme, DE_L_EST, "Merci")).doesNotThrowAnyException();
            assertThatCode(() -> echanger.envoyer(proche, DE_L_EST, "Merci")).doesNotThrowAnyException();
            assertThat(communication.messages).extracting(Message::roleAuteur)
                    .contains(Message.RoleAuteur.USAGER, Message.RoleAuteur.PROCHE_AIDANT);
        }

        @Test
        @DisplayName("ouvrir et rejoindre un appel : communication.appels.participer, sur son équipe seulement")
        void participer() {
            UUID suivi = nature("SUIVI_PROGRAMME");
            decideLActe(PARTICIPER, cas -> appels().ouvrir(cas.contexte(), cas.usager(), nature("DEMANDE_DE_LUSAGER"),
                    false, null));
            decideLActe(PARTICIPER, cas -> appels().rejoindre(cas.contexte(),
                    appels().ouvrir(intervenante(), cas.usager(), suivi, true, null).appel().identifiant()));

            // La nature réservée à l'équipe reste décidée par communication.appels.ouvrir.
            assertThatThrownBy(() -> appels().ouvrir(avecLActe(PARTICIPER, true), DE_L_EST, suivi, false, null))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("rappelé");
            String deLEst = appels().ouvrir(intervenante(), DE_L_EST, suivi, true, null).appel().identifiant();
            assertThatCode(() -> appels().rejoindre(luiMeme, deLEst)).doesNotThrowAnyException();
            assertThatCode(() -> appels().rejoindre(proche, deLEst)).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("saisir une mesure pour autrui : telesurveillance.mesures.saisir-pour-autrui, sur son équipe seulement")
        void saisir() {
            SaisirMesureParUsager saisie = new SaisirMesureParUsager(new EnregistrerMesureRecue(
                    new DepotsEnMemoire.Mesures(), new DepotsEnMemoire.MesuresAttendues(), new DepotsEnMemoire.Alertes(),
                    episodes, new DepotsEnMemoire.Protocoles(), HORLOGE, new DepotsEnMemoire.Questionnaires()),
                    portee, HORLOGE);

            decideLActe(SAISIR, cas -> saisie.executer(cas.contexte(), mesure(cas.usager())));
            assertThatCode(() -> saisie.executer(luiMeme, mesure(DE_L_EST))).doesNotThrowAnyException();
            assertThatCode(() -> saisie.executer(proche, mesure(DE_L_EST))).doesNotThrowAnyException();
        }

        private SaisirMesureParUsager.Commande mesure(IdentifiantUsager usager) {
            return new SaisirMesureParUsager.Commande(usager, Parametre.SATURATION_OXYGENE, new BigDecimal("95"), null);
        }

        @Test
        @DisplayName("demander une synthèse : telesurveillance.interpretations.demander, sur son équipe seulement")
        void demander() {
            InterpreterLeDossier interpreter = interpreter();
            for (IdentifiantUsager usager : List.of(DE_L_EST, DE_L_OUEST, SANS_EQUIPE, SANS_SUIVI)) {
                consentementsDAide.enregistrer(new ConsentementALAideAutomatisee(usager, CAPITALE, true, true,
                        MAINTENANT.minus(Duration.ofDays(2)), "inf.tremblay", null));
            }
            // Le titre accordé, la demande va jusqu'aux données : il n'y a rien à interpréter.
            Consumer<ContexteAutorisationEtUsager> demande = cas -> {
                try {
                    interpreter.executer(cas.contexte(), new InterpreterLeDossier.Commande(cas.usager(),
                            SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, 14));
                } catch (RegleMetierViolee rienAInterpreter) {
                    assertThat(rienAInterpreter).hasMessageContaining("rien à interpréter");
                }
            };

            decideLActe(DEMANDER, demande);
            assertThatCode(() -> demande.accept(new ContexteAutorisationEtUsager(luiMeme, DE_L_EST)))
                    .doesNotThrowAnyException();
            assertThatThrownBy(() -> demande.accept(new ContexteAutorisationEtUsager(proche, DE_L_EST)))
                    .as("un tiers ne provoque pas de lecture").isInstanceOf(AccesRefuse.class);
        }

        private final DepotsEnMemoire.ConsentementsDAide consentementsDAide = new DepotsEnMemoire.ConsentementsDAide();

        private InterpreterLeDossier interpreter() {
            return new InterpreterLeDossier(new InterpreterLeDossier.Depots(episodes, new DepotsEnMemoire.Mesures(),
                    new DepotsEnMemoire.MesuresAttendues(), new DepotsEnMemoire.Questionnaires(),
                    new DepotsEnMemoire.Alertes(), new DepotsEnMemoire.Protocoles(), new DepotsEnMemoire.Usagers(),
                    portee), syntheses, consentementsDAide,
                    new ResumerLeDossierDeSante(new DepotsEnMemoire.Problemes(), new DepotsEnMemoire.Allergies(),
                            new DepotsEnMemoire.Medication(), referentiels.consultation()),
                    new RedacteurSousAutorisation(new ReglesLocales(), null, etablissement -> HORLOGE),
                    etablissement -> HORLOGE);
        }
    }

    /** Rédacteur local, hors du registre d'IA : la demande n'y arrive jamais faute de données. */
    private static final class ReglesLocales implements InterpreteClinique {

        @Override
        public SyntheseClinique.Redaction rediger(DonneesAInterpreter donnees) {
            throw new AssertionError("aucune donnée : rien ne doit être rédigé");
        }

        @Override
        public String signature() {
            return "règles locales";
        }

        @Override
        public boolean transmetHorsDuParc() {
            return false;
        }

        @Override
        public boolean estFondeSurUnModele() {
            return false;
        }
    }
}
