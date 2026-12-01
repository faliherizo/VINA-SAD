package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.tournee.NatureDOperation;
import ca.vinaitsolution.telesoin.domain.tournee.OperationDeTerrain;

/**
 * Une saisie de terrain et son contenu (ADR-0050) : la confirmation pour une confirmation, la note pour une
 * note, jamais les deux — une saisie ambiguë serait rejouée selon un choix que personne n'a fait.
 */
public record CommandeDeSaisie(OperationDeTerrain operation, SaisieDeConfirmation confirmation, SaisieDeNote note,
                               SaisieDeFormulaire formulaire) {

    /** Une confirmation ou une note. */
    public CommandeDeSaisie(OperationDeTerrain operation, SaisieDeConfirmation confirmation, SaisieDeNote note) {
        this(operation, confirmation, note, null);
    }

    public CommandeDeSaisie {
        if (operation == null) {
            throw new RegleMetierViolee("refus.application.tournee.saisie-terrain-decrit-operation",
                    "Une saisie de terrain décrit son opération.");
        }
        if (!porteSeulement(operation.nature(), NatureDOperation.CONFIRMATION_DE_SERVICE, confirmation)
                || !porteSeulement(operation.nature(), NatureDOperation.NOTE_D_INTERVENTION, note)
                || !porteSeulement(operation.nature(), NatureDOperation.FORMULAIRE, formulaire)) {
            throw new RegleMetierViolee("refus.application.tournee.confirmation-porte-confirmation-note-porte-note-formulaire",
                    "Une confirmation porte sa confirmation, une note porte sa note, un formulaire "
                    + "ses réponses, et rien d'autre.");
        }
    }

    private static boolean porteSeulement(NatureDOperation nature, NatureDOperation attendue, Object contenu) {
        return (nature == attendue) == (contenu != null);
    }

    /** Le contenu en clair, conservé si la saisie entre en conflit. */
    public String enClair() {
        return switch (operation.nature()) {
            case CONFIRMATION_DE_SERVICE -> confirmation.enClair();
            case NOTE_D_INTERVENTION -> note.enClair();
            case FORMULAIRE -> formulaire.enClair();
        };
    }
}
