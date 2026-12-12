package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Le proche a déjà un consentement actif de l'usager (US-642, ADR-0028) : un second ne dirait rien de plus.
 */
public class ProcheDejaLie extends RegleMetierViolee {

    public ProcheDejaLie() {
        super("refus.domaine.usager.proche-deja-lie",
                "Ce proche est déjà lié au dossier de l'usager : modifiez ou révoquez son consentement plutôt que "
                        + "d'en ajouter un second.");
    }
}
