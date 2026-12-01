package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;

/**
 * Port d'écriture vers les notes d'intervention (ADR-0039, ADR-0050) : consigne la note avec les droits, la
 * portée et la règle de consignation de ce module. Une règle non respectée lève
 * {@link ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee}.
 */
@FunctionalInterface
public interface NotesDeTerrain {

    /** Consigne la note et rend son identifiant au dossier : l'attestation d'une note signée le désigne (ADR-0171). */
    String consigner(ContexteAutorisation contexte, IdentifiantUsager usager, SaisieDeNote saisie);
}
