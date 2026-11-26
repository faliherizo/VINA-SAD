package ca.vinaitsolution.telesoin.domain.plan;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.UUID;

/**
 * Qui porte un élément du plan : un intervenant de l'établissement, une équipe, ou un partenaire nommé
 * en texte libre (critère 4.2; PSI).
 *
 * <p>Le libellé est conservé tel qu'on le lisait au moment de la version : un compte renommé ou une
 * équipe dissoute depuis ne réécrivent pas ce que le plan disait. Le partenaire n'a ni compte ni
 * fiche — aucun portail partenaire n'est construit (lot I) : son nom suffit à dire qui s'est engagé.
 *
 * @param reference identifiant du compte (intervenant) ou de l'équipe; {@code null} pour un partenaire
 */
public record Responsable(Nature nature, String reference, String libelle) {

    static final int LIBELLE_MAXIMUM = 200;
    static final int REFERENCE_MAXIMUM = 128;

    /** La sorte de responsable, qui dit comment la référence se vérifie. */
    public enum Nature {
        /** Un compte de l'établissement; la référence est son identifiant de connexion. */
        INTERVENANT("Intervenant"),
        /** Une équipe de l'établissement; la référence est son identifiant. */
        EQUIPE("Équipe"),
        /** Un partenaire hors de l'établissement (organisme, ressource), nommé seulement. */
        PARTENAIRE("Partenaire");

        private final String enClair;

        Nature(String enClair) {
            this.enClair = enClair;
        }

        public String enClair() {
            return enClair;
        }
    }

    public Responsable {
        if (nature == null) {
            throw new RegleMetierViolee("refus.domaine.plan.indiquez-agit-intervenant-equipe-partenaire",
                    "Indiquez s'il s'agit d'un intervenant, d'une équipe ou d'un partenaire.");
        }
        libelle = TexteDuPlan.exiger(libelle, "Le nom du responsable", LIBELLE_MAXIMUM);
        reference = nature == Nature.PARTENAIRE ? null
                : TexteDuPlan.exiger(reference, "La référence de l'intervenant ou de l'équipe", REFERENCE_MAXIMUM);
    }

    public static Responsable intervenant(String identifiantDeConnexion, String nom) {
        return new Responsable(Nature.INTERVENANT, identifiantDeConnexion, nom);
    }

    public static Responsable equipe(UUID equipe, String libelle) {
        return new Responsable(Nature.EQUIPE, equipe == null ? null : equipe.toString(), libelle);
    }

    public static Responsable partenaire(String nom) {
        return new Responsable(Nature.PARTENAIRE, null, nom);
    }

    /**
     * Vrai si les deux désignent le même responsable : même compte ou même équipe, ou, pour un
     * partenaire, le même nom sans égard à la casse.
     */
    public boolean designeLeMeme(Responsable autre) {
        if (nature != autre.nature) {
            return false;
        }
        return nature == Nature.PARTENAIRE ? libelle.equalsIgnoreCase(autre.libelle) : reference.equals(autre.reference);
    }

    /** « Équipe : Soins infirmiers SAD », tel que l'historique et la comparaison l'écrivent. */
    public String enClair() {
        return nature.enClair() + " : " + libelle;
    }
}
