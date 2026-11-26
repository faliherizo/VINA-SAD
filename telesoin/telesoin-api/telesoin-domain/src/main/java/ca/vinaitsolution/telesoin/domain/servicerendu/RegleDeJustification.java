package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;

/**
 * Les natures de réalisation qui exigent une justification dans un établissement (critère 7.3, ADR-0043),
 * lues dans les paramètres du module. Une nature « entièrement réalisé » n'en exige jamais : elle n'a
 * rien à justifier.
 */
public record RegleDeJustification(Set<NatureDeRealisation> exigees) {

    public RegleDeJustification {
        EnumSet<NatureDeRealisation> retenues = EnumSet.noneOf(NatureDeRealisation.class);
        if (exigees != null) {
            exigees.stream().filter(nature -> !nature.estEntierementRealise()).forEach(retenues::add);
        }
        exigees = Set.copyOf(retenues);
    }

    /** Tout service qui n'est pas entièrement réalisé se justifie. */
    public static RegleDeJustification parDefaut() {
        return new RegleDeJustification(EnumSet.copyOf(Arrays.stream(NatureDeRealisation.values())
                .filter(NatureDeRealisation::exigeUneJustificationParDefaut).toList()));
    }

    public boolean exige(NatureDeRealisation nature) {
        return exigees.contains(nature);
    }

    /** Refuse le constat dont la nature exige une justification qu'il ne porte pas. */
    public void exigerJustifie(ConstatDuService constat) {
        if (exige(constat.nature()) && constat.justification().isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.service-ete-entierement-realise-choisissez-motif",
                    "Ce service n'a pas été entièrement réalisé : choisissez le motif qui le "
                    + "justifie.");
        }
    }
}
