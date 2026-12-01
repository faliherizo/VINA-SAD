package ca.vinaitsolution.telesoin.domain.chronologie;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;

/**
 * Ce qui se lit sous un élément de la chronologie, sans en être un : l'addenda d'une note, le motif d'une
 * rectification, le jalon d'une demande (ADR-0042). Le complément reste attaché à son élément : le
 * présenter comme une ligne à part le séparerait de ce qu'il complète.
 *
 * @param nature    ce qu'est le complément, en clair (« Addenda », « Assignation »…)
 * @param texte     son contenu
 * @param auteur    qui l'a consigné; absent d'un jalon que le code pose sans auteur
 * @param consigneA quand il a été consigné
 */
public record ComplementDElement(String nature, String texte, String auteur, Instant consigneA) {

    public ComplementDElement {
        if (nature == null || nature.isBlank() || texte == null || texte.isBlank() || consigneA == null) {
            throw new RegleMetierViolee("refus.domaine.chronologie.complement-dit-contient-quand-ete-consigne",
                    "Un complément dit ce qu'il est, ce qu'il contient et quand il a été "
                    + "consigné.");
        }
        nature = nature.strip();
        texte = texte.strip();
        auteur = auteur == null || auteur.isBlank() ? null : auteur.strip();
    }
}
