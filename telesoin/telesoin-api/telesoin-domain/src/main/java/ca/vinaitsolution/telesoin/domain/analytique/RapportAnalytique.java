package ca.vinaitsolution.telesoin.domain.analytique;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDuPartage;
import java.time.Instant;
import java.util.UUID;

/**
 * Un rapport composé dans le constructeur et enregistré sous un nom (critère 11.3, ADR-0098).
 *
 * <p>Mêmes règles que les vues de rapport enregistrées (ADR-0034) : il ne garde que sa définition, jamais un
 * résultat, et se rejoue sous les droits de qui l'ouvre; il appartient à son auteur, seul à le modifier ou à le
 * supprimer; le partager à l'établissement le montre, il ne le cède pas. Il ne se partage pas à une équipe : les vues
 * analytiques ne portent pas d'équipe responsable que la portée d'équipe saurait vérifier.
 */
public record RapportAnalytique(UUID identifiant, IdentifiantEtablissement etablissement, String proprietaire,
                                String nom, DefinitionDeRapport definition, PorteeDuPartage partage, Instant creeA,
                                Instant modifieA) {

    private static final int NOM_AU_PLUS = 120;

    public RapportAnalytique {
        if (identifiant == null || etablissement == null || proprietaire == null || proprietaire.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.analytique.rapport-enregistre-porte-identifiant-etablissement-auteur",
                    "Un rapport enregistré porte son identifiant, son établissement et son auteur.");
        }
        nom = nomValide(nom);
        if (definition == null) {
            throw new RegleMetierViolee("refus.domaine.analytique.rapport-enregistre-porte-definition",
                    "Un rapport enregistré porte sa définition.");
        }
        partage = partageValide(partage);
        if (creeA == null || modifieA == null || modifieA.isBefore(creeA)) {
            throw new RegleMetierViolee("refus.domaine.analytique.rapport-date-creation-puis-derniere-modification",
                    "Un rapport est daté de sa création, puis de sa dernière modification.");
        }
    }

    public static RapportAnalytique nouveau(UUID identifiant, IdentifiantEtablissement etablissement,
                                            String proprietaire, Contenu contenu, Instant maintenant) {
        return new RapportAnalytique(identifiant, etablissement, proprietaire, contenu.nom(), contenu.definition(),
                contenu.partage(), maintenant, maintenant);
    }

    /** Ce que l'auteur saisit : nom, définition, partage. */
    public record Contenu(String nom, DefinitionDeRapport definition, PorteeDuPartage partage) {
    }

    public boolean appartientA(String utilisateur) {
        return proprietaire.equals(utilisateur);
    }

    public boolean estPartage() {
        return partage == PorteeDuPartage.ETABLISSEMENT;
    }

    /** Son auteur le voit toujours; toute personne de l'établissement, s'il y est partagé. */
    public boolean estVisiblePar(String utilisateur) {
        return appartientA(utilisateur) || estPartage();
    }

    /** Le même rapport, au contenu remplacé par son auteur. */
    public RapportAnalytique modifier(String auteur, Contenu contenu, Instant maintenant) {
        if (!appartientA(auteur)) {
            throw new RegleMetierViolee("refus.domaine.analytique.seule-personne-qui-enregistre-rapport-modifie",
                    "Seule la personne qui a enregistré un rapport le modifie.");
        }
        return new RapportAnalytique(identifiant, etablissement, proprietaire, contenu.nom(), contenu.definition(),
                contenu.partage(), creeA, maintenant.isBefore(creeA) ? creeA : maintenant);
    }

    private static String nomValide(String nom) {
        if (nom == null || nom.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.analytique.rapport-enregistre-porte-nom",
                    "Un rapport enregistré porte un nom.");
        }
        String retenu = nom.strip();
        if (retenu.length() > NOM_AU_PLUS) {
            throw new RegleMetierViolee("refus.domaine.analytique.nom-rapport-depasse-120-caracteres",
                    "Le nom d'un rapport ne dépasse pas 120 caractères.");
        }
        return retenu;
    }

    private static PorteeDuPartage partageValide(PorteeDuPartage partage) {
        PorteeDuPartage retenu = partage == null ? PorteeDuPartage.PERSONNELLE : partage;
        if (retenu == PorteeDuPartage.EQUIPE) {
            throw new RegleMetierViolee("refus.domaine.analytique.rapport-construit-garde-soi-partage-etablissement",
                    "Un rapport construit se garde pour soi ou se partage à l'établissement.");
        }
        return retenu;
    }
}
