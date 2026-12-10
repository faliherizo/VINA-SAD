package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * L'accusé de réception ne correspond à aucune remise en attente.
 *
 * <p>Un seul message, quelle qu'en soit la cause — établissement inconnu, rien de remis, empreinte
 * différente, accusé déjà donné : l'accusé est reçu sans session, et distinguer les causes
 * renseignerait un inconnu sur l'état d'un établissement.
 */
public class AccuseDeReceptionRefuse extends RegleMetierViolee {

    public AccuseDeReceptionRefuse() {
        super("refus.domaine.donnees.accuse-de-reception-refuse",
                "Aucune remise en attente d'accusé ne correspond à cet établissement et à cette empreinte. "
                + "Vérifiez le code de l'établissement et recalculez l'empreinte SHA-256 de l'archive reçue.");
    }
}
