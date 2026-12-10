package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.servicerendu.AucuneSignatureSurPlace;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.OffreDeSignatureSurPlace;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.PreuveDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.QualiteDuSignataire;
import ca.vinaitsolution.telesoin.domain.servicerendu.SceauDeLaPreuve;
import ca.vinaitsolution.telesoin.domain.servicerendu.SignatureDeLUsager;
import ca.vinaitsolution.telesoin.domain.servicerendu.SignaturesSurPlace;
import ca.vinaitsolution.telesoin.domain.servicerendu.TraceManuscrite;
import java.util.Optional;

/**
 * L'usager, ou son représentant, signe la confirmation du service sur l'appareil de l'intervenant (critère 7.6,
 * ADR-0103) : il faut à l'intervenant la permission de recueillir la signature, d'être assigné à l'occurrence, et que
 * l'occurrence ait un usager. Le récapitulatif signé est scellé par le fournisseur de signature électronique de
 * l'établissement; seule son empreinte lui est transmise.
 */
final class SignatureDeLUsagerRecueillie implements MecanismeDeConfirmation {

    private final OutilsDesPreuves outils;

    SignatureDeLUsagerRecueillie(OutilsDesPreuves outils) {
        this.outils = outils;
    }

    @Override
    public ModeDeConfirmation mode() {
        return ModeDeConfirmation.SIGNATURE_DE_L_USAGER;
    }

    @Override
    public boolean permet(ContexteAutorisation contexte, OccurrencePrevue prevue, AccesAuxServicesRendus acces) {
        return contexte.possedePermission("services-rendus.services.recueillir-la-signature-de-l-usager",
                Role.ROLE_TS_INTERVENANT) && AccesAuxServicesRendus.participe(contexte, prevue)
                && prevue.usager().isPresent();
    }

    @Override
    public AccesRefuse refus() {
        return new AccesRefuse("refus.application.servicerendu.seul-intervenant-assigne-fait-signer-usager",
                "Seul un intervenant assigné à l'occurrence d'un usager, et qui a la permission de recueillir sa "
                        + "signature, fait signer la confirmation.");
    }

    @Override
    public Optional<PreuveDeConfirmation> preuve(DemandeDePreuve demande) {
        CommandePreuve.SignatureRecueillie recueillie = recueillie(demande);
        QualiteDuSignataire qualite = qualite(recueillie.qualite());
        if (recueillie.enveloppe() != null) {
            return Optional.of(signeeSurPlace(demande, recueillie, qualite));
        }
        Optional<TraceManuscrite> trace = Optional.ofNullable(recueillie.trace()).filter(chemin -> !chemin.isBlank())
                .map(TraceManuscrite::new);
        String recapitulatif = SignatureDeLUsager.recapituler(RecapitulatifDuService.de(demande),
                recueillie.signataire(), qualite, trace);
        SceauDeLaPreuve sceau = outils.scellement().sceller(demande.contexte().etablissement(),
                SceauDeLaPreuve.empreinteDe(recapitulatif));
        return Optional.of(SignatureDeLUsager.recueillie(recueillie.signataire(), qualite, trace, recapitulatif, sceau));
    }

    /**
     * La signature faite sur place dans la session du fournisseur (ADR-0209) : le récapitulatif est recomposé de la
     * confirmation, et le fournisseur doit dire signée l'enveloppe qui porte son empreinte. Une confirmation qui diffère
     * de celle qu'on a fait signer ne la retrouve donc pas.
     */
    private SignatureDeLUsager signeeSurPlace(DemandeDePreuve demande, CommandePreuve.SignatureRecueillie recueillie,
                                              QualiteDuSignataire qualite) {
        String recapitulatif = recapitulatifSurPlace(demande, recueillie, qualite, outils.surPlace());
        SceauDeLaPreuve sceau = outils.surPlace().sceauDeLaSignature(demande.contexte().etablissement(),
                recueillie.enveloppe(), SceauDeLaPreuve.empreinteDe(recapitulatif));
        return SignatureDeLUsager.signeeSurPlace(recueillie.signataire(), qualite, recapitulatif, sceau,
                recueillie.enveloppe());
    }

    /** Le récapitulatif signé sur place, chez le fournisseur que l'établissement a retenu. */
    static String recapitulatifSurPlace(DemandeDePreuve demande, CommandePreuve.SignatureRecueillie recueillie,
                                        QualiteDuSignataire qualite, SignaturesSurPlace surPlace) {
        OffreDeSignatureSurPlace offre = surPlace.offre(demande.contexte().etablissement())
                .orElseThrow(AucuneSignatureSurPlace::nonOfferte);
        return SignatureDeLUsager.recapitulerSurPlace(RecapitulatifDuService.de(demande), recueillie.signataire(),
                qualite, offre.fournisseur());
    }

    /** La signature que la confirmation transmet : il en faut une. */
    static CommandePreuve.SignatureRecueillie recueillie(DemandeDePreuve demande) {
        return demande.preuve().map(CommandePreuve::signature)
                .orElseThrow(() -> new RegleMetierViolee("refus.application.servicerendu.faites-signer-usager-son-representant-trace-nom",
                        "Faites signer l'usager, ou son représentant : tracé ou nom "
                        + "tapé."));
    }

    static QualiteDuSignataire qualite(String qualite) {
        try {
            return QualiteDuSignataire.valueOf(qualite);
        } catch (IllegalArgumentException | NullPointerException inconnue) {
            throw new RegleMetierViolee("refus.application.servicerendu.dites-signe-usager-son-representant",
                    "Dites qui signe : l'usager, ou son représentant.");
        }
    }
}
