package ca.vinaitsolution.telesoin.domain.signature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.signature.IssueDeSignaturePersonnelle.Statut;
import ca.vinaitsolution.telesoin.domain.signature.SignaturePersonnelleEnCours.Etat;
import java.net.URI;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Devis 4.8 — signature personnelle chez le fournisseur : objets du domaine (ADR-0126)")
class SignaturePersonnelleTest {

    static final Instant LE = Instant.parse("2026-11-26T15:00:00Z");
    static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    static final EnveloppeDeSignature ENVELOPPE = new EnveloppeDeSignature(UUID.randomUUID().toString());
    static final PreuveDAuthentification PREUVE = new PreuveDAuthentification(LE.minusSeconds(30), Set.of("pwd", "otp"));
    static final DocumentSignable DOCUMENT = new DocumentSignable(new DocumentSignable.Reference(
            new TypeDeDocument("version-de-plan"), "plan-1-v1"), ICI, USAGER, "inf.tremblay", "PTI", "contenu=1");

    static SignaturePersonnelleEnCours ouverte() {
        return SignaturePersonnelleEnCours.ouverte(ENVELOPPE, "vinasign", DOCUMENT, new SignaturePersonnelleEnCours.Demande(
                DOCUMENT.reference(), Etape.SIGNATURE, DOCUMENT.empreinte(), "inf.tremblay", NiveauDeSignature.RENFORCE,
                PREUVE), LE);
    }

    static SceauElectronique sceau() {
        return new SceauElectronique("vinasign", DOCUMENT.empreinte(), Optional.of("QUJD"), true, LE);
    }

    @Nested
    @DisplayName("valeurs")
    class Valeurs {

