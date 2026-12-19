package ca.vinaitsolution.telesoin.infrastructure.signature.vinasign;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignatureEnConflit;
import ca.vinaitsolution.telesoin.domain.signature.DemandeDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.EnveloppeDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.IssueDeSignaturePersonnelle.Statut;
import ca.vinaitsolution.telesoin.domain.signature.NiveauDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.PreuveDAuthentification;
import ca.vinaitsolution.telesoin.domain.signature.QualiteSurPlace;
import ca.vinaitsolution.telesoin.domain.signature.ServiceDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.SessionDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.SignataireAtteste;
import ca.vinaitsolution.telesoin.domain.signature.SignatureElectroniqueIndisponible;
import ca.vinaitsolution.telesoin.infrastructure.signature.ContratDuServiceDeSignaturePersonnelle;
import com.nimbusds.jwt.SignedJWT;
import java.security.KeyPair;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

/**
 * La signature personnelle par VinaSign contre son simulateur (ADR-0126) : la suite de contrat du port, puis ce que
 * le vrai serveur ne laisse pas provoquer — panne, jeton révoqué, attestation refusée —, et ce qui part chez VinaSign :
 * l'empreinte dans la référence externe, l'attestation (émetteur, audience, sujet, amr, auth_time). Le vrai serveur
 * est éprouvé par {@code SignaturePersonnelleVinaSignContratTest}.
 */
@DisplayName("Devis 4.8 — signature personnelle par VinaSign contre son simulateur (ADR-0126)")
class SignaturePersonnelleVinaSignSimuleeTest extends ContratDuServiceDeSignaturePersonnelle {

    private SimulateurVinaSign simulateur;
    private SignaturePersonnelleVinaSign vinaSign;

    @BeforeEach
    void demarrer() throws Exception {
        KeyPair cles = SignatureVinaSignSimuleeTest.paireRsa();
        simulateur = new SimulateurVinaSign((RSAPublicKey) cles.getPublic());
        AccesVinaSign acces = new AccesVinaSign(simulateur.adresse(), SimulateurVinaSign.EMETTEUR,
                SimulateurVinaSign.CLIENT, (RSAPrivateKey) cles.getPrivate(), Optional.of("cle-1"));
        RestClient client = RestClient.create();
        Clock horloge = Clock.systemUTC();
        vinaSign = new SignaturePersonnelleVinaSign(acces, new JetonsVinaSign(acces, client, horloge, UUID::randomUUID,
                SignaturePersonnelleVinaSign.PORTEES), new AttestationsVinaSign(acces, horloge, UUID::randomUUID),
                new SignatureElectroniqueVinaSign(acces, new JetonsVinaSign(acces, client, horloge, UUID::randomUUID),
                        client, horloge), client, horloge,
                new SignaturePersonnelleVinaSign.Reglages("utilisateur-application", Duration.ofHours(1)));
    }

    @AfterEach
    void arreter() {
        simulateur.close();
    }

    @Override
    protected ServiceDeSignaturePersonnelle service() {
        return vinaSign;
    }

    @Override
    protected void signer(SessionDeSignaturePersonnelle session) {
        simulateur.signer(session.enveloppe().identifiant());
    }

    @Override
    protected void refuser(SessionDeSignaturePersonnelle session) {
        simulateur.refuser(session.enveloppe().identifiant());
    }

    @Test
    @DisplayName("seule l'empreinte part : la référence externe la porte, sans titre ni usager")
    void seuleLEmpreintePart() {
        EmpreinteDuContenu empreinte = empreinte();
        DemandeDeSignaturePersonnelle demande = demande(empreinte);

        vinaSign.ouvrir(demande);

        assertThat(simulateur.derniereReference())
                .isEqualTo("telesoin-sha256-" + empreinte.hex() + "-" + demande.reference());
    }

