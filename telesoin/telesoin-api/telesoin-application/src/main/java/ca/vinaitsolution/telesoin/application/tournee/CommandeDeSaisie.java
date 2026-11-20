package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.tournee.NatureDOperation;
import ca.vinaitsolution.telesoin.domain.tournee.OperationDeTerrain;

/**
 * Une saisie de terrain et son contenu (ADR-0050) : la confirmation pour une confirmation, la note pour une
 * note, jamais les deux — une saisie ambiguë serait rejouée selon un choix que personne n'a fait.
 */
public record CommandeDeSaisie(OperationDeTerrain operation, SaisieDeConfirmation confirmation, SaisieDeNote note) {

    public CommandeDeSaisie {
        if (operation == null) {
            throw new RegleMetierViolee("Une saisie de terrain décrit son opération.");
        }
        boolean confirmer = operation.nature() == NatureDOperation.CONFIRMATION_DE_SERVICE;
        if (confirmer != (confirmation != null) || confirmer == (note != null)) {
            throw new RegleMetierViolee("Une confirmation porte sa confirmation, une note porte sa note, et rien "
                    + "d'autre.");
        }
    }

    /** Le contenu en clair, conservé si la saisie entre en conflit. */
    public String enClair() {
        return confirmation != null ? confirmation.enClair() : note.enClair();
    }
}
