package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Optional;

/**
 * Aucun fournisseur de signature sur place n'est branché (ADR-0209) : rien n'est offert, et toute demande est refusée
 * plutôt qu'ignorée. La signature de l'usager reste celle de l'ADR-0103, tracée ou tapée sur l'appareil.
 */
public final class AucuneSignatureSurPlace implements SignaturesSurPlace {

    @Override
    public Optional<OffreDeSignatureSurPlace> offre(IdentifiantEtablissement etablissement) {
        return Optional.empty();
    }

    @Override
    public SessionDeSignatureSurPlace ouvrir(DemandeDeSignatureSurPlace demande) {
        throw nonOfferte();
    }

    @Override
    public SceauDeLaPreuve sceauDeLaSignature(IdentifiantEtablissement etablissement, String enveloppe,
                                              String empreinte) {
        throw nonOfferte();
    }

    @Override
    public void annuler(IdentifiantEtablissement etablissement, String enveloppe, String empreinte) {
        throw nonOfferte();
    }

    /** Le refus d'une signature sur place que l'établissement n'offre pas. */
    public static RegleMetierViolee nonOfferte() {
        return new RegleMetierViolee("refus.domaine.servicerendu.signature-sur-place-non-offerte",
                "La signature sur place par le fournisseur de signature n'est pas offerte dans votre établissement.");
    }
}
