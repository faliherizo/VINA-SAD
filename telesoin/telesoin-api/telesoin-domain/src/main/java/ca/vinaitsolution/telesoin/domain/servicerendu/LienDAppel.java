package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.UUID;

/**
 * Le lien entre une occurrence planifiée et un appel qui l'a réalisée (critère 5.8, ADR-0074) : un appel ou une
 * téléconsultation planifiés se suivent jusqu'au réalisé. En ajout seul.
 */
public record LienDAppel(UUID occurrence, UUID appel, IdentifiantEtablissement etablissement, String par,
                         Instant le) {

    public LienDAppel {
        if (occurrence == null || appel == null || etablissement == null || par == null || par.isBlank()
                || le == null) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.lien-appel-nomme-son-occurrence-son-appel-son",
                    "Un lien d'appel nomme son occurrence, son appel, son auteur et sa date.");
        }
    }

    /**
     * Un appel ne réalise une occurrence que s'il a été tenu avec son usager, le jour de l'occurrence.
     *
     * @param jourDeLAppel le jour, au calendrier de l'établissement, où l'appel s'est ouvert
     */
    public static void exigerCompatible(OccurrencePrevue prevue, AppelTenu appel, java.time.LocalDate jourDeLAppel) {
        if (prevue.usager().filter(appel.usager()::equals).isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.appel-ete-tenu-avec-usager-occurrence",
                    "Cet appel n'a pas été tenu avec l'usager de l'occurrence.");
        }
        if (!jourDeLAppel.equals(prevue.jour())) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.appel-eu-lieu-jour-occurrence",
                    "Cet appel n'a pas eu lieu le jour de l'occurrence.");
        }
    }
}
