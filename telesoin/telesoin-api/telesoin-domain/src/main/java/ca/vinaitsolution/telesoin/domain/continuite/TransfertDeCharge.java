package ca.vinaitsolution.telesoin.domain.continuite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.planification.MotifDeChangement;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Un transfert de charge exécuté (critères 2.7, 5.5 et 5.12 du Devis, ADR-0044) : son périmètre, son
 * motif, le motif qui accepte les avertissements des remplacements s'il y en a eu, qui l'a fait et quand,
 * et le rapport — chaque élément transféré ou laissé en place avec sa raison. Il ne change plus : c'est la
 * trace d'un geste fait en une transaction.
 *
 * <p>Le retour d'un transfert temporaire (US-584, ADR-0186) est lui-même un transfert, qui nomme celui qu'il rend.
 *
 * @param retourDe le transfert temporaire que celui-ci rend à l'intervenant de retour, s'il en est un
 */
public record TransfertDeCharge(UUID identifiant, IdentifiantEtablissement etablissement,
                                PerimetreDuTransfert perimetre, MotifDeChangement motif,
                                Optional<String> motifDAcceptation, Geste geste, List<ElementDeCharge> elements,
                                Optional<UUID> retourDe) {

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
        retourDe = retourDe == null ? Optional.empty() : retourDe;
    }

    /** Un transfert qui ne rend rien. */
    public TransfertDeCharge(UUID identifiant, IdentifiantEtablissement etablissement, PerimetreDuTransfert perimetre,
                             MotifDeChangement motif, Optional<String> motifDAcceptation, Geste geste,
                             List<ElementDeCharge> elements) {
        this(identifiant, etablissement, perimetre, motif, motifDAcceptation, geste, elements, Optional.empty());
    }

    /**
     * Les éléments qu'un retour peut rendre : ceux d'un autre module que ce transfert a fait passer — tâches, demandes,
     * plans, suivis. Les occurrences de la période restent à qui les a reçues : un intervenant retiré d'une occurrence
     * n'y revient pas (US-420), et celles d'après la période ne lui ont jamais été retirées. Seul un transfert
     * temporaire se rend; un transfert sans terme ou un retour, non.
     */
    public Set<UUID> aRendre() {
        if (!perimetre.estTemporaire() || retourDe.isPresent()) {
            throw new RegleMetierViolee("refus.domaine.continuite.seul-transfert-temporaire-se-rend",
                    "Seul un transfert temporaire se rend à l'intervenant de retour.");
        }
        return elements.stream().filter(ElementDeCharge::estTransferable)
                .filter(element -> element.nature() != NatureDeCharge.OCCURRENCE).map(ElementDeCharge::identifiant)
                .collect(Collectors.toUnmodifiableSet());
    }

    public long transferes() {
        return elements.stream().filter(ElementDeCharge::estTransferable).count();
    }

    public long laissesEnPlace() {
        return elements.size() - transferes();
    }
}
