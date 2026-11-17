package ca.vinaitsolution.telesoin.domain.interpretation;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.Optional;

/** Port de conservation des décisions de consentement à l'aide automatisée. */
public interface DepotConsentementsDAideAutomatisee {

    void enregistrer(ConsentementALAideAutomatisee consentement);

    /**
     * Dernière décision consignée pour cet usager, s'il y en a une.
     *
     * <p>Rendre un {@link Optional} vide plutôt qu'un consentement refusé est délibéré : « la
     * personne n'a jamais été sollicitée » et « la personne a refusé » appellent deux conduites
     * différentes, et l'écran doit pouvoir les distinguer.
     */
    Optional<ConsentementALAideAutomatisee> pour(ContexteAutorisation contexte,
                                                 IdentifiantUsager usager);
}
