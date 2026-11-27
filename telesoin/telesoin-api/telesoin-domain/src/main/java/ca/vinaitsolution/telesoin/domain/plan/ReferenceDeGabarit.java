package ca.vinaitsolution.telesoin.domain.plan;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Une version précise d'un gabarit de plan (ADR-0142) : ce qu'une version de plan cite, pour que sa structure se
 * relise telle qu'elle était, même après qu'une version plus récente du gabarit a été importée.
 */
public record ReferenceDeGabarit(String code, int version) {

    public ReferenceDeGabarit {
        code = CodeDeGabarit.exiger(code);
        if (version < 1) {
            throw new RegleMetierViolee("refus.domaine.plan.versions-gabarit-plan-partir-1",
                    "Les versions d'un gabarit de plan se comptent à partir de 1.");
        }
    }
}
