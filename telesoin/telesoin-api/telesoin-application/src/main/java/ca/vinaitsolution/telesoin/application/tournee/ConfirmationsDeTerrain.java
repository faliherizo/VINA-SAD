package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.UUID;

/**
 * Port d'écriture vers les services rendus (ADR-0043, ADR-0050) : rejoue la confirmation par l'intervenant,
 * avec les droits et les règles de ce module. Une règle non respectée lève
 * {@link ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee}.
 */
@FunctionalInterface
public interface ConfirmationsDeTerrain {

    void confirmer(ContexteAutorisation contexte, UUID occurrence, SaisieDeConfirmation saisie);
}
