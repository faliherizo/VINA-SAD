package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Optional;

/**
 * Port du scellement d'une archive d'export par le fournisseur de signature de l'établissement (critères 3.8, 20.2,
 * 22.1, ADR-0113) : le manifeste de l'archive — qui porte l'empreinte SHA-256 de chaque autre fichier — est scellé
 * comme un acte (ADR-0093), si bien que tout le contenu se vérifie hors de Télésoin.
 */
@FunctionalInterface
public interface ScellementDesArchives {

    /** Aucun scellement : réservé aux essais qui ne portent pas sur le sceau. */
    ScellementDesArchives AUCUN = (etablissement, manifeste) -> Optional.empty();

    /**
     * Le sceau du manifeste; vide pour {@link #AUCUN} seulement.
     *
     * @throws SignatureElectroniqueIndisponible si le fournisseur ne répond pas : l'export échoue, sans archive non
     *                                           scellée
     */
    Optional<SceauElectronique> sceller(IdentifiantEtablissement etablissement, byte[] manifeste);
}
