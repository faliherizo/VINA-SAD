package ca.vinaitsolution.telesoin.application.communication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.AppareilsDeSonnerieEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.AppareilsDeSonnerieEnMemoire.PasserelleEnregistreuse;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.domain.communication.EtatAppel;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.AppareilDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.IssueDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.JetonDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.SignalDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.VoieDeSonnerie;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** US-634 (ADR-0251) : inscrire un téléphone à la sonnerie d'un dossier, et le faire sonner ou taire. */
@DisplayName("Sonnerie des appareils par notification poussée (US-634)")
class SonnerieDesAppareilsTest {

    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager USAGER = IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");
    private static final String APNS = "ab".repeat(32);
    private static final String FCM = "jeton-fcm:" + "x".repeat(40);
    private static final String FCM_PROCHE = "jeton-fcm:" + "p".repeat(40);

    private final Clock horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
    private AppareilsDeSonnerieEnMemoire appareils;
    private DepotsEnMemoire.Consentements consentements;
    private EnregistrerUnAppareilDeSonnerie inscrire;

    private static ContexteAutorisation contexte(String qui, Role role) {
        return new ContexteAutorisation(qui, CAPITALE, Set.of(), EnumSet.of(role));
    }

    private Consentement consentir(String proche) {
        Consentement consentement = Consentement.accorder(USAGER, CAPITALE, new Consentement.Beneficiaire(proche,
                new IdentifiantValeur(UUID.randomUUID()), PorteeConsentement.consultationSeule()),
                MAINTENANT.minusSeconds(3600), "inf.tremblay");
        consentements.enregistrer(consentement);
        return consentement;
    }

    @BeforeEach
    void preparer() {
        appareils = new AppareilsDeSonnerieEnMemoire();
        consentements = new DepotsEnMemoire.Consentements();
        inscrire = new EnregistrerUnAppareilDeSonnerie(appareils, consentements, horloge);
    }

    @Test
    @DisplayName("l'usager inscrit son téléphone à son dossier; le même jeton réinscrit remplace l'ancien")
    void usagerInscrit() {
        inscrire.enregistrer(contexte(USAGER.toString(), Role.ROLE_TS_USAGER), USAGER, APNS, "APNS_VOIP");
        inscrire.enregistrer(contexte(USAGER.toString(), Role.ROLE_TS_USAGER), USAGER, APNS, "APNS_VOIP");

        assertThat(appareils.duDossier(CAPITALE, USAGER)).singleElement().satisfies(appareil -> {
            assertThat(appareil.utilisateur()).isEqualTo(USAGER.toString());
            assertThat(appareil.jeton()).isEqualTo(new JetonDeSonnerie(VoieDeSonnerie.APNS_VOIP, APNS));
            assertThat(appareil.enregistreLe()).isEqualTo(MAINTENANT);
        });
    }

