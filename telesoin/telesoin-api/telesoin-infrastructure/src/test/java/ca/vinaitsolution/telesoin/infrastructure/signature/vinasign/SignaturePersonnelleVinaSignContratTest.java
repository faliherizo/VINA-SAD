package ca.vinaitsolution.telesoin.infrastructure.signature.vinasign;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignatureEnConflit;
import ca.vinaitsolution.telesoin.domain.signature.DemandeDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.IssueDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.NiveauDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.PreuveDAuthentification;
import ca.vinaitsolution.telesoin.domain.signature.ServiceDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.SessionDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.QualiteSurPlace;
import ca.vinaitsolution.telesoin.domain.signature.SignataireAtteste;
import ca.vinaitsolution.telesoin.domain.signature.VerificationDuSceau;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.infrastructure.signature.ContratDuServiceDeSignaturePersonnelle;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

/**
 * La signature personnelle contre le <strong>vrai serveur VinaSign</strong> en conteneurs (ADR-0126) : enveloppe en
 * mode « empreinte », signataire « utilisateur de l'application » attesté par Télésoin (VS-044), session intégrée
 * (VS-046), puis signature ou refus joués par l'API du signataire, et sceau horodaté de l'empreinte. Même suite de
 * contrat que le simulateur, et ce que seul le vrai serveur peut dire : niveau renforcé refusé sans seconde preuve,
 * adresse intégrée sur l'interface du signataire, document absent d'une enveloppe « empreinte ».
 */
@EssaiDIntegration
@DisplayName("Devis 4.8 — signature personnelle : vrai serveur VinaSign en conteneurs (ADR-0126)")
class SignaturePersonnelleVinaSignContratTest extends ContratDuServiceDeSignaturePersonnelle {

    private static BacASableVinaSign bacASable;
    private static SignaturePersonnelleVinaSign vinaSign;
    private static SignatureElectroniqueVinaSign cachet;
    private static SignataireVinaSignJoue signataire;

    @BeforeAll
    static void demarrer() throws Exception {
        bacASable = BacASableVinaSign.demarrer();
        AccesVinaSign acces = bacASable.enregistrer(SignatureVinaSignSimuleeTest.paireRsa());
        RestClient client = RestClient.create();
        Clock horloge = Clock.systemUTC();
        cachet = new SignatureElectroniqueVinaSign(acces, new JetonsVinaSign(acces, client, horloge, UUID::randomUUID),
                client, horloge);
        vinaSign = new SignaturePersonnelleVinaSign(acces, new JetonsVinaSign(acces, client, horloge, UUID::randomUUID,
                SignaturePersonnelleVinaSign.PORTEES), new AttestationsVinaSign(acces, horloge, UUID::randomUUID),
                cachet, client, horloge, new SignaturePersonnelleVinaSign.Reglages("utilisateur-application",
                Duration.ofHours(1)));
        signataire = new SignataireVinaSignJoue(bacASable.adresse());
    }

    @AfterAll
    static void arreter() {
        if (bacASable != null) {
            bacASable.close();
        }
    }

    @Override
    protected ServiceDeSignaturePersonnelle service() {
        return vinaSign;
    }

    @Override
    protected void signer(SessionDeSignaturePersonnelle session) {
        signataire.signer(session);
    }

    @Override
    protected void refuser(SessionDeSignaturePersonnelle session) {
        signataire.refuser(session);
    }

    @Test
    @DisplayName("la session s'ouvre au niveau renforcé attesté, sur l'interface du signataire de VinaSign")
    void niveauAtteste() {
        SessionDeSignaturePersonnelle session = vinaSign.ouvrir(demande(empreinte()));

        assertThat(session.adresse().toString()).startsWith(BacASableVinaSign.URL_SIGNATAIRE + "/integre/");
        assertThat(session.expireLe()).isBefore(Instant.now().plus(Duration.ofMinutes(6)));
        var vue = signataire.ouvrir(session);
        assertThat(vue.path("niveauAtteint").asString()).isEqualTo("renforce");
        assertThat(vue.path("originesIntegration").toString()).contains(BacASableVinaSign.ORIGINE_TELESOIN);
    }

