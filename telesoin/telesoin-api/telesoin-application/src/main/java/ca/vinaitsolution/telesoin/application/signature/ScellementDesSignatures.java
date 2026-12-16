package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignatureEnConflit;
import ca.vinaitsolution.telesoin.domain.signature.DepotSceauxDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DepotSignaturesPersonnelles;
import ca.vinaitsolution.telesoin.domain.signature.DocumentAHorodater;
import ca.vinaitsolution.telesoin.domain.signature.DossierDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.PreuveDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import ca.vinaitsolution.telesoin.domain.signature.VerificationDuSceau;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Le sceau électronique de chaque acte accordé (critère 4.8, ADR-0093) : l'empreinte est scellée par le fournisseur de
 * l'établissement <em>avant</em> que rien ne soit écrit, puis l'acte et son sceau sont consignés ensemble. Un
 * fournisseur injoignable fait donc échouer l'acte entier : aucun acte sans sceau, aucun sceau sans acte.
 *
 * <p>Un établissement qui exige la signature personnelle (ADR-0126) ne scelle plus d'acte directement : chaque acte
 * accordé y passe par la session du fournisseur, et se consigne avec le sceau et la preuve qu'elle a rendus.
 */
public final class ScellementDesSignatures {

    private final FournisseursDeSignatureElectronique fournisseurs;
    private final DepotSceauxDeSignature sceaux;
    private final UniteDeSignature unite;
    private final SignaturesPersonnelles personnelles;
    private final DepotSignaturesPersonnelles preuves;

    public ScellementDesSignatures(FournisseursDeSignatureElectronique fournisseurs, DepotSceauxDeSignature sceaux,
                                   UniteDeSignature unite, SignaturesPersonnelles personnelles,
                                   DepotSignaturesPersonnelles preuves) {
        this.fournisseurs = fournisseurs;
        this.sceaux = sceaux;
        this.unite = unite;
        this.personnelles = personnelles;
        this.preuves = preuves;
    }

    /** Scelle l'empreinte du dossier, puis consigne son dernier acte et le sceau d'un seul tenant. */
    void consigner(DossierDeSignature dossier, Consumer<DossierDeSignature> acte) {
        IdentifiantEtablissement etablissement = dossier.document().etablissement();
        if (personnelles.reglage(etablissement).isPresent()) {
            throw new ActeDeSignatureEnConflit("Cet établissement exige la signature personnelle : signez dans la "
                    + "fenêtre du fournisseur de signature.");
        }
        SceauElectronique sceau = fournisseurs.sceller(etablissement,
                DocumentAHorodater.duType(dossier.document().reference().type()), dossier.document().empreinte());
        unite.executer(() -> {
            acte.accept(dossier);
            sceaux.apposer(dossier, sceau);
        });
    }

    /**
     * Consigne d'un seul tenant l'acte d'une signature personnelle, le sceau que le fournisseur a apposé à la signature,
     * sa preuve, et la clôture de la signature en cours.
     */
    void consignerEnPersonne(DossierDeSignature dossier, Consumer<DossierDeSignature> acte, SceauElectronique sceau,
                             PreuveDeSignaturePersonnelle preuve, Runnable cloture) {
        unite.executer(() -> {
            acte.accept(dossier);
            sceaux.apposer(dossier, sceau);
            preuves.conserver(dossier, preuve);
            cloture.run();
        });
    }

    /** Ce que l'établissement exige, s'il exige la signature personnelle (ADR-0126). */
    java.util.Optional<ReglageDeSignaturePersonnelle> personnelle(IdentifiantEtablissement etablissement) {
        return personnelles.reglage(etablissement);
    }

    /** La dernière signature personnelle de cette personne sur ce document. */
    java.util.Optional<ca.vinaitsolution.telesoin.domain.signature.SignaturePersonnelleEnCours> derniere(
            IdentifiantEtablissement etablissement,
            ca.vinaitsolution.telesoin.domain.signature.DocumentSignable.Reference reference, String intervenant) {
        return preuves.derniere(etablissement, reference, intervenant);
    }

    Map<UUID, SceauElectronique> sceaux(IdentifiantEtablissement etablissement, UUID dossier) {
        return sceaux.sceaux(etablissement, dossier);
    }

    Map<UUID, PreuveDeSignaturePersonnelle> preuves(IdentifiantEtablissement etablissement, UUID dossier) {
        return preuves.preuves(etablissement, dossier);
    }

    /** Vérifié par le fournisseur qui l'a apposé. */
    VerificationDuSceau verifier(EmpreinteDuContenu actuelle, SceauElectronique sceau) {
        return fournisseurs.de(sceau.fournisseur()).verifier(actuelle, sceau);
    }
}
