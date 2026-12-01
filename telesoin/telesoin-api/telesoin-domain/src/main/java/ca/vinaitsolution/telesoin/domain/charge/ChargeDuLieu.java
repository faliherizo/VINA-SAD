package ca.vinaitsolution.telesoin.domain.charge;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * La charge de cas d'un territoire, ou d'un programme dans un territoire (critère 5.10 du Devis, ADR-0045) :
 * les usagers qui y sont rattachés, ceux d'entre eux qui ont un intervenant attribué, et la capacité des
 * intervenants qui y ont leur port d'attache.
 *
 * @param rattaches         usagers rattachés au lieu (territoire de résidence, programme)
 * @param attribues         parmi eux, ceux qui ont au moins une attribution active
 * @param capacite          somme des cibles des intervenants attachés au lieu qui en ont une; zéro pour un
 *                          programme, qui n'a pas de port d'attache
 * @param capacitePartielle vrai si un intervenant attaché au lieu n'a pas de cible : la capacité est un plancher
 */
public record ChargeDuLieu(String code, long rattaches, long attribues, long capacite, boolean capacitePartielle) {

    public ChargeDuLieu {
        if (code == null || code.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.charge.charge-lieu-nomme-lieu",
                    "Une charge de lieu nomme son lieu.");
        }
        if (rattaches < 0 || attribues < 0 || capacite < 0) {
            throw new RegleMetierViolee("refus.domaine.charge.charge-lieu-compte-rien-negatif",
                    "Une charge de lieu ne compte rien de négatif.");
        }
    }

    /** Usagers rattachés au lieu qui n'ont encore aucun intervenant attribué. */
    public long sansIntervenant() {
        return Math.max(0, rattaches - attribues);
    }

    /** Usagers attribués au-delà de la capacité; zéro si elle suffit ou si aucune cible n'est fixée. */
    public long depassement() {
        return capacite > 0 ? Math.max(0, attribues - capacite) : 0;
    }
}
