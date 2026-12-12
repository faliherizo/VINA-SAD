package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.communication.EchangerDesMessages;
import ca.vinaitsolution.telesoin.application.communication.SuivreUnDossierEnDirect;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import ca.vinaitsolution.telesoin.infrastructure.securite.UtilisateurTelesoin;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/**
 * Signal individuel (US-633, ADR-0238) : à qui il part, et à qui jamais.
 *
 * <p>La règle d'admission est celle de l'abonnement au dossier : le double de {@link SuivreUnDossierEnDirect} refuse
 * ici « inf.ailleurs », comme le ferait la règle réelle pour une infirmière d'un autre établissement ou hors de
 * l'équipe. Le signal ne doit alors partir vers elle sous aucune forme.
 */
@DisplayName("Signaux individuels")
class SignauxPersonnelsTest {

    private static final IdentifiantUsager USAGER = IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");

    private final ConnexionsTempsReel connexions = new ConnexionsTempsReel();
    private final FournisseurContexte contextes = mock(FournisseurContexte.class);
    private final SuivreUnDossierEnDirect suivre = mock(SuivreUnDossierEnDirect.class);
    private final SimpMessagingTemplate messagerie = mock(SimpMessagingTemplate.class);
    private final SignauxPersonnels signaux = new SignauxPersonnels(connexions, contextes, suivre, messagerie);

    private static UtilisateurTempsReel personne(String identifiant) {
        return UtilisateurTempsReel.deDeveloppement(new UtilisateurTelesoin(identifiant,
                IdentifiantEtablissement.capitaleNationale(), Set.of(Role.ROLE_TS_INTERVENANT)));
    }

    private static ContexteAutorisation contexte(String identifiant) {
        return new ContexteAutorisation(identifiant, IdentifiantEtablissement.capitaleNationale(), Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT));
    }

    @BeforeEach
    void connecter() {
        for (String identifiant : List.of("inf.tremblay", "inf.ailleurs")) {
            when(contextes.de(argThat((UtilisateurTelesoin u) -> u != null && u.identifiant().equals(identifiant))))
                    .thenReturn(contexte(identifiant));
        }
        doThrow(new AccesRefuse("refus.application.communication.dossier-appartient-votre-etablissement",
                "Ce dossier n'appartient pas à votre établissement."))
                .when(suivre).exigerLAbonnement(argThat(c -> c != null && c.identifiantUtilisateur().equals("inf.ailleurs")),
                        any());
        connexions.inscrire("c-1", personne("inf.tremblay"));
        // Deux onglets de la même personne : un seul envoi, que le courtier remet à chacune de ses connexions.
        connexions.inscrire("c-2", personne("inf.tremblay"));
        connexions.inscrire("c-3", personne("inf.ailleurs"));
    }

    @Test
    @DisplayName("un message signalé part une fois à chaque personne admise, jamais à qui ne suit pas le dossier")
    void messageEcrit() {
        signaux.messageEcrit(USAGER);

        verify(messagerie, times(1)).convertAndSendToUser("inf.tremblay", "/queue/signaux",
                new SignauxPersonnels.Signal(SignauxPersonnels.Nature.MESSAGE, USAGER.toString(), null));
        verify(messagerie, never()).convertAndSendToUser(eq("inf.ailleurs"), any(), any());
    }

    @Test
    @DisplayName("une lecture et un appel portent leur nature; l'appel porte sa vue")
    void lectureEtAppel() {
        Map<String, String> vue = Map.of("identifiant", "a-1", "etat", "OUVERT");

        signaux.messageLu(USAGER);
        signaux.appel(USAGER, vue);

        verify(messagerie).convertAndSendToUser("inf.tremblay", SignauxPersonnels.FILE_DES_SIGNAUX,
                new SignauxPersonnels.Signal(SignauxPersonnels.Nature.LECTURE, USAGER.toString(), null));
        verify(messagerie).convertAndSendToUser("inf.tremblay", SignauxPersonnels.FILE_DES_SIGNAUX,
                new SignauxPersonnels.Signal(SignauxPersonnels.Nature.APPEL, USAGER.toString(), vue));
    }

    @Test
    @DisplayName("une personne déconnectée ne reçoit plus rien; personne de connecté, aucun envoi")
    void deconnexion() {
        for (String connexion : List.of("c-1", "c-2", "c-3")) {
            connexions.onApplicationEvent(new SessionDisconnectEvent(this, mock(org.springframework.messaging.Message.class),
                    connexion, CloseStatus.NORMAL));
        }

        signaux.messageEcrit(USAGER);

        assertThat(connexions.personnesConnectees()).isEmpty();
        verify(messagerie, never()).convertAndSendToUser(any(), any(), any());
    }

    @Test
    @DisplayName("un message enregistré est diffusé au fil tel que relu, puis signalé; une lecture est signalée")
    void annoncesDeLaMessagerie() {
        EchangerDesMessages echanger = mock(EchangerDesMessages.class);
        DiffuseurTempsReel diffuseur = mock(DiffuseurTempsReel.class);
        AnnoncesDeLaMessagerie annonces = new AnnoncesDeLaMessagerie(echanger, diffuseur, signaux);
        UUID identifiant = UUID.randomUUID();
        EchangerDesMessages.VueMessage autre = new EchangerDesMessages.VueMessage(UUID.randomUUID().toString(), "x", "x",
                "USAGER", "Usager", "Autre", Instant.EPOCH, false);
        EchangerDesMessages.VueMessage vue = new EchangerDesMessages.VueMessage(identifiant.toString(), "louise", "Louise",
                "USAGER", "Usager", "Bonjour", Instant.EPOCH, false);
        ContexteAutorisation auteur = contexte("louise");
        when(echanger.fil(auteur, USAGER, Pagination.premiere())).thenReturn(new Page<>(List.of(autre, vue), 0, 20, 2));

        annonces.messageEnregistre(auteur, USAGER, identifiant);
        annonces.lectureConsignee(new EchangerDesMessages.LectureConsignee(USAGER, "inf.tremblay"));

        verify(diffuseur).diffuserUnMessage(USAGER.toString(), vue);
        verify(messagerie).convertAndSendToUser("inf.tremblay", "/queue/signaux",
                new SignauxPersonnels.Signal(SignauxPersonnels.Nature.MESSAGE, USAGER.toString(), null));
        verify(messagerie).convertAndSendToUser("inf.tremblay", "/queue/signaux",
                new SignauxPersonnels.Signal(SignauxPersonnels.Nature.LECTURE, USAGER.toString(), null));
    }

    @Test
    @DisplayName("un message introuvable à la relecture n'est pas diffusé, mais reste signalé")
    void messageIntrouvableALaRelecture() {
        EchangerDesMessages echanger = mock(EchangerDesMessages.class);
        DiffuseurTempsReel diffuseur = mock(DiffuseurTempsReel.class);
        ContexteAutorisation auteur = contexte("louise");
        when(echanger.fil(auteur, USAGER, Pagination.premiere())).thenReturn(new Page<>(List.of(), 0, 20, 0));

        new AnnoncesDeLaMessagerie(echanger, diffuseur, signaux).messageEnregistre(auteur, USAGER, UUID.randomUUID());

        verify(diffuseur, never()).diffuserUnMessage(any(), any());
        verify(messagerie).convertAndSendToUser(eq("inf.tremblay"), eq("/queue/signaux"), any(Object.class));
    }
}
