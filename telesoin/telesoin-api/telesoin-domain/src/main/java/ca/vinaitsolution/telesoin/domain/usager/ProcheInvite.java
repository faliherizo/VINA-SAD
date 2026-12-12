package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;

/**
 * Le proche aidant qu'une invitation désigne (US-642, décision du 2026-12-12) : son nom, et le consentement de
 * l'usager qui naîtra à l'activation de son compte — portée et type de bénéficiaire (ADR-0028).
 *
 * @param type valeur du référentiel des types de bénéficiaire, au titre de proche aidant
 */
public record ProcheInvite(String nom, PorteeConsentement portee, IdentifiantValeur type) {

    static final int LONGUEUR_DU_NOM = 128;

    public ProcheInvite {
        nom = nom == null ? "" : nom.strip();
        if (nom.isEmpty() || nom.length() > LONGUEUR_DU_NOM) {
            throw new RegleMetierViolee("refus.domaine.usager.nom-du-proche-invite",
                    "Le nom du proche invité est obligatoire et ne dépasse pas 128 caractères.");
        }
        if (portee == null || type == null) {
            throw new RegleMetierViolee("refus.domaine.usager.portee-du-proche-invite",
                    "La portée et le type de bénéficiaire du proche invité sont obligatoires.");
        }
    }
}
