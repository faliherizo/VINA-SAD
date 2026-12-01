package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Une table que la destruction laisse, et pourquoi : rien n'est conservé en silence. Le motif est
 * remis tel quel à l'organisme dans le journal d'effacement et l'attestation.
 */
public record Conservation(String table, String motif) {

    public Conservation {
        if (table == null || table.isBlank() || motif == null || motif.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.donnees.table-conservee-motif-ecrit",
                    "Une table conservée l'est pour un motif écrit.");
        }
    }
}
