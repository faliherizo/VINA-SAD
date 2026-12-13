package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Le fournisseur du canal a refusé le message ou n'a pas répondu (US-644). Aucune invitation n'est gardée : le
 * personnel réessaie, ou remet l'invitation en main propre. Le motif technique reste au journal technique, sans le
 * destinataire (ADR-0031).
 */
public final class RemiseNonAboutie extends RegleMetierViolee {

    private RemiseNonAboutie(String cle, String gabarit) {
        super(cle, gabarit);
    }

    /** Le refus du canal, chaque canal à distance avec sa clé littérale (vérifiée par RefusDuDomaineArchitectureTest). */
    public static RemiseNonAboutie pour(CanalDeRemise canal) {
        return canal == CanalDeRemise.TEXTO
                ? new RemiseNonAboutie("refus.domaine.usager.texto-de-remise-non-abouti",
                        "Le texto n'a pas pu partir : aucune invitation n'a été émise. Réessayez, ou remettez "
                                + "l'invitation en personne ou par lettre.")
                : new RemiseNonAboutie("refus.domaine.usager.courriel-de-remise-non-abouti",
                        "Le courriel n'a pas pu partir : aucune invitation n'a été émise. Réessayez, ou remettez "
                                + "l'invitation en personne ou par lettre.");
    }
}