    @Test
    @DisplayName("l'équipe n'inscrit pas d'appareil; un proche sans consentement non plus; une voie inconnue est refusée")
    void refus() {
        assertThatThrownBy(() -> inscrire.enregistrer(contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT), USAGER, FCM,
                "FCM")).isInstanceOf(AccesRefuse.class).hasMessageContaining("l'équipe répond depuis son poste");
        assertThatThrownBy(() -> inscrire.enregistrer(contexte("proche.lavoie", Role.ROLE_TS_PROCHE), USAGER, FCM,
                "FCM")).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> inscrire.enregistrer(contexte(USAGER.toString(), Role.ROLE_TS_USAGER), USAGER, FCM,
                "SMS")).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("APNS_VOIP ou FCM");
        assertThatThrownBy(() -> inscrire.enregistrer(contexte(USAGER.toString(), Role.ROLE_TS_USAGER), USAGER, FCM,
                "APNS_VOIP")).isInstanceOf(RegleMetierViolee.class);
        assertThat(appareils.contenu).isEmpty();
    }

    @Test
    @DisplayName("un proche consenti inscrit son téléphone; il ne retire que le sien")
    void procheEtRetrait() {
        consentir("proche.lavoie");
        inscrire.enregistrer(contexte("proche.lavoie", Role.ROLE_TS_PROCHE), USAGER, FCM_PROCHE, "FCM");
        inscrire.enregistrer(contexte(USAGER.toString(), Role.ROLE_TS_USAGER), USAGER, FCM, "FCM");

        inscrire.retirer(contexte("proche.lavoie", Role.ROLE_TS_PROCHE), FCM);
        assertThat(appareils.contenu).hasSize(2);
        inscrire.retirer(contexte("proche.lavoie", Role.ROLE_TS_PROCHE), FCM_PROCHE);
        assertThat(appareils.duDossier(CAPITALE, USAGER)).extracting(AppareilDeSonnerie::utilisateur)
                .containsExactly(USAGER.toString());
        assertThatThrownBy(() -> inscrire.retirer(contexte("proche.lavoie", Role.ROLE_TS_PROCHE), " "))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Nommez le jeton");
        assertThatThrownBy(() -> inscrire.retirer(contexte("proche.lavoie", Role.ROLE_TS_PROCHE), null))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("un appel ouvert fait sonner l'usager et le proche consenti, jamais l'appelant; chacun par sa voie")
    void sonner() {
        Consentement consentement = consentir("proche.lavoie");
        appareils.enregistrer(new AppareilDeSonnerie(CAPITALE, USAGER.toString(), USAGER,
                new JetonDeSonnerie(VoieDeSonnerie.APNS_VOIP, APNS), MAINTENANT));
        appareils.enregistrer(new AppareilDeSonnerie(CAPITALE, "proche.lavoie", USAGER,
                new JetonDeSonnerie(VoieDeSonnerie.FCM, FCM_PROCHE), MAINTENANT));
        PasserelleEnregistreuse apns = new PasserelleEnregistreuse(VoieDeSonnerie.APNS_VOIP);
        PasserelleEnregistreuse fcm = new PasserelleEnregistreuse(VoieDeSonnerie.FCM);
        FaireSonnerLesAppareils sonnerie = new FaireSonnerLesAppareils(appareils, consentements, List.of(apns, fcm),
                horloge);
        UUID appel = UUID.randomUUID();
        Instant ouvertA = MAINTENANT.minusSeconds(10);

        assertThat(sonnerie.annoncer(CAPITALE, new FaireSonnerLesAppareils.AppelAnnonce(appel, USAGER,
                EtatAppel.OUVERT, true, "inf.tremblay", ouvertA))).isEqualTo(new FaireSonnerLesAppareils.Bilan(2, 0, 0));
        assertThat(apns.poussees).singleElement().satisfies(poussee -> assertThat(poussee.signal())
                .isEqualTo(new SignalDeSonnerie(appel, SignalDeSonnerie.Geste.SONNER, true, ouvertA.plusSeconds(120))));
        assertThat(fcm.poussees).hasSize(1);

        // L'usager appelle : son propre téléphone ne sonne pas. Le proche dont l'accès est retiré non plus.
        consentement.revoquer("retrait", MAINTENANT.minusSeconds(1));
        consentements.enregistrer(consentement);
        assertThat(sonnerie.annoncer(CAPITALE, new FaireSonnerLesAppareils.AppelAnnonce(appel, USAGER,
                EtatAppel.OUVERT, false, USAGER.toString(), ouvertA))).isEqualTo(new FaireSonnerLesAppareils.Bilan(0, 0, 0));
    }

    @Test
    @DisplayName("un appel répondu ou clos fait taire; un jeton périmé est retiré; une voie absente ou en panne se compte")
    void taireEtEchecs() {
        appareils.enregistrer(new AppareilDeSonnerie(CAPITALE, USAGER.toString(), USAGER,
                new JetonDeSonnerie(VoieDeSonnerie.APNS_VOIP, APNS), MAINTENANT));
        appareils.enregistrer(new AppareilDeSonnerie(CAPITALE, USAGER.toString(), USAGER,
                new JetonDeSonnerie(VoieDeSonnerie.FCM, FCM), MAINTENANT));
        PasserelleEnregistreuse apns = new PasserelleEnregistreuse(VoieDeSonnerie.APNS_VOIP,
                jeton -> new IssueDeSonnerie.JetonPerime("410"));
        UUID appel = UUID.randomUUID();
        FaireSonnerLesAppareils.AppelAnnonce repondu = new FaireSonnerLesAppareils.AppelAnnonce(appel, USAGER,
                EtatAppel.EN_COURS, true, "inf.tremblay", MAINTENANT);

        FaireSonnerLesAppareils sansFcm = new FaireSonnerLesAppareils(appareils, consentements, List.of(apns), horloge);
        assertThat(sansFcm.annoncer(CAPITALE, repondu)).isEqualTo(new FaireSonnerLesAppareils.Bilan(0, 1, 1));
        assertThat(apns.poussees).singleElement().satisfies(poussee ->
                assertThat(poussee.signal().geste()).isEqualTo(SignalDeSonnerie.Geste.TAIRE));
        assertThat(appareils.duDossier(CAPITALE, USAGER)).extracting(appareil -> appareil.jeton().voie())
                .containsExactly(VoieDeSonnerie.FCM);

        PasserelleEnregistreuse fcmEnPanne = new PasserelleEnregistreuse(VoieDeSonnerie.FCM,
                jeton -> new IssueDeSonnerie.Echec("503", true));
        assertThat(new FaireSonnerLesAppareils(appareils, consentements, List.of(fcmEnPanne), horloge)
                .annoncer(CAPITALE, repondu)).isEqualTo(new FaireSonnerLesAppareils.Bilan(0, 0, 1));
        assertThat(appareils.duDossier(CAPITALE, USAGER)).hasSize(1);
    }
}
