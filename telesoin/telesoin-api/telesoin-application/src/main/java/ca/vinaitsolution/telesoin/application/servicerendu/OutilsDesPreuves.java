package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.domain.servicerendu.LieuxDesPrestations;
import ca.vinaitsolution.telesoin.domain.servicerendu.ScellementDesPreuves;
import java.util.Objects;

/**
 * Ce dont les mécanismes à preuve ont besoin (ADR-0103) : le scellement des signatures de l'usager par le fournisseur
 * de signature électronique, et la localisation du lieu de la prestation. Des ports, branchés à la composition.
 */
public record OutilsDesPreuves(ScellementDesPreuves scellement, LieuxDesPrestations lieux) {

    public OutilsDesPreuves {
        Objects.requireNonNull(scellement, "scellement");
        Objects.requireNonNull(lieux, "lieux");
    }
}
