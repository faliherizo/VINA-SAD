package ca.vinaitsolution.telesoin.application.signature;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.ScellementDesArchives;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le manifeste d'une archive scellé par le fournisseur de l'établissement (ADR-0113). */
@DisplayName("Scellement des archives par le fournisseur")
class ScellementDesArchivesParLeFournisseurTest {

    @Test
    @DisplayName("le sceau porte l'empreinte SHA-256 des octets du manifeste; AUCUN ne scelle rien")
    void sceller() {
        Instant maintenant = Instant.parse("2027-03-01T15:00:00Z");
        SignatureAuthentifieeInterne interne = new SignatureAuthentifieeInterne(Clock.fixed(maintenant,
                ZoneOffset.UTC));
        FournisseursDeSignatureElectronique fournisseurs = new FournisseursDeSignatureElectronique(List.of(interne),
                etablissement -> interne.fournisseur());
        byte[] manifeste = "{\"fichiers\":[]}".getBytes(StandardCharsets.UTF_8);
        SceauElectronique sceau = new ScellementDesArchivesParLeFournisseur(fournisseurs)
                .sceller(IdentifiantEtablissement.capitaleNationale(), manifeste).orElseThrow();
        assertThat(sceau.empreinte()).isEqualTo(EmpreinteDuContenu.de("{\"fichiers\":[]}"));
        assertThat(sceau.fournisseur()).isEqualTo(interne.fournisseur());
        assertThat(sceau.scelleLe()).isEqualTo(maintenant);
        assertThat(ScellementDesArchives.AUCUN.sceller(IdentifiantEtablissement.capitaleNationale(), manifeste))
                .isEmpty();
    }
}
