package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.signature.DepotSceauxDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DossierDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import ca.vinaitsolution.telesoin.domain.signature.VerificationDuSceau;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Le sceau électronique de chaque acte accordé (critère 4.8, ADR-0093) : l'empreinte est scellée par le fournisseur de
 * l'établissement <em>avant</em> que rien ne soit écrit, puis l'acte et son sceau sont consignés ensemble. Un
 * fournisseur injoignable fait donc échouer l'acte entier : aucun acte sans sceau, aucun sceau sans acte.
 */
public final class ScellementDesSignatures {

    private final FournisseursDeSignatureElectronique fournisseurs;
    private final DepotSceauxDeSignature sceaux;
    private final UniteDeSignature unite;

    public ScellementDesSignatures(FournisseursDeSignatureElectronique fournisseurs, DepotSceauxDeSignature sceaux,
                                   UniteDeSignature unite) {
        this.fournisseurs = fournisseurs;
        this.sceaux = sceaux;
        this.unite = unite;
    }

    /** Scelle l'empreinte du dossier, puis consigne son dernier acte et le sceau d'un seul tenant. */
    void consigner(DossierDeSignature dossier, Consumer<DossierDeSignature> acte) {
        SceauElectronique sceau = fournisseurs.pour(dossier.document().etablissement())
                .sceller(dossier.document().empreinte());
        unite.executer(() -> {
            acte.accept(dossier);
            sceaux.apposer(dossier, sceau);
        });
    }

    Map<UUID, SceauElectronique> sceaux(IdentifiantEtablissement etablissement, UUID dossier) {
        return sceaux.sceaux(etablissement, dossier);
    }

    /** Vérifié par le fournisseur qui l'a apposé. */
    VerificationDuSceau verifier(EmpreinteDuContenu actuelle, SceauElectronique sceau) {
        return fournisseurs.de(sceau.fournisseur()).verifier(actuelle, sceau);
    }
}
