package ca.vinaitsolution.telesoin.domain.servicerendu;

/**
 * La preuve qu'un mécanisme de confirmation produit (critère 7.6, ADR-0103), conservée en ajout seul avec la version
 * qu'elle accompagne. Chaque mécanisme qui en exige une ({@link ModeDeConfirmation#exigeUnePreuve()}) a la sienne; un
 * mécanisme de plus ajoute sa preuve ici, sans toucher aux autres.
 */
public sealed interface PreuveDeConfirmation permits SignatureDeLUsager, PositionALaConfirmation, AppelDeConfirmation {

    /** Le mécanisme dont elle est la preuve. */
    ModeDeConfirmation mode();
}
