package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.communication.ConsulterLesCorrespondants;
import ca.vinaitsolution.telesoin.application.communication.ConsulterMaMessagerie;
import ca.vinaitsolution.telesoin.application.communication.EchangerDesMessages;
import ca.vinaitsolution.telesoin.application.communication.PasserUnAppel;
import ca.vinaitsolution.telesoin.application.rappel.ConsulterMesRappels;
import ca.vinaitsolution.telesoin.application.rappel.ReglerLesRappels;
import ca.vinaitsolution.telesoin.domain.communication.JetonAccesMedia;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import ca.vinaitsolution.telesoin.infrastructure.sonnerie.SonnerieDesAppareils;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.AnnoncesDeLaMessagerie;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.DiffuseurTempsReel;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.SignauxPersonnels;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * US-633 : chaque geste sur un appel est annoncé — au fil du dossier et par le signal individuel —, et un message écrit
 * par HTTP l'est comme un message écrit par STOMP.
 */
@DisplayName("Annonces des appels et de la messagerie")
class AppelEtMessagerieControllersTest {

    private static final String USAGER = "11111111-1111-4111-8111-111111111111";
    private static final HttpServletRequest REQUETE = mock(HttpServletRequest.class);
    private static final ContexteAutorisation CONTEXTE = new ContexteAutorisation("inf.tremblay",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), EnumSet.of(Role.ROLE_TS_INTERVENANT));

    private final PasserUnAppel passer = mock(PasserUnAppel.class);
    private final DiffuseurTempsReel diffuseur = mock(DiffuseurTempsReel.class);
    private final SignauxPersonnels signaux = mock(SignauxPersonnels.class);
    private final FournisseurContexte contextes = mock(FournisseurContexte.class);
    private final SonnerieDesAppareils sonnerie = mock(SonnerieDesAppareils.class);

    private static PasserUnAppel.VueAppel vue(String etat) {
        return new PasserUnAppel.VueAppel("a-1", USAGER, "n-1", "Suivi programmé", true, etat, etat, "inf.tremblay",
                Instant.EPOCH, null, List.of("inf.tremblay"), null, null, false);
    }

    private AppelController appels() {
        when(contextes.depuis(REQUETE)).thenReturn(CONTEXTE);
        return new AppelController(passer, mock(ConsulterLesCorrespondants.class), contextes,
                new AppelController.Annonces(diffuseur, signaux, sonnerie));
    }

    @Test
    @DisplayName("ouvrir, rejoindre, quitter, terminer, annuler et refuser s'annoncent tous, avec la vue rendue")
    void chaqueGesteSAnnonce() {
        AppelController controleur = appels();
        JetonAccesMedia jeton = new JetonAccesMedia("jeton", "appel-a-1", Instant.EPOCH, "ws://media", true, List.of());
        UUID nature = UUID.randomUUID();
        when(passer.ouvrir(CONTEXTE, IdentifiantUsager.de(USAGER), nature, true, null))
                .thenReturn(new PasserUnAppel.AccesAUnAppel(vue("OUVERT"), jeton));
        when(passer.rejoindre(CONTEXTE, "a-1")).thenReturn(new PasserUnAppel.AccesAUnAppel(vue("EN_COURS"), jeton));
        when(passer.quitter(CONTEXTE, "a-1")).thenReturn(vue("ANNULE"));
        when(passer.terminer(CONTEXTE, "a-1")).thenReturn(vue("TERMINE"));
        when(passer.annuler(CONTEXTE, "a-1")).thenReturn(vue("ANNULE"));
        when(passer.refuser(CONTEXTE, "a-1")).thenReturn(vue("REFUSE"));

        assertThat(controleur.ouvrir(REQUETE, new AppelController.DemandeAppel(UUID.fromString(USAGER), nature, true, null))
                .jeton()).isEqualTo("jeton");
        assertThat(controleur.rejoindre(REQUETE, "a-1").appel().etat()).isEqualTo("EN_COURS");
        controleur.quitter(REQUETE, "a-1");
        controleur.terminer(REQUETE, "a-1");
        controleur.annuler(REQUETE, "a-1");
        controleur.refuser(REQUETE, "a-1");

        for (String etat : List.of("OUVERT", "EN_COURS", "TERMINE", "REFUSE")) {
            verify(diffuseur).diffuserUnAppel(USAGER, vue(etat));
            verify(signaux).appel(IdentifiantUsager.de(USAGER), vue(etat));
            // US-634 : chaque geste fait sonner ou taire les téléphones du dossier.
            verify(sonnerie).annoncer(CONTEXTE.etablissement(), vue(etat));
        }
        verify(sonnerie, org.mockito.Mockito.times(2)).annoncer(CONTEXTE.etablissement(), vue("ANNULE"));
        verify(diffuseur, org.mockito.Mockito.times(2)).diffuserUnAppel(USAGER, vue("ANNULE"));
    }

    @Test
    @DisplayName("un message écrit par HTTP s'annonce; une lecture consignée aussi, une lecture sans effet non")
    void messagerieParHttp() {
        EchangerDesMessages echanger = mock(EchangerDesMessages.class);
        AnnoncesDeLaMessagerie annonces = mock(AnnoncesDeLaMessagerie.class);
        when(contextes.depuis(REQUETE)).thenReturn(CONTEXTE);
        CommunicationController controleur = new CommunicationController(mock(ConsulterMesRappels.class), echanger,
                contextes, mock(ConsulterMaMessagerie.class), mock(ReglerLesRappels.class), annonces);
        UUID identifiant = UUID.randomUUID();
        UUID lu = UUID.randomUUID();
        UUID sansEffet = UUID.randomUUID();
        when(echanger.envoyer(CONTEXTE, IdentifiantUsager.de(USAGER), "Bonjour")).thenReturn(identifiant);
        EchangerDesMessages.LectureConsignee lecture =
                new EchangerDesMessages.LectureConsignee(IdentifiantUsager.de(USAGER), "louise");
        when(echanger.marquerLu(CONTEXTE, lu)).thenReturn(Optional.of(lecture));
        when(echanger.marquerLu(CONTEXTE, sansEffet)).thenReturn(Optional.empty());

        assertThat(controleur.envoyer(REQUETE, UUID.fromString(USAGER),
                new CommunicationController.DemandeMessage("Bonjour")).identifiant()).isEqualTo(identifiant.toString());
        controleur.marquerLu(REQUETE, lu);
        controleur.marquerLu(REQUETE, sansEffet);

        verify(annonces).messageEnregistre(CONTEXTE, IdentifiantUsager.de(USAGER), identifiant);
        verify(annonces).lectureConsignee(lecture);
        verify(annonces, never()).lectureConsignee(eq(null));
        verify(annonces, org.mockito.Mockito.times(1)).lectureConsignee(any());
    }

    @Test
    @DisplayName("les lectures passent au cas d'utilisation; le relais média se rend aux noms du client")
    void lectures() {
        AppelController controleur = appels();
        UUID usager = UUID.fromString(USAGER);
        ca.vinaitsolution.telesoin.domain.communication.AccesRelaisMedia relais =
                new ca.vinaitsolution.telesoin.domain.communication.AccesRelaisMedia(List.of("turns:relais:443"),
                        "u", "m", Instant.EPOCH);
        when(passer.rejoindre(CONTEXTE, "a-1")).thenReturn(new PasserUnAppel.AccesAUnAppel(vue("EN_COURS"),
                new JetonAccesMedia("jeton", "appel-a-1", Instant.EPOCH, "ws://media", true, List.of(relais))));
        when(passer.appelsOuvertsDe(CONTEXTE, IdentifiantUsager.de(USAGER))).thenReturn(List.of(vue("OUVERT")));
        when(passer.historique(eq(CONTEXTE), eq(IdentifiantUsager.de(USAGER)), any()))
                .thenReturn(new ca.vinaitsolution.telesoin.domain.partage.Page<>(List.of(vue("TERMINE")), 0, 20, 1));
        when(passer.compteurs(CONTEXTE, 30)).thenReturn(new ca.vinaitsolution.telesoin.domain.communication.DepotAppels
                .CompteursAppels(3, 2, 1, java.time.Duration.ofMinutes(42)));

        assertThat(controleur.rejoindre(REQUETE, "a-1").relais()).singleElement()
                .isEqualTo(new AppelController.VueRelais(List.of("turns:relais:443"), "u", "m", Instant.EPOCH));
        assertThat(controleur.ouverts(REQUETE, usager)).containsExactly(vue("OUVERT"));
        assertThat(controleur.historique(REQUETE, usager, null, null).elements()).containsExactly(vue("TERMINE"));
        assertThat(controleur.compteurs(REQUETE, null)).isEqualTo(new AppelController.VueCompteurs(3, 2, 1, 42));
        controleur.correspondants(REQUETE, usager);
    }
}
