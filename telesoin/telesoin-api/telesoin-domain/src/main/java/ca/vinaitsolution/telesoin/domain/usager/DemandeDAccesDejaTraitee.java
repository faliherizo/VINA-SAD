package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Une demande d'accès acceptée, rejetée ou échue ne se traite plus (US-650, ADR-0244). */
public class DemandeDAccesDejaTraitee extends RegleMetierViolee {

    public DemandeDAccesDejaTraitee() {
        super("refus.domaine.usager.demande-d-acces-deja-traitee",
                "Cette demande d'accès n'est plus en attente : elle a été acceptée, rejetée ou elle est échue.");
    }
}
