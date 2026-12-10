package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.domain.servicerendu.AucuneSignatureSurPlace;
import ca.vinaitsolution.telesoin.domain.servicerendu.LieuxDesPrestations;
import ca.vinaitsolution.telesoin.domain.servicerendu.ScellementDesPreuves;
import ca.vinaitsolution.telesoin.domain.servicerendu.SignaturesSurPlace;
import java.util.Objects;

/**
 * Ce dont les mécanismes à preuve ont besoin (ADR-0103) : le scellement des signatures de l'usager par le fournisseur
 * de signature électronique, la localisation du lieu de la prestation et, depuis l'ADR-0209, la signature de l'usager
 * sur place dans une session du fournisseur. Des ports, branchés à la composition.
 */
public record OutilsDesPreuves(ScellementDesPreuves scellement, LieuxDesPrestations lieux, SignaturesSurPlace surPlace) {

    public OutilsDesPreuves {
        Objects.requireNonNull(scellement, "scellement");
        Objects.requireNonNull(lieux, "lieux");
        Objects.requireNonNull(surPlace, "surPlace");
    }

    /** Sans signature sur place : l'usager signe sur l'appareil, tracé ou nom tapé (ADR-0103). */
    public OutilsDesPreuves(ScellementDesPreuves scellement, LieuxDesPrestations lieux) {
        this(scellement, lieux, new AucuneSignatureSurPlace());
    }
}
