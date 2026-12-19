package ca.vinaitsolution.telesoin.infrastructure.donnees;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le sceau du manifeste tel qu'il entre dans l'archive (ADR-0113). */
@DisplayName("Sceau du manifeste")
class SceauDuManifesteTest {

    private static final EmpreinteDuContenu EMPREINTE = EmpreinteDuContenu.de("{\"manifeste\":1}");
    private static final Instant LE = Instant.parse("2027-03-01T15:00:00Z");

    @Test
    @DisplayName("sans sceau, aucun fichier; un sceau interne se décrit et se vérifie par l'empreinte seule")
    void interne() throws Exception {
        assertThat(SceauDuManifeste.fichiers(Optional.empty())).isEmpty();
        Map<String, byte[]> fichiers = SceauDuManifeste.fichiers(Optional.of(new SceauElectronique("interne",
                EMPREINTE, Optional.empty(), false, LE)));
        assertThat(fichiers).containsOnlyKeys(SceauDuManifeste.DESCRIPTION);
        JsonNode description = JsonMapper.builderWithJackson2Defaults().build().readTree(fichiers.get(SceauDuManifeste.DESCRIPTION));
        assertThat(description.get("empreinte").asString()).isEqualTo(EMPREINTE.hex());
        assertThat(description.get("fichierScelle").asString()).isEqualTo("manifeste.json");
        assertThat(description.get("signature").isNull()).isTrue();
        assertThat(description.get("verification").asString()).isEqualTo(SceauDuManifeste.VERIFICATION_INTERNE);
        assertThat(description.get("scelleLe").asString()).isEqualTo(LE.toString());
    }

    @Test
    @DisplayName("une signature CMS entre en manifeste.p7s, telle que le fournisseur l'a rendue (DER)")
    void cms() throws Exception {
        byte[] der = {0x30, (byte) 0x82, 0x01, 0x02, 0x7F};
        Map<String, byte[]> fichiers = SceauDuManifeste.fichiers(Optional.of(new SceauElectronique("vinasign",
                EMPREINTE, Optional.of(Base64.getEncoder().encodeToString(der)), true, LE)));
        assertThat(fichiers.get(SceauDuManifeste.SIGNATURE)).containsExactly(der);
        JsonNode description = JsonMapper.builderWithJackson2Defaults().build().readTree(fichiers.get(SceauDuManifeste.DESCRIPTION));
        assertThat(description.get("signature").asString()).isEqualTo(SceauDuManifeste.SIGNATURE);
        assertThat(description.get("horodate").asBoolean()).isTrue();
        assertThat(description.get("verification").asString()).contains("openssl cms -verify");
    }

    @Test
    @DisplayName("une description du sceau impossible à écrire est une erreur dite, jamais un sceau vide ou tronqué")
    void descriptionImpossible() {
        Object illisible = new Object() {
            @SuppressWarnings("unused")
            public String getValeur() {
                throw new IllegalArgumentException("illisible");
            }
        };

        assertThatThrownBy(() -> SceauDuManifeste.json(illisible))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Description du sceau impossible à écrire.")
                .hasCauseInstanceOf(tools.jackson.core.JacksonException.class);
    }
}
