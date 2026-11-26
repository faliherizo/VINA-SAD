package ca.vinaitsolution.telesoin.domain.organisation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Port d'attache d'un intervenant : l'unité administrative d'où il part et dont il relève
 * (critères 1.3 et 5.1 du Devis).
 *
 * <p>Distinct de l'appartenance aux équipes : une intervenante peut prêter main-forte à deux équipes
 * et n'avoir qu'un port d'attache. C'est ce port qui situe sa charge sur un territoire et lui fait
 * hériter des paramètres de son unité (ADR-0024). Un intervenant sans port d'attache reste valide :
 * les comptes existants n'en ont pas, et en inventer un fausserait la charge des territoires.
 */
public record PortDAttache(IdentifiantEtablissement etablissement, String intervenant,
                           String codeUnite) {

    public PortDAttache {
        if (etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.organisation.port-attache-appartient-toujours-etablissement",
                    "Un port d'attache appartient toujours à un établissement.");
        }
        if (intervenant == null || intervenant.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.organisation.port-attache-nomme-son-intervenant",
                    "Le port d'attache nomme son intervenant.");
        }
        if (codeUnite == null || codeUnite.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.organisation.port-attache-nomme-son-unite-administrative",
                    "Le port d'attache nomme son unité administrative.");
        }
        intervenant = intervenant.trim();
        codeUnite = codeUnite.trim().toUpperCase();
    }
}
