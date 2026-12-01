package ca.vinaitsolution.telesoin.domain.chronologie;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;

/**
 * Une ligne de l'historique du dossier (critère 3.4 du Devis, ADR-0042) : qui a modifié quoi, et quand.
 *
 * <p>Comme l'élément de chronologie, c'est une vue : la source la tire de son propre historique en ajout
 * seul — versions de la fiche, rectifications et addenda des notes, corrections de fiches, versions des
 * plans, événements des demandes, déclarations de consentement, annulations d'interventions. Aucune
 * nouvelle trace n'est écrite pour la produire.
 *
 * @param reference   la rubrique, et l'identifiant de la ligne dans sa source
 * @param description ce qui a été modifié, et comment
 * @param auteur      qui l'a fait
 * @param consigneeA  quand ce fut écrit
 */
public record ModificationDuDossier(ElementDeChronologie.Reference reference, Description description,
                                    String auteur, Instant consigneeA) {

    /**
     * @param objet       ce qui a été modifié (« Fiche de l'usager », « Plan “Soutien à domicile”, version 3 »)
     * @param changements chaque changement, en clair (« Téléphone : 418 555-0101 → 418 555-0199 »)
     */
    public record Description(String objet, List<String> changements) {

        public Description {
            if (objet == null || objet.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.chronologie.modification-dossier-dit-modifie",
                        "Une modification du dossier dit ce qu'elle a modifié.");
            }
            objet = objet.strip();
            changements = changements == null ? List.of() : changements.stream()
                    .filter(changement -> changement != null && !changement.isBlank()).map(String::strip).toList();
        }
    }

    public ModificationDuDossier {
        if (reference == null || description == null || consigneeA == null) {
            throw new RegleMetierViolee("refus.domaine.chronologie.modification-dossier-nomme-rubrique-objet-instant",
                    "Une modification du dossier nomme sa rubrique, son objet et son instant.");
        }
        if (auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.chronologie.modification-dossier-imputable-auteur",
                    "Une modification du dossier est imputable à son auteur.");
        }
        auteur = auteur.strip();
    }

    public RubriqueDuDossier rubrique() {
        return reference.rubrique();
    }

    String texteCherchable() {
        return description.objet() + "\n" + String.join("\n", description.changements());
    }
}
