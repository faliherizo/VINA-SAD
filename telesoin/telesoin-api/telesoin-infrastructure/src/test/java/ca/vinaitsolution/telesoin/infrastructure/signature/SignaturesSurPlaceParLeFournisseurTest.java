package ca.vinaitsolution.telesoin.infrastructure.signature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.signature.SignaturesPersonnelles;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.servicerendu.DemandeDeSignatureSurPlace;
import ca.vinaitsolution.telesoin.domain.servicerendu.QualiteDuSignataire;
import ca.vinaitsolution.telesoin.domain.servicerendu.SceauDeLaPreuve;
import ca.vinaitsolution.telesoin.domain.servicerendu.SessionDeSignatureSurPlace;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignatureEnConflit;
import ca.vinaitsolution.telesoin.domain.signature.DemandeDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.EnveloppeDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.IssueDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.IssueDeSignaturePersonnelle.Statut;
import ca.vinaitsolution.telesoin.domain.signature.NiveauDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.QualiteSurPlace;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import ca.vinaitsolution.telesoin.domain.signature.ServiceDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.SessionDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.SignataireSurPlace;
import ca.vinaitsolution.telesoin.domain.signature.VoieDeSignatureNonOfferte;
import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * ADR-0209 — la signature sur place du suivi des services rendus, traduite vers le port de signature personnelle : un
 * signataire « sur place » dont l'intervenante présente est attestée, l'empreinte du récapitulatif, le niveau retenu; et
 * les refus du fournisseur devenus des refus qui disent quoi faire.
 */