    @Test
    @DisplayName("sur place (VS-ADR-010) : type, qualité, personne représentée, sans courriel; titre et empreinte déclarés")
    void surPlace() throws Exception {
        EmpreinteDuContenu empreinte = empreinte();
        DemandeDeSignaturePersonnelle demande = demandeSurPlace(empreinte, QualiteSurPlace.REPRESENTANT_LEGAL,
                Optional.of("Léo Roy"));

        vinaSign.ouvrir(demande);

        var signataire = simulateur.dernierSignataire();
        assertThat(signataire.path("type").asString()).isEqualTo("sur-place");
        assertThat(signataire.path("qualite").asString()).isEqualTo("representant-legal");
        assertThat(signataire.path("represente").asString()).isEqualTo("Léo Roy");
        assertThat(signataire.path("nom").asString()).isEqualTo("Julie Roy");
        assertThat(signataire.has("courriel")).isFalse();
        assertThat(signataire.path("sujetExterne").asString()).isEqualTo(demande.signataire().atteste().sujet());
        assertThat(SignedJWT.parse(simulateur.derniereAttestation()).getJWTClaimsSet().getSubject())
                .isEqualTo(demande.signataire().atteste().sujet());
        var enveloppe = simulateur.dernierCorpsDEnveloppe();
        assertThat(enveloppe.path("titre").asString()).isEqualTo(SignaturePersonnelleVinaSign.TITRE_SUR_PLACE);
        assertThat(enveloppe.path("empreinte").path("algorithme").asString()).isEqualTo("sha-256");
        assertThat(enveloppe.path("empreinte").path("valeur").asString()).isEqualTo(empreinte.hex());
    }

    @Test
    @DisplayName("l'usager lui-même ne nomme personne; l'enveloppe d'un professionnel ne déclare ni titre ni empreinte")
    void usagerSurPlace() {
        vinaSign.ouvrir(demandeSurPlace(empreinte(), QualiteSurPlace.USAGER, Optional.empty()));
        assertThat(simulateur.dernierSignataire().path("qualite").asString()).isEqualTo("usager");
        assertThat(simulateur.dernierSignataire().has("represente")).isFalse();

        vinaSign.ouvrir(demande(empreinte()));
        assertThat(simulateur.dernierSignataire().path("type").asString()).isEqualTo("utilisateur-application");
        assertThat(simulateur.dernierSignataire().has("qualite")).isFalse();
        assertThat(simulateur.dernierCorpsDEnveloppe().has("titre")).isFalse();
        assertThat(simulateur.dernierCorpsDEnveloppe().has("empreinte")).isFalse();
    }

    @Test
    @DisplayName("l'attestation porte l'émetteur, l'audience des attestations, le sujet, amr et auth_time réels")
    void attestation() throws Exception {
        Instant authentifieeA = Instant.parse("2026-11-26T14:59:30Z");
        vinaSign.ouvrir(new DemandeDeSignaturePersonnelle(empreinte(), UUID.randomUUID().toString(),
                new SignataireAtteste("inf.tremblay", "Julie Tremblay",
                        new PreuveDAuthentification(authentifieeA, Set.of("pwd", "otp"))), NiveauDeSignature.RENFORCE,
                "fr"));

        var revendications = SignedJWT.parse(simulateur.derniereAttestation()).getJWTClaimsSet();
        assertThat(revendications.getIssuer()).isEqualTo(SimulateurVinaSign.CLIENT);
        assertThat(revendications.getAudience()).containsExactly(SimulateurVinaSign.EMETTEUR + "/attestations");
        assertThat(revendications.getSubject()).isEqualTo("inf.tremblay");
        assertThat(revendications.getStringListClaim("amr")).containsExactly("otp", "pwd");
        assertThat(revendications.getDateClaim("auth_time").toInstant()).isEqualTo(authentifieeA);
        assertThat(revendications.getJWTID()).isNotBlank();
        assertThat(SignedJWT.parse(simulateur.derniereAttestation()).getHeader().getKeyID()).isEqualTo("cle-1");
    }

    @Test
    @DisplayName("attestation refusée par VinaSign : la personne sait qu'il faut son second facteur")
    void attestationRefusee() {
        simulateur.panne(SimulateurVinaSign.Panne.ATTESTATION_REFUSEE);

        assertThatThrownBy(() -> vinaSign.ouvrir(demande(empreinte()))).isInstanceOf(ActeDeSignatureEnConflit.class)
                .hasMessageContaining("seconde preuve").hasMessageContaining("second facteur");
    }