    @Test
    @DisplayName("niveau renforcé : sans second facteur attesté (amr = pwd), VinaSign refuse d'ouvrir la session")
    void renforceSansSecondFacteur() {
        DemandeDeSignaturePersonnelle sansOtp = new DemandeDeSignaturePersonnelle(empreinte(),
                UUID.randomUUID().toString(), new SignataireAtteste("inf.roy-" + UUID.randomUUID(), "Marc Roy",
                new PreuveDAuthentification(Instant.now().minusSeconds(10), Set.of("pwd"))), NiveauDeSignature.RENFORCE,
                "fr");

        assertThatThrownBy(() -> vinaSign.ouvrir(sansOtp)).isInstanceOf(ActeDeSignatureEnConflit.class)
                .hasMessageContaining("second facteur");
    }

    @Test
    @DisplayName("niveau simple : le mot de passe seul suffit")
    void simple() {
        EmpreinteDuContenu empreinte = empreinte();
        SessionDeSignaturePersonnelle session = vinaSign.ouvrir(new DemandeDeSignaturePersonnelle(empreinte,
                UUID.randomUUID().toString(), new SignataireAtteste("inf.roy-" + UUID.randomUUID(), "Marc Roy",
                new PreuveDAuthentification(Instant.now().minusSeconds(10), Set.of("pwd"))), NiveauDeSignature.SIMPLE,
                "en"));

        signataire.signer(session);

        assertThat(vinaSign.issue(session.enveloppe(), empreinte).statut())
                .isEqualTo(IssueDeSignaturePersonnelle.Statut.SIGNEE);
    }

    @Test
    @DisplayName("le sceau de la signature est un CMS CAdES horodaté, vérifiable publiquement sur l'empreinte")
    void sceauVerifiable() {
        EmpreinteDuContenu empreinte = empreinte();
        SessionDeSignaturePersonnelle session = vinaSign.ouvrir(demande(empreinte));
        signataire.signer(session);

        var signature = vinaSign.issue(session.enveloppe(), empreinte).signature().orElseThrow();
        VerificationDuSceau verification = cachet.verifier(empreinte, signature.sceau());

        assertThat(signature.sceau().horodate()).isTrue();
        assertThat(verification.valide()).isTrue();
        assertThat(verification.niveau()).contains("CAdES-B-T");
        assertThat(cachet.verifier(empreinte(), signature.sceau()).valide()).isFalse();
    }

    @Test
    @DisplayName("sur place (ADR-0209, VS-ADR-010) : l'écran présente titre, empreinte et qualité, sans document à lire")
    void ecranSurPlace() {
        EmpreinteDuContenu empreinte = empreinte();
        SessionDeSignaturePersonnelle session = vinaSign.ouvrir(demandeSurPlace(empreinte,
                QualiteSurPlace.REPRESENTANT_LEGAL, Optional.of("Léo Roy")));

        var vue = signataire.ouvrir(session);

        assertThat(vue.path("titre").asString()).isEqualTo(SignaturePersonnelleVinaSign.TITRE_SUR_PLACE);
        assertThat(vue.path("empreinte").path("valeur").asString()).isEqualTo(empreinte.hex());
        assertThat(vue.path("qualite").asString()).isEqualTo("representant-legal");
        assertThat(vue.path("represente").asString()).isEqualTo("Léo Roy");
        assertThat(vue.path("documentALire").asBoolean(true)).isFalse();
        assertThat(vue.path("nom").asString()).isEqualTo("Julie Roy");
    }

    @Test
    @DisplayName("écart de VinaSign : l'écran du signataire lit un document qu'une enveloppe « empreinte » n'a pas")
    void documentAbsentDUneEnveloppeEmpreinte() {
        SessionDeSignaturePersonnelle session = vinaSign.ouvrir(demande(empreinte()));

        assertThat(signataire.lireLeDocument(session)).isGreaterThanOrEqualTo(400);
    }
}
