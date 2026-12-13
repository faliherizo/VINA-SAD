package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Le canal choisi n'a aucun fournisseur configuré (US-644) : pas de relais de courriel, pas de fournisseur de textos
 * de l'organisme. Le refus vient avant l'émission : aucune invitation ne naît pour rester sans lien.
 */
public final class CanalDeRemiseIndisponible extends RegleMetierViolee {

    private CanalDeRemiseIndisponible(String cle, String gabarit) {
        super(cle, gabarit);
    }

    /** Le refus du canal, chaque canal à distance avec sa clé littérale (vérifiée par RefusDuDomaineArchitectureTest). */
    public static CanalDeRemiseIndisponible pour(CanalDeRemise canal) {
        return canal == CanalDeRemise.TEXTO
                ? new CanalDeRemiseIndisponible("refus.domaine.usager.texto-de-remise-indisponible",
                        "L'envoi par texto n'est pas configuré : choisissez la remise en personne ou par lettre.")
                : new CanalDeRemiseIndisponible("refus.domaine.usager.courriel-de-remise-indisponible",
                        "L'envoi par courriel n'est pas configuré : choisissez la remise en personne ou par lettre.");
    }
}
