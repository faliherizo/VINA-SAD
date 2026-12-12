package ca.vinaitsolution.telesoin.application.communication;

import ca.vinaitsolution.telesoin.application.doubles.PorteesDEssai;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.TypesDeBeneficiaireDEssai;
import ca.vinaitsolution.telesoin.domain.communication.Message;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeFonctionnalite;
import ca.vinaitsolution.telesoin.domain.plateforme.FonctionnaliteNonOfferte;
import ca.vinaitsolution.telesoin.domain.plateforme.OffreDesFonctionnalites;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * La messagerie entre l'usager et son équipe.
 *
 * <p>Écrire n'est pas consulter. Un pilote clinique lit ce fil pour mesurer la charge de son
 * service ; il n'a pas de relation clinique avec la personne, et un message signé de lui serait lu
 * comme un avis de soin. La règle vivait dans l'écran, qui masquait la zone de rédaction —
 * c'est-à-dire nulle part.
 *
 * <p>Le rôle de l'auteur est déduit du contexte, jamais reçu du client : c'est lui qui décide
 * comment l'usager lit le message, et le laisser au client permettrait à un proche de se présenter
 * comme l'équipe soignante.
 */
@DisplayName("Messagerie")
class EchangerDesMessagesTest {

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement CAPITALE =
            IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");

    private DepotsEnMemoire.Communication communication;
    private DepotsEnMemoire.Episodes episodes;
    private DepotsEnMemoire.Consentements consentements;
    private EchangerDesMessages echanger;
    /** US-567 : la messagerie avec l'usager, que l'exploitation peut retirer à l'établissement. */
    private final Set<CleDeFonctionnalite> retirees = new java.util.HashSet<>();
    private final OffreDesFonctionnalites offre = (contexte, fonctionnalite) -> !retirees.contains(fonctionnalite);
    /** Les noms demandés, page par page : une page vide n'en demande aucun. */
    private final List<Set<String>> nomsDemandes = new java.util.ArrayList<>();
    private final NomsDesAuteurs noms = (contexte, auteurs) -> {
        nomsDemandes.add(auteurs);
        return Map.of("inf.tremblay", "Marie Tremblay");
    };

    @BeforeEach
    void preparer() {
        communication = new DepotsEnMemoire.Communication();
        episodes = new DepotsEnMemoire.Episodes();
        consentements = new DepotsEnMemoire.Consentements();
        echanger = new EchangerDesMessages(new EchangerDesMessages.Sources(communication, episodes, noms),
                PorteesDEssai.duDossier(consentements, Clock.fixed(MAINTENANT, ZoneOffset.UTC)),
                Clock.fixed(MAINTENANT, ZoneOffset.UTC), new MessagerieAvecLUsager(offre));
    }

    private ContexteAutorisation contexte(String identifiant, Role... roles) {
        return new ContexteAutorisation(identifiant, CAPITALE, Set.of(),
                roles.length == 0 ? EnumSet.noneOf(Role.class) : EnumSet.copyOf(List.of(roles)));
    }