        @Test
        @DisplayName("niveau : un code du référentiel du fournisseur; renforcé et simple nommés")
        void niveau() {
            assertThat(NiveauDeSignature.RENFORCE.code()).isEqualTo("renforce");
            assertThat(NiveauDeSignature.SIMPLE.code()).isEqualTo("simple");
            assertThatThrownBy(() -> new NiveauDeSignature("Renforcé")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new NiveauDeSignature(null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("preuve d'authentification : méthodes RFC 8176, écrites triées, relues telles quelles")
        void preuve() {
            assertThat(PREUVE.methodesEnTexte()).isEqualTo("otp pwd");
            assertThat(PreuveDAuthentification.lue(LE, "otp pwd")).isEqualTo(new PreuveDAuthentification(LE,
                    Set.of("pwd", "otp")));
            assertThat(PreuveDAuthentification.lue(LE, " ").methodes()).isEmpty();
            assertThat(PreuveDAuthentification.lue(LE, null).methodes()).isEmpty();
            assertThat(new PreuveDAuthentification(LE, null).methodes()).isEmpty();
            assertThatThrownBy(() -> new PreuveDAuthentification(LE, Set.of("OTP!")))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PreuveDAuthentification(null, Set.of())).isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("enveloppe : identifiant opaque borné")
        void enveloppe() {
            assertThatThrownBy(() -> new EnveloppeDeSignature("court")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EnveloppeDeSignature(null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EnveloppeDeSignature("../../etc/passwd")).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("signataire attesté : sujet et nom bornés, preuve obligatoire")
        void signataire() {
            assertThat(new SignataireAtteste("inf.tremblay", "Julie Tremblay", PREUVE).nom()).isEqualTo("Julie Tremblay");
            assertThatThrownBy(() -> new SignataireAtteste(" ", "J", PREUVE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SignataireAtteste(null, "J", PREUVE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SignataireAtteste("x".repeat(301), "J", PREUVE))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SignataireAtteste("s", " ", PREUVE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SignataireAtteste("s", null, PREUVE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SignataireAtteste("s", "x".repeat(201), PREUVE))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SignataireAtteste("s", "J", null)).isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("demande : référence opaque et langue à deux lettres; aucun contenu, seulement l'empreinte")
        void demande() {
            SignataireAtteste signataire = new SignataireAtteste("s", "J", PREUVE);
            String reference = UUID.randomUUID().toString();
            assertThat(new DemandeDeSignaturePersonnelle(DOCUMENT.empreinte(), reference, signataire,
                    NiveauDeSignature.SIMPLE, "en").langue()).isEqualTo("en");
            assertThatThrownBy(() -> new DemandeDeSignaturePersonnelle(DOCUMENT.empreinte(), "Note de Paul", signataire,
                    NiveauDeSignature.SIMPLE, "fr")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DemandeDeSignaturePersonnelle(DOCUMENT.empreinte(), null, signataire,
                    NiveauDeSignature.SIMPLE, "fr")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DemandeDeSignaturePersonnelle(DOCUMENT.empreinte(), reference, signataire,
                    NiveauDeSignature.SIMPLE, "fra")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DemandeDeSignaturePersonnelle(DOCUMENT.empreinte(), reference, signataire,
                    NiveauDeSignature.SIMPLE, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DemandeDeSignaturePersonnelle(null, reference, signataire,
                    NiveauDeSignature.SIMPLE, "fr")).isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("session : enveloppe, adresse et échéance obligatoires")
        void session() {
            assertThat(new SessionDeSignaturePersonnelle(ENVELOPPE, URI.create("https://s/integre/x"), LE).expireLe())
                    .isEqualTo(LE);
            assertThatThrownBy(() -> new SessionDeSignaturePersonnelle(ENVELOPPE, null, LE))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    @Nested
    @DisplayName("issue chez le fournisseur")
    class Issue {

        @Test
        @DisplayName("seule une issue signée porte la signature recueillie")
        void signeeSeulement() {
            var recueillie = new IssueDeSignaturePersonnelle.SignatureRecueillie("s-1", LE, sceau());
            assertThat(IssueDeSignaturePersonnelle.signee(recueillie).signature()).contains(recueillie);
            assertThat(IssueDeSignaturePersonnelle.sans(Statut.REFUSEE).signature()).isEmpty();
            assertThat(new IssueDeSignaturePersonnelle(Statut.EN_COURS, null).signature()).isEmpty();
            assertThatThrownBy(() -> IssueDeSignaturePersonnelle.sans(Statut.SIGNEE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new IssueDeSignaturePersonnelle(Statut.REFUSEE, Optional.of(recueillie)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new IssueDeSignaturePersonnelle.SignatureRecueillie(" ", LE, sceau()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new IssueDeSignaturePersonnelle.SignatureRecueillie(null, LE, sceau()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new IssueDeSignaturePersonnelle.SignatureRecueillie("s", null, sceau()))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    @Nested
    @DisplayName("signature en cours")
    class EnCours {

        @Test
        @DisplayName("ouverte : en cours, en attente, sans clôture")
        void ouverteEnAttente() {
            SignaturePersonnelleEnCours ouverte = ouverte();

            assertThat(ouverte.etat()).isEqualTo(Etat.EN_COURS);
            assertThat(ouverte.estEnAttente()).isTrue();
            assertThat(ouverte.close()).isEmpty();
            assertThat(ouverte.etablissement()).isEqualTo(ICI);
            assertThat(ouverte.usager()).isEqualTo(USAGER);
        }

        @Test
        @DisplayName("seule la personne qui l'a ouverte la conclut")
        void personne() {
            ouverte().exigerLaPersonne("inf.tremblay");
            assertThatThrownBy(() -> ouverte().exigerLaPersonne("sup.roy")).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("suit le fournisseur, puis se clôt; un événement en retard ne rouvre rien")
        void selon() {
            SignaturePersonnelleEnCours ouverte = ouverte();
            SignaturePersonnelleEnCours signee = ouverte.selon(Statut.SIGNEE, LE);

            assertThat(ouverte.selon(Statut.EN_COURS, LE)).isSameAs(ouverte);
            assertThat(signee.etat()).isEqualTo(Etat.SIGNEE);
            assertThat(signee.close()).isEmpty();
            assertThat(signee.selon(Statut.SIGNEE, LE)).isSameAs(signee);
            SignaturePersonnelleEnCours refusee = ouverte.selon(Statut.REFUSEE, LE);
            assertThat(refusee.etat()).isEqualTo(Etat.REFUSEE);
            assertThat(refusee.close()).contains(LE);
            assertThat(refusee.estEnAttente()).isFalse();
            assertThat(refusee.selon(Statut.SIGNEE, LE)).isSameAs(refusee);
            assertThat(signee.selon(Statut.ANNULEE, LE).etat()).isEqualTo(Etat.ANNULEE);
            assertThat(ouverte.selon(Statut.EXPIREE, LE).etat()).isEqualTo(Etat.EXPIREE);
        }

        @Test
        @DisplayName("conclue : close, et ne se conclut plus")
        void conclue() {
            SignaturePersonnelleEnCours conclue = ouverte().selon(Statut.SIGNEE, LE).conclue(LE);

            assertThat(conclue.etat()).isEqualTo(Etat.CONCLUE);
            assertThat(conclue.close()).contains(LE);
            assertThatThrownBy(() -> conclue.conclue(LE)).isInstanceOf(ActeDeSignatureEnConflit.class)
                    .hasMessageContaining("conclue");
            assertThatThrownBy(conclue::exigerEnAttente).isInstanceOf(ActeDeSignatureEnConflit.class);
        }

        @Test
        @DisplayName("la preuve reprend ce qui a été attesté et ce que le fournisseur atteste")
        void preuve() {
            PreuveDeSignaturePersonnelle preuve = ouverte().preuve(new IssueDeSignaturePersonnelle.SignatureRecueillie(
                    "s-1", LE, sceau()));

            assertThat(preuve).isEqualTo(new PreuveDeSignaturePersonnelle("vinasign", ENVELOPPE, "s-1",
                    NiveauDeSignature.RENFORCE, PREUVE, LE));
            assertThatThrownBy(() -> new PreuveDeSignaturePersonnelle("vinasign", ENVELOPPE, " ",
                    NiveauDeSignature.RENFORCE, PREUVE, LE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PreuveDeSignaturePersonnelle("vinasign", ENVELOPPE, null,
                    NiveauDeSignature.RENFORCE, PREUVE, LE)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("tout est obligatoire")
        void obligatoires() {
            var demande = ouverte().demande();
            assertThatThrownBy(() -> new SignaturePersonnelleEnCours(null, "v", ICI, USAGER, demande, Etat.EN_COURS, LE,
                    Optional.empty())).isInstanceOf(NullPointerException.class);
            assertThat(new SignaturePersonnelleEnCours(ENVELOPPE, "v", ICI, USAGER, demande, Etat.EN_COURS, LE, null)
                    .close()).isEmpty();
            assertThatThrownBy(() -> new SignaturePersonnelleEnCours.Demande(DOCUMENT.reference(), null,
                    DOCUMENT.empreinte(), "i", NiveauDeSignature.SIMPLE, PREUVE)).isInstanceOf(NullPointerException.class);
        }
    }

    @Nested
    @DisplayName("événement reçu")
    class Evenement {

        @Test
        @DisplayName("identifiant et type bornés; l'annonce est facultative")
        void evenement() {
            EvenementDeSignatureRecu recu = new EvenementDeSignatureRecu("vinasign", UUID.randomUUID().toString(),
                    "signer.signed", ENVELOPPE, null, LE);
            assertThat(recu.annonce()).isEmpty();
            assertThatThrownBy(() -> new EvenementDeSignatureRecu("vinasign", "x", "signer.signed", ENVELOPPE,
                    Optional.empty(), LE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EvenementDeSignatureRecu("vinasign", null, "signer.signed", ENVELOPPE,
                    Optional.empty(), LE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EvenementDeSignatureRecu("vinasign", UUID.randomUUID().toString(), "X",
                    ENVELOPPE, Optional.empty(), LE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EvenementDeSignatureRecu("vinasign", UUID.randomUUID().toString(), null,
                    ENVELOPPE, Optional.empty(), LE)).isInstanceOf(RegleMetierViolee.class);
        }
    }
}
