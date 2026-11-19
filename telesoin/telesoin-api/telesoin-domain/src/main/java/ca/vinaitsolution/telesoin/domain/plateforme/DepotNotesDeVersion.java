package ca.vinaitsolution.telesoin.domain.plateforme;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Devis 15.3 (ADR-0038) — port : les notes de version de la plateforme, brouillons compris. */
public interface DepotNotesDeVersion {

    /** Toutes les notes, la date d'effet la plus récente d'abord. */
    List<NoteDeVersion> toutes();

    Optional<NoteDeVersion> parIdentifiant(UUID identifiant);

    /**
     * Inscrit une note nouvelle ou remplace un brouillon.
     *
     * @throws NoteDeVersionInvalide si une autre note annonce déjà ce numéro de version
     */
    void enregistrer(NoteDeVersion note);
}
