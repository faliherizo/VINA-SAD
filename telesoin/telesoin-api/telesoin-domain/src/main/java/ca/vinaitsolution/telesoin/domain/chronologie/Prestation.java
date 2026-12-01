package ca.vinaitsolution.telesoin.domain.chronologie;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Le service et les actes réalisés qu'un élément de la chronologie porte (critère 3.6 du Devis, ADR-0042) :
 * ce qui permet de chercher au dossier « tout ce qui touche les soins infirmiers » ou « les bains donnés ».
 *
 * <p>Seule la source connaît cette information : une demande nomme le service demandé, une intervention
 * planifiée le service prévu, un service rendu le service effectivement rendu et les tâches faites. Un
 * élément qui n'en porte pas n'en reçoit pas d'office : le dire « sans service » est plus juste que de lui
 * en prêter un.
 *
 * @param service le service de l'élément (valeur du référentiel « service-offert »)
 * @param actes   les actes réalisés, sans doublon, dans l'ordre où la source les a donnés
 */
public record Prestation(Optional<Valeur> service, List<Valeur> actes) {

    public static final Prestation AUCUNE = new Prestation(Optional.empty(), List.of());

    /**
     * Une valeur de référentiel citée par l'élément : son identifiant, que le filtre compare, et son libellé,
     * que l'écran affiche.
     */
    public record Valeur(String identifiant, String libelle) {

        public Valeur {
            if (identifiant == null || identifiant.isBlank() || libelle == null || libelle.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.chronologie.service-acte-cite-dossier-identifiant-libelle",
                        "Un service ou un acte cité au dossier a son identifiant et son libellé.");
            }
            identifiant = identifiant.strip();
            libelle = libelle.strip();
        }
    }

    public Prestation {
        service = service == null ? Optional.empty() : service;
        Map<String, Valeur> uniques = new LinkedHashMap<>();
        (actes == null ? List.<Valeur>of() : actes).forEach(acte -> uniques.putIfAbsent(acte.identifiant(), acte));
        actes = List.copyOf(uniques.values());
    }

    /** Le service seul, sans acte. */
    public static Prestation duService(Valeur service) {
        return new Prestation(Optional.of(service), List.of());
    }

    boolean estDuService(String identifiant) {
        return service.filter(valeur -> valeur.identifiant().equals(identifiant)).isPresent();
    }

    boolean comprendLActe(String identifiant) {
        return actes.stream().anyMatch(acte -> acte.identifiant().equals(identifiant));
    }
}
