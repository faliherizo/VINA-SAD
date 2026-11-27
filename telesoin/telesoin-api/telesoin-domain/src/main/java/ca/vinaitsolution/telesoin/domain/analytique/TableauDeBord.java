package ca.vinaitsolution.telesoin.domain.analytique;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDuPartage;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Un tableau de bord composé par l'établissement (critère 11.3, ADR-0139) : des tuiles, chacune un graphique sur une
 * vue analytique pseudonymisée.
 *
 * <p>Mêmes règles qu'un rapport construit ({@link RapportAnalytique}, ADR-0098) : il ne garde que ses définitions,
 * jamais un résultat, et se rafraîchit sous les droits de qui l'ouvre; son auteur seul le modifie ou le supprime;
 * le partager à l'établissement le montre, il ne le cède pas; il ne se partage pas à une équipe.
 */
public record TableauDeBord(UUID identifiant, IdentifiantEtablissement etablissement, String proprietaire, String nom,
                            List<TuileDeTableau> tuiles, PorteeDuPartage partage, Instant creeA, Instant modifieA) {

    public static final int TUILES_AU_PLUS = 12;
    private static final int NOM_AU_PLUS = 120;

    /** Ce que l'auteur saisit : nom, tuiles, partage. */
    public record Contenu(String nom, List<TuileDeTableau> tuiles, PorteeDuPartage partage) {
    }

    public TableauDeBord {
        if (identifiant == null || etablissement == null || proprietaire == null || proprietaire.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.analytique.tableau-sans-auteur",
                    "Un tableau de bord porte son identifiant, son établissement et son auteur.");
        }
        nom = nomValide(nom);
        tuiles = tuilesValides(tuiles);
        partage = partageValide(partage);
        if (creeA == null || modifieA == null || modifieA.isBefore(creeA)) {
            throw new RegleMetierViolee("refus.domaine.analytique.tableau-mal-date",
                    "Un tableau de bord est daté de sa création, puis de sa dernière modification.");
        }
    }

    public static TableauDeBord nouveau(UUID identifiant, IdentifiantEtablissement etablissement, String proprietaire,
                                        Contenu contenu, Instant maintenant) {
        return new TableauDeBord(identifiant, etablissement, proprietaire, contenu.nom(), contenu.tuiles(),
                contenu.partage(), maintenant, maintenant);
    }

    public boolean appartientA(String utilisateur) {
        return proprietaire.equals(utilisateur);
    }

    public boolean estPartage() {
        return partage == PorteeDuPartage.ETABLISSEMENT;
    }

    /** Son auteur le voit toujours; toute personne de l'établissement qui compose des tableaux, s'il y est partagé. */
    public boolean estVisiblePar(String utilisateur) {
        return appartientA(utilisateur) || estPartage();
    }

    /** Le même tableau, au contenu remplacé par son auteur. */
    public TableauDeBord modifier(String auteur, Contenu contenu, Instant maintenant) {
        if (!appartientA(auteur)) {
            throw new RegleMetierViolee("refus.domaine.analytique.tableau-modifie-par-un-autre",
                    "Seule la personne qui a enregistré un tableau de bord le modifie.");
        }
        return new TableauDeBord(identifiant, etablissement, proprietaire, contenu.nom(), contenu.tuiles(),
                contenu.partage(), creeA, maintenant.isBefore(creeA) ? creeA : maintenant);
    }

    private static String nomValide(String nom) {
        if (nom == null || nom.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.analytique.tableau-sans-nom", "Un tableau de bord porte un nom.");
        }
        String retenu = nom.strip();
        if (retenu.length() > NOM_AU_PLUS) {
            throw new RegleMetierViolee("refus.domaine.analytique.nom-de-tableau-trop-long",
                    "Le nom d'un tableau de bord ne dépasse pas 120 caractères.");
        }
        return retenu;
    }

    private static List<TuileDeTableau> tuilesValides(List<TuileDeTableau> tuiles) {
        List<TuileDeTableau> retenues = tuiles == null ? List.of() : List.copyOf(tuiles);
        if (retenues.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.analytique.tableau-sans-tuile",
                    "Un tableau de bord compte au moins une tuile : composez un graphique, puis ajoutez-le.");
        }
        if (retenues.size() > TUILES_AU_PLUS) {
            throw new RegleMetierViolee("refus.domaine.analytique.tableau-trop-de-tuiles",
                    "Un tableau de bord compte au plus 12 tuiles.");
        }
        return retenues;
    }

    private static PorteeDuPartage partageValide(PorteeDuPartage partage) {
        PorteeDuPartage retenu = partage == null ? PorteeDuPartage.PERSONNELLE : partage;
        if (retenu == PorteeDuPartage.EQUIPE) {
            throw new RegleMetierViolee("refus.domaine.analytique.tableau-partage-a-une-equipe",
                    "Un tableau de bord se garde pour soi ou se partage à l'établissement.");
        }
        return retenu;
    }
}
