package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * La représentation a pris fin (US-646, ADR-0263) : elle ne se révise ni ne se termine deux fois. Redonner la représentation suppose une nouvelle désignation, avec un nouveau consentement.
 */
public class RepresentationTerminee extends RegleMetierViolee {

    public RepresentationTerminee() {
        super("refus.domaine.usager.representation-terminee",
                "Cette représentation a pris fin : désignez de nouveau le représentant.");
    }
}
