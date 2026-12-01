package ca.vinaitsolution.telesoin.domain.continuite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.planification.MotifDeChangement;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Un transfert de charge exécuté (critères 2.7, 5.5 et 5.12 du Devis, ADR-0044) : son périmètre, son
 * motif, le motif qui accepte les avertissements des remplacements s'il y en a eu, qui l'a fait et quand,
 * et le rapport — chaque élément transféré ou laissé en place avec sa raison. Il ne change plus : c'est la
 * trace d'un geste fait en une transaction.
 */
public record TransfertDeCharge(UUID identifiant, IdentifiantEtablissement etablissement,
                                PerimetreDuTransfert perimetre, MotifDeChangement motif,
                                Optional<String> motifDAcceptation, Geste geste, List<ElementDeCharge> elements) {

    public TransfertDeCharge {
        if (identifiant == null || etablissement == null || perimetre == null || motif == null || geste == null) {
            throw new RegleMetierViolee("refus.domaine.continuite.transfert-perimetre-motif-auteur-date",
                    "Un transfert a un périmètre, un motif, un auteur et une date.");
        }
        motifDAcceptation = motifDAcceptation == null ? Optional.empty()
                : motifDAcceptation.map(String::strip).filter(texte -> !texte.isEmpty());
        elements = elements == null ? List.of() : List.copyOf(elements);
        if (elements.stream().noneMatch(ElementDeCharge::estTransferable)) {
            throw new RegleMetierViolee("refus.domaine.continuite.rien-transferer-intervenant-porte-rien-perimetre-compter",
                    "Rien à transférer : l'intervenant ne porte rien dans ce périmètre à compter "
                    + "de cette date que l'intervenant qui reçoit puisse prendre.");
        }
    }

    public long transferes() {
        return elements.stream().filter(ElementDeCharge::estTransferable).count();
    }

    public long laissesEnPlace() {
        return elements.size() - transferes();
    }
}
