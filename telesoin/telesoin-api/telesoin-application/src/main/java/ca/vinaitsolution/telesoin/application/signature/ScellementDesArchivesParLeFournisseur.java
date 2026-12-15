package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.signature.DocumentAHorodater;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.ScellementDesArchives;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

/**
 * Le manifeste d'une archive d'export scellé par le fournisseur de signature de l'établissement — le même qui scelle
 * les actes (ADR-0093, ADR-0113). Seule l'empreinte du manifeste part chez le fournisseur.
 */
public final class ScellementDesArchivesParLeFournisseur implements ScellementDesArchives {

    private final FournisseursDeSignatureElectronique fournisseurs;

    public ScellementDesArchivesParLeFournisseur(FournisseursDeSignatureElectronique fournisseurs) {
        this.fournisseurs = fournisseurs;
    }

    @Override
    public Optional<SceauElectronique> sceller(IdentifiantEtablissement etablissement, byte[] manifeste) {
        return Optional.of(fournisseurs.sceller(etablissement, DocumentAHorodater.MANIFESTE_D_EXPORT,
                EmpreinteDuContenu.de(new String(manifeste, StandardCharsets.UTF_8))));
    }
}
