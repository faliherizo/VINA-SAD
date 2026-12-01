package ca.vinaitsolution.telesoin.domain.tournee;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;
import java.util.Optional;

/**
 * Ce que l'intervenant emporte d'un usager qu'il visite (critères 6.4 et 16.11 du Devis, ADR-0050), et
 * rien d'autre : son nom, l'adresse du lieu de prestation, les consignes de sécurité en vigueur et le plan
 * en vigueur résumé. Ni numéro d'assurance maladie, ni date de naissance, ni dossier de santé : un téléphone
 * perdu ne doit pas emporter plus que ce qu'une visite exige.
 *
 * @param consignes texte des consignes de sécurité en vigueur, catégorie en tête — mises en évidence
 * @param plans      pour chaque plan en vigueur, son titre et ses objectifs actifs
 * @param plansALire les mêmes plans, élément par élément (critère 4.2)
 */
public record DossierDeTournee(IdentifiantUsager usager, String nom, Optional<String> adresse,
                               List<String> consignes, List<String> plans, List<PlanDeTournee> plansALire) {

    /** Sans plan détaillé. */
    public DossierDeTournee(IdentifiantUsager usager, String nom, Optional<String> adresse, List<String> consignes,
                            List<String> plans) {
        this(usager, nom, adresse, consignes, plans, List.of());
    }

    public DossierDeTournee {
        if (usager == null || nom == null || nom.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.tournee.dossier-tournee-nomme-usager",
                    "Un dossier de tournée nomme son usager.");
        }
        adresse = adresse == null ? Optional.empty() : adresse;
        consignes = consignes == null ? List.of() : List.copyOf(consignes);
        plans = plans == null ? List.of() : List.copyOf(plans);
        plansALire = plansALire == null ? List.of() : List.copyOf(plansALire);
    }
}
