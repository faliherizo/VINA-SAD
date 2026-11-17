package ca.vinaitsolution.telesoin.domain.organisation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Point de service rattaché à un territoire — CLSC, hôpital, clinique de proximité.
 *
 * <p>Porte l'adresse et le fuseau d'activité qui servent à la logistique du parc et à la lecture des
 * rapports d'activité. Comme le {@link Territoire}, il filtre et agrège sans jamais refuser.
 */
public record PointDeService(String code, IdentifiantEtablissement etablissement,
                             String codeTerritoire, String libelle, String adresse) {

    public PointDeService {
        if (code == null || code.isBlank()) {
            throw new RegleMetierViolee("Le code du point de service est obligatoire.");
        }
        if (etablissement == null) {
            throw new RegleMetierViolee("Un point de service appartient toujours à un établissement.");
        }
        if (codeTerritoire == null || codeTerritoire.isBlank()) {
            throw new RegleMetierViolee("Un point de service est rattaché à un territoire.");
        }
        if (libelle == null || libelle.isBlank()) {
            throw new RegleMetierViolee("Le libellé du point de service est obligatoire.");
        }
        code = code.trim().toUpperCase();
        codeTerritoire = codeTerritoire.trim().toUpperCase();
        libelle = libelle.trim();
    }
}
