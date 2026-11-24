package ca.vinaitsolution.telesoin.domain.signature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("Devis 4.8 — le sceau électronique d'un acte et sa vérification (ADR-0093)")
class SceauElectroniqueTest {

    static final EmpreinteDuContenu EMPREINTE = EmpreinteDuContenu.de("nature=version-de-plan\n");
    static final Instant LE = Instant.parse("2026-11-24T15:00:00Z");

    @Test
    @DisplayName("un sceau interne n'a ni signature ni horodatage; un sceau tiers porte son CMS horodaté")
    void sceaux() {
        SceauElectronique interne = new SceauElectronique("interne", EMPREINTE, null, false, LE);
        SceauElectronique tiers = new SceauElectronique("vinasign", EMPREINTE, Optional.of("MIAGCSqG+/=="), true, LE);

        assertThat(interne.signature()).isEmpty();
        assertThat(interne.estDe("interne")).isTrue();
        assertThat(interne.estDe("vinasign")).isFalse();
        assertThat(tiers.signature()).contains("MIAGCSqG+/==");
        assertThat(tiers.horodate()).isTrue();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"Vinasign", "x", "vina sign", "un-code-beaucoup-trop-long-pour-un-fournisseur-de-signature"})
    @DisplayName("le fournisseur est un code court en minuscules")
    void fournisseurInvalide(String fournisseur) {
        assertThatThrownBy(() -> new SceauElectronique(fournisseur, EMPREINTE, Optional.empty(), false, LE))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Fournisseur de signature invalide");
    }

    @Test
    @DisplayName("la signature est un CMS en base64, borné à la taille admise par le fournisseur")
    void signatureInvalide() {
        assertThatThrownBy(() -> new SceauElectronique("vinasign", EMPREINTE, Optional.of("pas du base64 !"), false, LE))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("base64");
        String tropLongue = "A".repeat(SceauElectronique.LONGUEUR_MAXIMALE_DE_LA_SIGNATURE + 1);
        assertThatThrownBy(() -> new SceauElectronique("vinasign", EMPREINTE, Optional.of(tropLongue), false, LE))
                .isInstanceOf(RegleMetierViolee.class);
        assertThat(new SceauElectronique("vinasign", EMPREINTE,
                Optional.of("A".repeat(SceauElectronique.LONGUEUR_MAXIMALE_DE_LA_SIGNATURE)), false, LE).signature())
                .isPresent();
    }

    @Test
    @DisplayName("un sceau horodaté porte sa signature : le jeton d'horodatage y est inclus")
    void horodateSansSignature() {
        assertThatThrownBy(() -> new SceauElectronique("vinasign", EMPREINTE, Optional.empty(), true, LE))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("horodaté");
    }

    @Test
    @DisplayName("l'empreinte et l'instant du scellement sont exigés")
    void exiges() {
        assertThatThrownBy(() -> new SceauElectronique("interne", null, Optional.empty(), false, LE))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new SceauElectronique("interne", EMPREINTE, Optional.empty(), false, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("une vérification sans attestation tierce n'invente rien : ses champs restent vides")
    void verification() {
        VerificationDuSceau vide = new VerificationDuSceau(true, null, null, null);
        assertThat(vide.signataire()).isEmpty();
        assertThat(vide.horodatage()).isEmpty();
        assertThat(vide.niveau()).isEmpty();
        VerificationDuSceau attestee = new VerificationDuSceau(false, Optional.of("CN=Cachet"), Optional.of(LE),
                Optional.of("CAdES-B-T"));
        assertThat(attestee.valide()).isFalse();
        assertThat(attestee.niveau()).contains("CAdES-B-T");
    }

    @Test
    @DisplayName("un sceau ne se vérifie qu'auprès de son fournisseur; l'indisponibilité garde sa cause")
    void refus() {
        SceauElectronique tiers = new SceauElectronique("vinasign", EMPREINTE, Optional.of("QUJD"), false, LE);
        assertThat(new SceauDUnAutreFournisseur(tiers, "interne")).isInstanceOf(RegleMetierViolee.class)
                .hasMessage("Ce sceau a été apposé par « vinasign » : « interne » ne peut pas le vérifier.");
        IllegalStateException cause = new IllegalStateException("réseau");
        assertThat(new SignatureElectroniqueIndisponible("injoignable", cause)).hasCause(cause)
                .hasMessage("injoignable");
        assertThat(new SignatureElectroniqueIndisponible("injoignable")).hasNoCause();
    }
}
