package ca.vinaitsolution.telesoin.domain.interfacage;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;

/**
 * Un fait reçu d'I-CLSC (critères 19.8 et 3.1, ADR-0112) : une demande, un épisode, une assignation ou un statut nés
 * dans I-CLSC, ou l'identifiant I-CLSC d'une personne. I-CLSC reste le système source : le fait est proposé à l'équipe,
 * jamais appliqué d'office.
 *
 * @param cle              clé du fait chez I-CLSC, unique : un fait reçu deux fois n'est proposé qu'une fois
 * @param identifiantICLSC identifiant de l'usager dans I-CLSC
 * @param objet            numéro de la demande, de l'épisode ou de l'assignation chez I-CLSC
 * @param detail           l'état, l'intervenant assigné, ou — pour un identifiant — le NAM de la personne
 */
public record FaitRecuDICLSC(String cle, Nature nature, String identifiantICLSC, String objet, Instant survenu,
                             String codeDeService, String detail) {

    /** Ce que le fait dit à la plateforme. */
    public enum Nature {
        DEMANDE("Demande"),
        EPISODE("Épisode"),
        ASSIGNATION("Assignation"),
        STATUT("Statut"),
        IDENTIFIANT("Identifiant I-CLSC");

        private final String enClair;

        Nature(String enClair) {
            this.enClair = enClair;
        }

        public String enClair() {
            return enClair;
        }
    }

    public FaitRecuDICLSC {
        if (cle == null || cle.isBlank() || nature == null || survenu == null) {
            throw new RegleMetierViolee("refus.domaine.interfacage.fait-recu-i-clsc-cle-nature-date",
                    "Un fait reçu d'I-CLSC a une clé, une nature et une date.");
        }
        if (identifiantICLSC == null || identifiantICLSC.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.interfacage.fait-recu-i-clsc-nomme-usager-identifiant",
                    "Un fait reçu d'I-CLSC nomme l'usager par son identifiant I-CLSC.");
        }
        objet = objet == null ? "" : objet;
        codeDeService = codeDeService == null ? "" : codeDeService;
        detail = detail == null ? "" : detail;
        if (nature == Nature.IDENTIFIANT && detail.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.interfacage.identifiant-i-clsc-recu-nomme-personne-nam",
                    "Un identifiant I-CLSC reçu nomme la personne par son NAM.");
        }
    }
}
