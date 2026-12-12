package ca.vinaitsolution.telesoin.domain.signature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("US-636 — la voie de signature au choix de l'établissement : interne ou VinaSign (ADR-0242)")
class VoiesDeSignatureTest {

    private static final VoieDeSignature VINASIGN = new VoieDeSignature("vinasign");

    @Test
    @DisplayName("chaque usage se règle par son propre paramètre, retrouvé par sa clé")
    void usages() {
        assertThat(UsageDeSignature.SCEAU.parametre()).isEqualTo("signatureFournisseur");
        assertThat(UsageDeSignature.PERSONNELLE.parametre()).isEqualTo("signaturePersonnelleFournisseur");
        assertThat(UsageDeSignature.SUR_PLACE.parametre()).isEqualTo("signatureSurPlaceFournisseur");
        assertThat(UsageDeSignature.duParametre("signatureSurPlaceFournisseur")).contains(UsageDeSignature.SUR_PLACE);
        assertThat(UsageDeSignature.duParametre("fuseauHoraire")).isEmpty();
    }

    @Test
    @DisplayName("« plateforme » s'en remet à la configuration; « interne » est la signature de Télésoin")
    void voies() {
        assertThat(VoieDeSignature.SELON_LA_PLATEFORME.estSelonLaPlateforme()).isTrue();
        assertThat(VoieDeSignature.SELON_LA_PLATEFORME.estInterne()).isFalse();
        assertThat(new VoieDeSignature("interne").estInterne()).isTrue();
        assertThat(VINASIGN.estInterne()).isFalse();
        assertThat(VINASIGN.estSelonLaPlateforme()).isFalse();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "V", "Vinasign", "vina sign", "a-trop-long-pour-un-code-de-voie"})
    @DisplayName("une voie qui n'est pas un code de fournisseur est refusée, avec sa clé de traduction")
    void voieInvalide(String code) {
        assertThatThrownBy(() -> new VoieDeSignature(code)).isInstanceOf(RegleMetierViolee.class)
                .satisfies(refus -> assertThat(((RegleMetierViolee) refus).motif().orElseThrow().cle())
                        .isEqualTo("refus.domaine.signature.voie-invalide"));
    }

    @Test
    @DisplayName("sans fournisseur tiers configuré : « plateforme » et « interne » seulement, pour chaque usage")
    void offreDeBase() {
        OffreDesVoiesDeSignature offre = OffreDesVoiesDeSignature.de(Map.of());

        for (UsageDeSignature usage : UsageDeSignature.values()) {
            assertThat(offre.estOfferte(usage, VoieDeSignature.SELON_LA_PLATEFORME)).isTrue();
            assertThat(offre.estOfferte(usage, VoieDeSignature.INTERNE)).isTrue();
            assertThat(offre.estOfferte(usage, VINASIGN)).isFalse();
        }
    }

    @Test
    @DisplayName("VinaSign configuré pour sceller seulement : offert au sceau, non à la signature en personne")
    void offreParUsage() {
        OffreDesVoiesDeSignature offre = OffreDesVoiesDeSignature.de(Map.of(UsageDeSignature.SCEAU, Set.of("vinasign")));

        assertThat(offre.exigerOfferte(UsageDeSignature.SCEAU, VINASIGN)).isEqualTo(VINASIGN);
        assertThat(offre.estOfferte(UsageDeSignature.PERSONNELLE, VINASIGN)).isFalse();
    }

    @Test
    @DisplayName("une voie retenue mais non offerte est refusée : elle nomme la voie et le paramètre à corriger")
    void voieNonOfferte() {
        OffreDesVoiesDeSignature offre = OffreDesVoiesDeSignature.de(Map.of());

        assertThatThrownBy(() -> offre.exigerOfferte(UsageDeSignature.SUR_PLACE, VINASIGN))
                .isInstanceOf(VoieDeSignatureNonOfferte.class)
                .hasMessageContaining("« vinasign »").hasMessageContaining("« signatureSurPlaceFournisseur »")
                .satisfies(refus -> assertThat(((RegleMetierViolee) refus).motif().orElseThrow().cle())
                        .isEqualTo("refus.domaine.signature.voie-non-offerte"));
    }
}
