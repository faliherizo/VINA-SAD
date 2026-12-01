package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Optional;
import java.util.UUID;

/**
 * Une version d'un service rendu (critères 7.1 et 7.5, ADR-0043). La première est la confirmation; chacune
 * des suivantes est une correction, qui dit pourquoi elle corrige et attend son approbation. Aucune
 * version ne se réécrit : corriger, c'est en ajouter une.
 */
public record VersionDuServiceRendu(UUID identifiant, int numero, ConstatDuService constat, Signature signature,
                                    Optional<String> motifDeCorrection) {

    static final int MOTIF_MAXIMAL = 500;

    /** Pourquoi une correction ne se propose pas par un mécanisme à preuve (ADR-0103). */
    public static final String CORRECTION_SANS_PREUVE = "Une correction se propose par l'intervenant, la saisie "
            + "administrative ou le partenaire : la signature, la position et l'appel attestent la confirmation, pas sa "
            + "correction.";

    public VersionDuServiceRendu {
        if (identifiant == null || numero < 1 || constat == null || signature == null) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.version-service-rendu-numero-constat-signature",
                    "Une version d'un service rendu a un numéro, un constat et une signature.");
        }
        motifDeCorrection = motifDeCorrection == null ? Optional.empty()
                : motifDeCorrection.map(String::strip).filter(texte -> !texte.isEmpty());
        if (numero > 1 && motifDeCorrection.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.correction-dit-pourquoi-corrige-motif",
                    "Une correction dit pourquoi elle corrige : le motif est obligatoire.");
        }
        if (numero > 1 && signature.mode().exigeUnePreuve()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.correction-sans-preuve", "Une correction se propose "
                    + "par l'intervenant, la saisie administrative ou le partenaire : la signature, la position et "
                    + "l'appel attestent la confirmation, pas sa correction.");
        }
        if (numero == 1 && motifDeCorrection.isPresent()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.confirmation-service-correction",
                    "La confirmation d'un service n'est pas une correction.");
        }
        if (motifDeCorrection.map(String::length).orElse(0) > MOTIF_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.motif-tient-caracteres",
                    "Le motif tient en {{motifMaximal}} caractères.",
                    ParametreDeRefus.texte("motifMaximal", String.valueOf(MOTIF_MAXIMAL)));
        }
    }

    public boolean estUneCorrection() {
        return numero > 1;
    }
}