    private ContexteAutorisation intervenante() {
        return contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT);
    }

    private ContexteAutorisation usagerLuiMeme() {
        return contexte(USAGER.toString(), Role.ROLE_TS_USAGER);
    }

    private void ouvrirUnEpisode() {
        episodes.enregistrer(EpisodeSuivi.activer(
                new OuvertureEpisode(USAGER, CAPITALE, "MPOC-STD", 1, null),
                MAINTENANT.minus(Duration.ofDays(10)), "pilote.clinique"));
    }

    private void consentir(String beneficiaire, IdentifiantValeur type, boolean lecture) {
        consentements.enregistrer(Consentement.accorder(USAGER, CAPITALE,
                new Consentement.Beneficiaire(beneficiaire, type,
                        new PorteeConsentement(lecture, !lecture, false)),
                MAINTENANT.minus(Duration.ofDays(1)), "inf.tremblay"));
    }

    @Test
    @DisplayName("l'équipe écrit, l'usager lit, et le rôle de l'auteur figure au message")
    void echangeSimple() {
        ouvrirUnEpisode();

        UUID identifiant = echanger.envoyer(intervenante(), USAGER,
                "Votre saturation était basse hier soir, comment allez-vous ?");

        assertThat(echanger.fil(usagerLuiMeme(), USAGER, Pagination.premiere()).elements())
                .singleElement().satisfies(vue -> {
                    assertThat(vue.identifiant()).isEqualTo(identifiant.toString());
                    assertThat(vue.auteur()).isEqualTo("inf.tremblay");
                    assertThat(vue.nomAuteur()).isEqualTo("Marie Tremblay");
                    assertThat(vue.roleAuteur()).isEqualTo(Message.RoleAuteur.INTERVENANT.name());
                    assertThat(vue.libelleRoleAuteur()).isNotBlank();
                    assertThat(vue.envoyeA()).isEqualTo(MAINTENANT);
                    assertThat(vue.lu()).isFalse();
                });
    }

    @Test
    @DisplayName("l'auteur se lit par son nom, en une demande par page; sans nom connu, son identifiant reste")
    void nomsDesAuteurs() {
        ouvrirUnEpisode();
        assertThat(echanger.fil(intervenante(), USAGER, Pagination.premiere()).elements()).isEmpty();
        assertThat(nomsDemandes).isEmpty();

        echanger.envoyer(intervenante(), USAGER, "Comment allez-vous ?");
        echanger.envoyer(intervenante(), USAGER, "Je repasse demain.");
        echanger.envoyer(usagerLuiMeme(), USAGER, "Bien, merci.");

        assertThat(echanger.fil(intervenante(), USAGER, Pagination.premiere()).elements())
                .extracting(EchangerDesMessages.VueMessage::nomAuteur)
                .containsExactlyInAnyOrder("Marie Tremblay", "Marie Tremblay", USAGER.toString());
        assertThat(nomsDemandes).containsExactly(Set.of("inf.tremblay", USAGER.toString()));
    }

    @Test
    @DisplayName("US-567 : messagerie avec l'usager retirée — l'usager et le proche n'y ont plus accès; l'équipe et "
            + "le milieu de vie échangent toujours")
    void messagerieAvecLUsagerRetiree() {
        ouvrirUnEpisode();
        consentir("proche.1", TypesDeBeneficiaireDEssai.PROCHE_AIDANT, true);
        consentir("rpa.1", TypesDeBeneficiaireDEssai.PERSONNEL_MILIEU_VIE, true);
        UUID avant = echanger.envoyer(intervenante(), USAGER, "Avant le retrait.");
        retirees.add(MessagerieAvecLUsager.FONCTIONNALITE);
        ContexteAutorisation proche = contexte("proche.1", Role.ROLE_TS_PROCHE);

        assertThatThrownBy(() -> echanger.envoyer(usagerLuiMeme(), USAGER, "Bonjour"))
                .isInstanceOf(FonctionnaliteNonOfferte.class)
                .hasMessageContaining("communication.messagerieUsager");
        assertThatThrownBy(() -> echanger.fil(usagerLuiMeme(), USAGER, Pagination.premiere()))
                .isInstanceOf(FonctionnaliteNonOfferte.class);
        assertThatThrownBy(() -> echanger.marquerLu(usagerLuiMeme(), avant))
                .isInstanceOf(FonctionnaliteNonOfferte.class);
        assertThatThrownBy(() -> echanger.envoyer(proche, USAGER, "Je l'accompagne."))
                .isInstanceOf(FonctionnaliteNonOfferte.class);

        echanger.envoyer(contexte("rpa.1", Role.ROLE_TS_MILIEU_VIE), USAGER, "Note du milieu.");
        echanger.envoyer(intervenante(), USAGER, "Bien reçu.");
        assertThat(echanger.fil(intervenante(), USAGER, Pagination.premiere()).elements()).hasSize(3);
        assertThat(communication.messages).extracting(Message::roleAuteur).doesNotContain(
                Message.RoleAuteur.USAGER, Message.RoleAuteur.PROCHE_AIDANT);
    }

    @Test
    @DisplayName("le rôle de l'auteur vient du contexte, jamais du client")
    void roleDeduitDuContexte() {
        /*
         * Le laisser au client permettrait à un proche de signer comme l'équipe soignante — et
         * l'usager suivrait une consigne qu'aucun soignant n'a donnée.
         */
        ouvrirUnEpisode();
        consentir("proche.1", TypesDeBeneficiaireDEssai.PROCHE_AIDANT, true);
        consentir("rpa.1", TypesDeBeneficiaireDEssai.PERSONNEL_MILIEU_VIE, true);

        echanger.envoyer(usagerLuiMeme(), USAGER, "Je vais mieux.");
        echanger.envoyer(contexte("proche.1", Role.ROLE_TS_PROCHE), USAGER, "Je l'accompagne.");
        echanger.envoyer(contexte("rpa.1", Role.ROLE_TS_MILIEU_VIE), USAGER, "Note du milieu.");
        echanger.envoyer(intervenante(), USAGER, "Bien reçu.");

        assertThat(echanger.fil(intervenante(), USAGER, Pagination.premiere()).elements())
                .extracting(EchangerDesMessages.VueMessage::roleAuteur)
                .containsExactly(Message.RoleAuteur.USAGER.name(),
                        Message.RoleAuteur.PROCHE_AIDANT.name(),
                        Message.RoleAuteur.PERSONNEL_MILIEU_VIE.name(),
                        Message.RoleAuteur.INTERVENANT.name());
    }

    @Test
    @DisplayName("la vue du message envoyé est rendue à son auteur seul, sans relire le fil (US-633)")
    void vueDuMessageEnvoye() {
        ouvrirUnEpisode();
        UUID identifiant = echanger.envoyer(intervenante(), USAGER, "Je passe à 14 h.");
        nomsDemandes.clear();

        assertThat(echanger.vueDuMessageEnvoye(intervenante(), identifiant)).hasValueSatisfying(vue -> {
            assertThat(vue.identifiant()).isEqualTo(identifiant.toString());
            assertThat(vue.contenu()).isEqualTo("Je passe à 14 h.");
            assertThat(vue.nomAuteur()).isEqualTo("Marie Tremblay");
            assertThat(vue.lu()).isFalse();
        });
        assertThat(nomsDemandes).as("seul l'auteur est nommé").containsExactly(Set.of("inf.tremblay"));
        assertThat(echanger.vueDuMessageEnvoye(usagerLuiMeme(), identifiant))
                .as("le message d'un autre se lit par le fil, avec ses règles").isEmpty();
        assertThat(echanger.vueDuMessageEnvoye(intervenante(), UUID.randomUUID())).isEmpty();
    }

    @Test
    @DisplayName("un pilote clinique lit le fil mais n'y écrit pas")
    void lePiloteLitSansEcrire() {
        ouvrirUnEpisode();
        echanger.envoyer(intervenante(), USAGER, "Bonjour.");
        ContexteAutorisation pilote = contexte("pilote.clinique", Role.ROLE_TS_PILOTAGE);

        assertThat(echanger.fil(pilote, USAGER, Pagination.premiere()).elements()).hasSize(1);
        assertThatThrownBy(() -> echanger.envoyer(pilote, USAGER, "Consigne."))
                .as("un message signé du pilotage serait lu comme un avis de soin")
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("écrire à l'équipe relève de la consultation, non de la saisie de mesures")
    void leProcheConsentiEcrit() {
        /*
         * La portée « saisie » vise les mesures. L'exiger pour écrire priverait de parole un proche
         * que l'usager a pourtant autorisé à suivre son dossier — précisément la personne qui écrit
         * quand il ne le peut pas.
         */
        ouvrirUnEpisode();
        consentir("proche.1", TypesDeBeneficiaireDEssai.PROCHE_AIDANT, true);
        ContexteAutorisation proche = contexte("proche.1", Role.ROLE_TS_PROCHE);

        echanger.envoyer(proche, USAGER, "Il tousse depuis deux jours.");

        assertThat(echanger.fil(proche, USAGER, Pagination.premiere()).elements()).hasSize(1);
    }

    @Test
    @DisplayName("un proche sans consentement de lecture n'écrit ni ne lit")
    void leProcheSansConsentementDeLecture() {
        ouvrirUnEpisode();
        consentir("proche.1", TypesDeBeneficiaireDEssai.PROCHE_AIDANT, false);
        echanger.envoyer(intervenante(), USAGER, "Bonjour.");
        ContexteAutorisation proche = contexte("proche.1", Role.ROLE_TS_PROCHE);

        assertThatThrownBy(() -> echanger.fil(proche, USAGER, Pagination.premiere()))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> echanger.envoyer(proche, USAGER, "De ma part."))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("sans suivi ouvert, la messagerie n'a pas d'épisode auquel se rattacher")
    void sansEpisodeOuvert() {
        assertThatThrownBy(() -> echanger.envoyer(intervenante(), USAGER, "Bonjour."))
                .isInstanceOf(RessourceIntrouvable.class)
                .hasMessageContaining("rattachée à un épisode");
    }

    @Test
    @DisplayName("marquer lu horodate la lecture ; un message inconnu est introuvable")
    void marquerLu() {
        ouvrirUnEpisode();
        UUID identifiant = echanger.envoyer(intervenante(), USAGER, "Bonjour.");

        assertThat(echanger.marquerLu(usagerLuiMeme(), identifiant))
                .as("la lecture rend son fil et l'auteur à prévenir : c'est l'accusé de lecture (US-633)")
                .contains(new EchangerDesMessages.LectureConsignee(USAGER, "inf.tremblay"));

        assertThat(echanger.fil(usagerLuiMeme(), USAGER, Pagination.premiere()).elements())
                .singleElement().satisfies(vue -> assertThat(vue.lu()).isTrue());
        assertThat(echanger.marquerLu(usagerLuiMeme(), identifiant))
                .as("relire un message déjà lu ne consigne rien de plus, et ne prévient personne").isEmpty();
        assertThatThrownBy(() -> echanger.marquerLu(usagerLuiMeme(), UUID.randomUUID()))
                .isInstanceOf(RessourceIntrouvable.class);
    }

    @Test
    @DisplayName("US-633 : ni l'auteur, ni une collègue, ni le proche ne lèvent le drapeau « lu » d'un message de leur côté")
    void seulLAutreCoteLit() {
        ouvrirUnEpisode();
        consentir("proche.1", TypesDeBeneficiaireDEssai.PROCHE_AIDANT, true);
        UUID deLEquipe = echanger.envoyer(intervenante(), USAGER, "Je vous rappelle.");
        UUID deLUsager = echanger.envoyer(usagerLuiMeme(), USAGER, "Merci.");
        ContexteAutorisation collegue = contexte("inf.cote", Role.ROLE_TS_INTERVENANT);
        ContexteAutorisation proche = contexte("proche.1", Role.ROLE_TS_PROCHE);

        assertThat(echanger.marquerLu(intervenante(), deLEquipe)).isEmpty();
        assertThat(echanger.marquerLu(collegue, deLEquipe)).isEmpty();
        assertThat(echanger.marquerLu(usagerLuiMeme(), deLUsager)).isEmpty();
        assertThat(echanger.marquerLu(proche, deLUsager)).isEmpty();
        assertThat(echanger.fil(intervenante(), USAGER, Pagination.premiere()).elements())
                .as("rien n'a été lu de l'autre côté : aucun accusé ne doit paraître")
                .allSatisfy(vue -> assertThat(vue.lu()).isFalse());

        assertThat(echanger.marquerLu(collegue, deLUsager))
                .contains(new EchangerDesMessages.LectureConsignee(USAGER, USAGER.toString()));
        assertThat(echanger.marquerLu(proche, deLEquipe)).isPresent();
    }

    @Test
    @DisplayName("sans habilitation ni consentement, le fil n'est pas lisible")
    void sansHabilitation() {
        ouvrirUnEpisode();
        echanger.envoyer(intervenante(), USAGER, "Bonjour.");
        ContexteAutorisation curieux = contexte("curieux");

        assertThatThrownBy(() -> echanger.fil(curieux, USAGER, Pagination.premiere()))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> echanger.envoyer(curieux, USAGER, "Bonjour."))
                .isInstanceOf(AccesRefuse.class);
    }
}
