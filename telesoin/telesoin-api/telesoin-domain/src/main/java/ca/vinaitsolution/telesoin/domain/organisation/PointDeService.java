package ca.vinaitsolution.telesoin.domain.organisation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.Optional;
import java.util.Set;

/**
 * Unité administrative rattachée à un territoire — CLSC, point de service, port d'attache
 * (critère 1.3 du Devis). Le code garde le nom historique de « point de service » : il figure dans
 * les adresses et les extractions déjà livrées (ADR-0024).
 *
 * <p>Porte l'adresse qui sert à la logistique du parc et à la lecture des rapports d'activité, son
 * <strong>type</strong> et les <strong>services</strong> qu'elle offre — deux référentiels de
 * l'établissement (ADR-0004), facultatifs : une unité créée avant eux reste valide, sans valeur
 * inventée. Comme le {@link Territoire}, elle filtre, agrège et paramètre, sans jamais refuser.
 *
 * @param type     type d'unité (référentiel {@code type-d-unite-administrative}), s'il est connu
 * @param services services offerts (référentiel {@code service-offert})
 */
public record PointDeService(String code, IdentifiantEtablissement etablissement,
                             String codeTerritoire, String libelle, String adresse,
                             Optional<IdentifiantValeur> type, Set<IdentifiantValeur> services,
                             boolean actif) {

    public PointDeService {
        if (code == null || code.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.organisation.code-point-service-obligatoire",
                    "Le code du point de service est obligatoire.");
        }
        if (etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.organisation.point-service-appartient-toujours-etablissement",
                    "Un point de service appartient toujours à un établissement.");
        }
        if (codeTerritoire == null || codeTerritoire.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.organisation.point-service-rattache-territoire",
                    "Un point de service est rattaché à un territoire.");
        }
        if (libelle == null || libelle.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.organisation.libelle-point-service-obligatoire",
                    "Le libellé du point de service est obligatoire.");
        }
        code = code.trim().toUpperCase();
        codeTerritoire = codeTerritoire.trim().toUpperCase();
        libelle = libelle.trim();
        type = type == null ? Optional.empty() : type;
        services = services == null ? Set.of() : Set.copyOf(services);
    }

    /** Unité active, sans type ni service : ce qu'une saisie minimale déclare. */
    public PointDeService(String code, IdentifiantEtablissement etablissement, String codeTerritoire,
                          String libelle, String adresse) {
        this(code, etablissement, codeTerritoire, libelle, adresse, Optional.empty(), Set.of(), true);
    }

    /** Nouvelle description de l'unité; son code, son territoire et son état ne changent pas. */
    public PointDeService decrite(String nouveauLibelle, String nouvelleAdresse,
                                  Optional<IdentifiantValeur> nouveauType,
                                  Set<IdentifiantValeur> nouveauxServices) {
        return new PointDeService(code, etablissement, codeTerritoire, nouveauLibelle, nouvelleAdresse,
                nouveauType, nouveauxServices, actif);
    }

    /** Retire l'unité des choix offerts; équipes et ports d'attache qui la nomment la gardent. */
    public PointDeService desactive() {
        return new PointDeService(code, etablissement, codeTerritoire, libelle, adresse, type, services,
                false);
    }

    public PointDeService reactive() {
        return new PointDeService(code, etablissement, codeTerritoire, libelle, adresse, type, services,
                true);
    }
}