    @Test
    @DisplayName("VinaSign en panne : signature indisponible, jamais une session ou une issue inventée")
    void panne() {
        SessionDeSignaturePersonnelle session = vinaSign.ouvrir(demande(empreinte()));
        simulateur.panne(SimulateurVinaSign.Panne.SERVEUR_EN_PANNE);

        assertThatThrownBy(() -> vinaSign.ouvrir(demande(empreinte())))
                .isInstanceOf(SignatureElectroniqueIndisponible.class);
        assertThatThrownBy(() -> vinaSign.issue(session.enveloppe(), empreinte()))
                .isInstanceOf(SignatureElectroniqueIndisponible.class);
    }

    @Test
    @DisplayName("jeton révoqué : indisponible, et le jeton est oublié pour l'appel suivant")
    void jetonRevoque() {
        EmpreinteDuContenu empreinte = empreinte();
        SessionDeSignaturePersonnelle session = vinaSign.ouvrir(demande(empreinte));
        simulateur.panne(SimulateurVinaSign.Panne.JETON_REVOQUE);

        assertThatThrownBy(() -> vinaSign.issue(session.enveloppe(), empreinte))
                .isInstanceOf(SignatureElectroniqueIndisponible.class);
        simulateur.panne(SimulateurVinaSign.Panne.AUCUNE);
        assertThat(vinaSign.issue(session.enveloppe(), empreinte).statut()).isEqualTo(Statut.EN_COURS);
    }

    @Test
    @DisplayName("annuler une enveloppe signée : VinaSign refuse, l'abandon n'est pas acquis par erreur")
    void annulerApresSignature() {
        EmpreinteDuContenu empreinte = empreinte();
        SessionDeSignaturePersonnelle session = vinaSign.ouvrir(demande(empreinte));
        simulateur.signer(session.enveloppe().identifiant());

        vinaSign.annuler(session.enveloppe());

        assertThat(vinaSign.issue(session.enveloppe(), empreinte).statut()).isEqualTo(Statut.SIGNEE);
    }

    @Test
    @DisplayName("statuts de VinaSign traduits : expirée, et signataire « signe » d'une enveloppe encore envoyée")
    void statuts() {
        assertThat(SignaturePersonnelleVinaSign.statut("expiree", "en-attente")).isEqualTo(Statut.EXPIREE);
        assertThat(SignaturePersonnelleVinaSign.statut("envoyee", "signe")).isEqualTo(Statut.SIGNEE);
        assertThat(SignaturePersonnelleVinaSign.statut("envoyee", "en-attente")).isEqualTo(Statut.EN_COURS);
        assertThat(vinaSign.fournisseur()).isEqualTo("vinasign");
    }

    @Test
    @DisplayName("une enveloppe inconnue de VinaSign n'est jamais dite signée")
    void inconnueChezVinaSign() {
        assertThatThrownBy(() -> vinaSign.annuler(new EnveloppeDeSignature(UUID.randomUUID().toString())))
                .isInstanceOf(ActeDeSignatureEnConflit.class);
    }

    @Test
    @DisplayName("une clé que le signataire JOSE refuse (trop courte) : indisponible, aucune attestation inventée")
    void cleInutilisable() throws Exception {
        java.security.KeyPairGenerator generateur = java.security.KeyPairGenerator.getInstance("RSA");
        generateur.initialize(1024);
        AccesVinaSign courte = new AccesVinaSign(simulateur.adresse(), SimulateurVinaSign.EMETTEUR,
                SimulateurVinaSign.CLIENT, (RSAPrivateKey) generateur.generateKeyPair().getPrivate(), Optional.empty());
        AttestationsVinaSign attestations = new AttestationsVinaSign(courte, Clock.systemUTC(), UUID::randomUUID);

        assertThatThrownBy(() -> attestations.attester(new SignataireAtteste("s", "Nom",
                new PreuveDAuthentification(Instant.now(), Set.of("pwd"))))).isInstanceOf(SignatureElectroniqueIndisponible.class);
    }
}
