package ca.vinaitsolution.telesoin.domain.servicerendu;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * ADR-0209 — critère 7.6 : l'usager, ou son représentant, signe sur place dans une session du fournisseur de
 * signature. Le récapitulatif le dit, la preuve nomme l'enveloppe et n'a pas de tracé, et le port se ferme à défaut de
 * fournisseur.
 */
@DisplayName("Signature de l'usager sur place (critère 7.6, ADR-0209)")
class SignatureSurPlaceTest {

    private static final String SERVICE = "Service : Soins infirmiers";
    private static final IdentifiantEtablissement ETABLISSEMENT = IdentifiantEtablissement.capitaleNationale();

    @Test
    @DisplayName("le récapitulatif signé sur place nomme le signataire, sa qualité et le fournisseur de la session")
    void recapitulatif() {
        String recapitulatif = SignatureDeLUsager.recapitulerSurPlace(SERVICE + "\n", " Marc Tremblay ",
                QualiteDuSignataire.REPRESENTANT, "vinasign");

        assertThat(recapitulatif).isEqualTo(SERVICE + "\nSignataire : Marc Tremblay (son représentant)\nSignature : "
                + "en personne, sur l'appareil de l'intervenant, dans une session de vinasign");
        assertThatThrownBy(() -> SignatureDeLUsager.recapitulerSurPlace(" ", "Marc", QualiteDuSignataire.USAGER,
                "vinasign")).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("vide");
    }

    @Test
    @DisplayName("signée sur place, la preuve nomme l'enveloppe, n'a pas de tracé, et reste intègre")
    void signeeSurPlace() {
        String recapitulatif = SignatureDeLUsager.recapitulerSurPlace(SERVICE, "Louise Tremblay",
                QualiteDuSignataire.USAGER, "vinasign");

        SignatureDeLUsager signature = SignatureDeLUsager.signeeSurPlace("Louise Tremblay", QualiteDuSignataire.USAGER,
                recapitulatif, PreuvesDeConfirmationTest.sceau(recapitulatif), "env-12345678");

        assertThat(signature.enveloppe()).contains("env-12345678");
        assertThat(signature.trace()).isEmpty();
        assertThat(signature.estIntegre()).isTrue();
        assertThat(PreuvesDeConfirmationTest.signatureTracee().enveloppe()).isEmpty();
    }

    @Test
    @DisplayName("refusée : un sceau sur un autre texte, une enveloppe vide ou trop longue, ou un tracé avec l'enveloppe")
    void refusee() {
        String recapitulatif = SignatureDeLUsager.recapitulerSurPlace(SERVICE, "Louise", QualiteDuSignataire.USAGER,
                "vinasign");
        SceauDeLaPreuve sceau = PreuvesDeConfirmationTest.sceau(recapitulatif);

        assertThatThrownBy(() -> SignatureDeLUsager.signeeSurPlace("Louise", QualiteDuSignataire.USAGER,
                recapitulatif + " ", sceau, "env-12345678")).hasMessageContaining("ne porte pas");
        assertThatThrownBy(() -> SignatureDeLUsager.signeeSurPlace("Louise", QualiteDuSignataire.USAGER,
                recapitulatif, sceau, " ")).hasMessageContaining("nomme l'enveloppe");
        assertThatThrownBy(() -> SignatureDeLUsager.signeeSurPlace("Louise", QualiteDuSignataire.USAGER,
                recapitulatif, sceau, "e".repeat(101))).hasMessageContaining("nomme l'enveloppe");
        assertThatThrownBy(() -> new SignatureDeLUsager("Louise", QualiteDuSignataire.USAGER,
                Optional.of(new TraceManuscrite(PreuvesDeConfirmationTest.TRACE)), recapitulatif, sceau,
                Optional.of("env-12345678"))).hasMessageContaining("sans tracé");
        assertThat(new SignatureDeLUsager("Louise", QualiteDuSignataire.USAGER, Optional.empty(), recapitulatif, sceau,
                null).enveloppe()).isEmpty();
    }

    @Test
    @DisplayName("sans fournisseur branché, rien n'est offert et toute demande est refusée")
    void aucune() {
        AucuneSignatureSurPlace aucune = new AucuneSignatureSurPlace();

        assertThat(aucune.offre(ETABLISSEMENT)).isEmpty();
        assertThatThrownBy(() -> aucune.ouvrir(demande())).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("n'est pas offerte");
        assertThatThrownBy(() -> aucune.sceauDeLaSignature(ETABLISSEMENT, "e", "f"))
                .hasMessageContaining("n'est pas offerte");
        assertThatThrownBy(() -> aucune.annuler(ETABLISSEMENT, "e", "f")).hasMessageContaining("n'est pas offerte");
        assertThat(AucuneSignatureSurPlace.nonOfferte().motif()).isPresent();
    }

    @Test
    @DisplayName("la demande, l'offre et la session exigent chacune leurs parties")
    void parties() {
        DemandeDeSignatureSurPlace demande = demande();

        assertThat(demande.signataire().represente()).isEmpty();
        assertThat(demande.accompagnant().methodes()).containsExactly("pwd");
        assertThat(new DemandeDeSignatureSurPlace.Signataire("Marc", QualiteDuSignataire.REPRESENTANT,
                Optional.of("Louise")).represente()).contains("Louise");
        assertThat(new DemandeDeSignatureSurPlace.Accompagnant("inf", Instant.EPOCH, null).methodes()).isEmpty();
        assertThatThrownBy(() -> new DemandeDeSignatureSurPlace(null, "f", "r", demande.signataire(),
                demande.accompagnant(), "fr")).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new DemandeDeSignatureSurPlace(ETABLISSEMENT, "f", "r", demande.signataire(),
                demande.accompagnant(), null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new DemandeDeSignatureSurPlace.Signataire("Marc", null, Optional.empty()))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new DemandeDeSignatureSurPlace.Accompagnant("inf", null, Set.of()))
                .isInstanceOf(NullPointerException.class);
        assertThat(new OffreDeSignatureSurPlace("vinasign", "https://signer.essai").origine())
                .isEqualTo("https://signer.essai");
        assertThatThrownBy(() -> new OffreDeSignatureSurPlace("vinasign", null))
                .isInstanceOf(NullPointerException.class);
        assertThat(new SessionDeSignatureSurPlace("e", "https://signer.essai/integre/j", "https://signer.essai",
                Instant.EPOCH).expireLe()).isEqualTo(Instant.EPOCH);
        assertThatThrownBy(() -> new SessionDeSignatureSurPlace("e", "a", "o", null))
                .isInstanceOf(NullPointerException.class);
    }

    private static DemandeDeSignatureSurPlace demande() {
        return new DemandeDeSignatureSurPlace(ETABLISSEMENT, SceauDeLaPreuve.empreinteDe("x"), "reference-1",
                new DemandeDeSignatureSurPlace.Signataire("Louise", QualiteDuSignataire.USAGER, null),
                new DemandeDeSignatureSurPlace.Accompagnant("inf", Instant.EPOCH, Set.of("pwd")), "fr");
    }
}
