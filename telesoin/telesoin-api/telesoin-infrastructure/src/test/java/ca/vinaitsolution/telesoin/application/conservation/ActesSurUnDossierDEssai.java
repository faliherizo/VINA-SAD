package ca.vinaitsolution.telesoin.application.conservation;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;

/**
 * Cas d'utilisation d'essai, rangé dans la couche application pour que l'aspect de lecture seule des dossiers
 * archivés s'y applique comme aux vrais (ADR-0092).
 */
public class ActesSurUnDossierDEssai {

    @Journalise(ActeJournalise.DEPOSER_UNE_PIECE_JOINTE)
    public String deposer(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return "déposée";
    }

    @Journalise(ActeJournalise.CONSULTER_DOSSIER)
    public String consulter(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return "lu";
    }

    @Journalise(ActeJournalise.INSCRIRE_USAGER)
    public String sansUsager(ContexteAutorisation contexte, String nom) {
        return nom;
    }

    @Journalise(ActeJournalise.DEPOSER_UNE_PIECE_JOINTE)
    public String sansContexte(IdentifiantUsager usager) {
        return "sans contexte";
    }

    /** Deux identifiants d'usager : la garde lit le premier, celui du dossier visé. */
    @Journalise(ActeJournalise.DEPOSER_UNE_PIECE_JOINTE)
    public String deuxUsagers(ContexteAutorisation contexte, IdentifiantUsager usager, IdentifiantUsager autre,
                              ContexteAutorisation second) {
        return "deux";
    }

    public String nonJournalise(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return "hors garde";
    }
}