@DisplayName("Signature de l'usager sur place par le fournisseur de signature personnelle (ADR-0209)")
class SignaturesSurPlaceParLeFournisseurTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final String ORIGINE = "https://signer.vinasign.essai";
    private static final String EMPREINTE = SceauDeLaPreuve.empreinteDe("récapitulatif");
    private static final String ENVELOPPE = "enveloppe-0001";
    private static final Instant LE = Instant.parse("2027-03-02T15:00:00Z");

    private final Fournisseur fournisseur = new Fournisseur();
    private SignaturesSurPlaceParLeFournisseur surPlace;

    /** Un fournisseur de signature personnelle d'essai, qu'on fait répondre. */
    private static final class Fournisseur implements ServiceDeSignaturePersonnelle {

        private final List<DemandeDeSignaturePersonnelle> demandes = new ArrayList<>();
        private final List<EnveloppeDeSignature> annulees = new ArrayList<>();
        private IssueDeSignaturePersonnelle issue = IssueDeSignaturePersonnelle.sans(Statut.EN_COURS);
        private boolean refuse;

        @Override
        public String fournisseur() {
            return "vinasign";
        }

        @Override
        public SessionDeSignaturePersonnelle ouvrir(DemandeDeSignaturePersonnelle demande) {
            refuser();
            demandes.add(demande);
            return new SessionDeSignaturePersonnelle(new EnveloppeDeSignature(ENVELOPPE),
                    URI.create(ORIGINE + "/integre/jeton"), LE.plusSeconds(300));
        }

        @Override
        public IssueDeSignaturePersonnelle issue(EnveloppeDeSignature enveloppe, EmpreinteDuContenu empreinte) {
            refuser();
            return issue;
        }

        @Override
        public void annuler(EnveloppeDeSignature enveloppe) {
            annulees.add(enveloppe);
        }

        private void refuser() {
            if (refuse) {
                throw new ActeDeSignatureEnConflit("VinaSign refuse.");
            }
        }

        void signee(String empreinte) {
            issue = IssueDeSignaturePersonnelle.signee(new IssueDeSignaturePersonnelle.SignatureRecueillie("s-1", LE,
                    new SceauElectronique("vinasign", new EmpreinteDuContenu(empreinte), Optional.of("Q01T"), true,
                            LE)));
        }
    }

    @BeforeEach
    void preparer() {
        surPlace = new SignaturesSurPlaceParLeFournisseur(new SignaturesPersonnelles(List.of(fournisseur),
                etablissement -> Optional.empty()), Map.of(ICI.code(), "vinasign"), Map.of("vinasign", ORIGINE),
                NiveauDeSignature.SIMPLE);
    }

    private static DemandeDeSignatureSurPlace demande(QualiteDuSignataire qualite, Optional<String> represente) {
        return new DemandeDeSignatureSurPlace(ICI, EMPREINTE, "reference-0001",
                new DemandeDeSignatureSurPlace.Signataire("Marc Tremblay", qualite, represente),
                new DemandeDeSignatureSurPlace.Accompagnant("inf.a", LE.minusSeconds(60), Set.of("pwd")), "fr");
    }

    @Test
    @DisplayName("offerte dans l'établissement qui l'a retenue, avec l'origine de l'interface; ailleurs, rien")
    void offre() {
        assertThat(surPlace.offre(ICI)).hasValueSatisfying(offre -> {
            assertThat(offre.fournisseur()).isEqualTo("vinasign");
            assertThat(offre.origine()).isEqualTo(ORIGINE);
        });
        assertThat(surPlace.offre(new IdentifiantEtablissement("AUTRE"))).isEmpty();
        assertThatThrownBy(() -> surPlace.ouvrir(new DemandeDeSignatureSurPlace(new IdentifiantEtablissement("AUTRE"),
                EMPREINTE, "reference-0001", demande(QualiteDuSignataire.USAGER, Optional.empty()).signataire(),
                demande(QualiteDuSignataire.USAGER, Optional.empty()).accompagnant(), "fr")))
                .hasMessageContaining("n'est pas offerte");
    }

    @Test
    @DisplayName("l'ouverture désigne un signataire sur place, au nom de l'usager, attesté par l'intervenante")
    void ouvrir() {
        SessionDeSignatureSurPlace session = surPlace.ouvrir(demande(QualiteDuSignataire.REPRESENTANT,
                Optional.of("Tremblay, Louise")));

        assertThat(session.enveloppe()).isEqualTo(ENVELOPPE);
        assertThat(session.adresse()).isEqualTo(ORIGINE + "/integre/jeton");
        assertThat(session.origine()).isEqualTo(ORIGINE);
        DemandeDeSignaturePersonnelle transmise = fournisseur.demandes.getFirst();
        SignataireSurPlace signataire = (SignataireSurPlace) transmise.signataire();
        assertThat(signataire.qualite()).isEqualTo(QualiteSurPlace.REPRESENTANT_LEGAL);
        assertThat(signataire.represente()).contains("Tremblay, Louise");
        assertThat(signataire.atteste().sujet()).isEqualTo("inf.a");
        assertThat(signataire.atteste().preuve().methodes()).containsExactly("pwd");
        assertThat(transmise.empreinte().hex()).isEqualTo(EMPREINTE);
        assertThat(transmise.niveau()).isEqualTo(NiveauDeSignature.SIMPLE);
        assertThat(SignaturesSurPlaceParLeFournisseur.qualite(QualiteDuSignataire.USAGER))
                .isEqualTo(QualiteSurPlace.USAGER);
    }

    @Test
    @DisplayName("signée, le sceau du fournisseur sur l'empreinte demandée; autrement, un refus qui dit quoi faire")
    void sceau() {
        assertThatThrownBy(() -> surPlace.sceauDeLaSignature(ICI, ENVELOPPE, EMPREINTE))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Faites signer de nouveau");
        fournisseur.signee(SceauDeLaPreuve.empreinteDe("autre"));
        assertThatThrownBy(() -> surPlace.sceauDeLaSignature(ICI, ENVELOPPE, EMPREINTE))
                .hasMessageContaining("Faites signer de nouveau");
        fournisseur.signee(EMPREINTE);

        SceauDeLaPreuve sceau = surPlace.sceauDeLaSignature(ICI, ENVELOPPE, EMPREINTE);

        assertThat(sceau.fournisseur()).isEqualTo("vinasign");
        assertThat(sceau.empreinte()).isEqualTo(EMPREINTE);
        assertThat(sceau.signature()).contains("Q01T");
        assertThat(sceau.horodate()).isTrue();
    }

    @Test
    @DisplayName("l'annulation abandonne une enveloppe non signée; signée, elle invite à confirmer")
    void annuler() {
        surPlace.annuler(ICI, ENVELOPPE, EMPREINTE);
        assertThat(fournisseur.annulees).containsExactly(new EnveloppeDeSignature(ENVELOPPE));

        fournisseur.signee(EMPREINTE);
        assertThatThrownBy(() -> surPlace.annuler(ICI, ENVELOPPE, EMPREINTE)).hasMessageContaining("confirmez");
    }

    @Test
    @DisplayName("le fournisseur refuse : un refus de la confirmation, ni conflit ni signature inventée")
    void refus() {
        fournisseur.refuse = true;

        assertThatThrownBy(() -> surPlace.ouvrir(demande(QualiteDuSignataire.USAGER, Optional.empty())))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("rouvrez la signature");
        assertThatThrownBy(() -> surPlace.sceauDeLaSignature(ICI, ENVELOPPE, EMPREINTE))
                .hasMessageContaining("rouvrez la signature");
        assertThatThrownBy(() -> surPlace.annuler(ICI, ENVELOPPE, EMPREINTE))
                .hasMessageContaining("rouvrez la signature");
        assertThatThrownBy(() -> surPlace.sceauDeLaSignature(ICI, "x", EMPREINTE))
                .hasMessageContaining("Identifiant d'enveloppe invalide");
    }

    @Test
    @DisplayName("un fournisseur retenu mais non configuré fait refuser le démarrage")
    void nonConfigure() {
        assertThatThrownBy(() -> new SignaturesSurPlaceParLeFournisseur(SignaturesPersonnelles.aucune(),
                Map.of(ICI.code(), "vinasign"), Map.of(), NiveauDeSignature.SIMPLE))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("ADR-0209");
    }

    @Test
    @DisplayName("US-636 — retenu par paramètre sans origine configurée : refusé, jamais une autre voie")
    void retenuParParametreSansOrigine() {
        SignaturesSurPlaceParLeFournisseur parParametre = new SignaturesSurPlaceParLeFournisseur(
                SignaturesPersonnelles.aucune(), etablissement -> Optional.of("vinasign"), Map.of(),
                NiveauDeSignature.SIMPLE);

        assertThatThrownBy(() -> parParametre.offre(ICI)).isInstanceOf(VoieDeSignatureNonOfferte.class)
                .hasMessageContaining("signatureSurPlaceFournisseur");
    }
}
