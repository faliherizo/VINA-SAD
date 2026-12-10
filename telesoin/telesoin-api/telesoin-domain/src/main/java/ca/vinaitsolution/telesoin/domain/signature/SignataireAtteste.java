package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Objects;

/**
 * Un utilisateur de Télésoin qui signe en personne, attesté par Télésoin auprès du fournisseur (ADR-0126, VS-ADR-007) :
 * son identifiant de compte (sujet de l'assertion), son nom tel qu'il paraîtra au certificat, et la preuve
 * d'authentification de sa session.
 */
public record SignataireAtteste(String sujet, String nom, PreuveDAuthentification preuve) implements SignatairePersonnel {

    public SignataireAtteste {
        if (sujet == null || sujet.isBlank() || sujet.length() > 300) {
            throw new RegleMetierViolee("refus.domaine.signature.sujet-atteste",
                    "Le sujet attesté est l'identifiant du compte (300 caractères au plus).");
        }
        if (nom == null || nom.isBlank() || nom.length() > 200) {
            throw new RegleMetierViolee("refus.domaine.signature.nom-du-signataire",
                    "Le nom du signataire compte de 1 à 200 caractères.");
        }
        Objects.requireNonNull(preuve, "preuve");
    }

    /** Il signe lui-même : c'est lui que Télésoin atteste. */
    @Override
    public SignataireAtteste atteste() {
        return this;
    }
}
