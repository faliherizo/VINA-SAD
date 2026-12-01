package ca.vinaitsolution.telesoin.domain.sante;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.UUID;

/**
 * La correction d'une consignation du suivi de la médication, par addendum (addenda 1, Q40; ADR-0176) : la nouvelle
 * consignation nomme celle qu'elle corrige et dit pourquoi. Rien ne se réécrit : la consignation corrigée reste
 * lisible, marquée corrigée.
 *
 * @param corrige l'identifiant de la consignation corrigée
 * @param motif   pourquoi elle est corrigée, en clair
 */
public record AddendumDeCorrection(UUID corrige, String motif) {

    static final int MOTIF_MAXIMAL = 500;

    public AddendumDeCorrection {
        if (corrige == null) {
            throw new RegleMetierViolee("refus.domaine.sante.addendum-nomme-ce-qu-il-corrige",
                    "Un addendum nomme la consignation qu'il corrige.");
        }
        motif = motif == null ? "" : motif.strip();
        if (motif.isEmpty() || motif.length() > MOTIF_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.sante.addendum-dit-pourquoi",
                    "Un addendum dit pourquoi il corrige, en 500 caractères au plus.");
        }
    }
}
