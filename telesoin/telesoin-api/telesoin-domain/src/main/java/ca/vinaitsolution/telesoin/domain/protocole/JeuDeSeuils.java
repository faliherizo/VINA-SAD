package ca.vinaitsolution.telesoin.domain.protocole;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/**
 * Version datée des seuils applicables à un usager.
 *
 * <p>Décision d'architecture AD-03 : les seuils ne sont jamais modifiés en place. Chaque ajustement
 * crée une nouvelle version, datée et attribuée à son auteur, et les versions antérieures demeurent
 * lisibles. C'est ce qui permet de répondre sans réserve à la question 15 de l'avis — modifier un
 * seuil ne réécrit pas l'historique des alertes déjà générées.
 */
public record JeuDeSeuils(
        IdentifiantUsager usager,
        int numeroVersion,
        Instant entreeEnVigueur,
        String auteur,
        String motif,
        Map<Parametre, Seuil> seuils) {

    public JeuDeSeuils {
        if (usager == null) {
            throw new RegleMetierViolee("refus.domaine.protocole.jeu-seuils-toujours-rattache-usager",
                    "Un jeu de seuils est toujours rattaché à un usager.");
        }
        if (numeroVersion < 1) {
            throw new RegleMetierViolee("refus.domaine.protocole.numero-version-jeu-seuils-commence-1",
                    "Le numéro de version d'un jeu de seuils commence à 1.");
        }
        if (entreeEnVigueur == null) {
            throw new RegleMetierViolee("refus.domaine.protocole.date-entree-vigueur-jeu-seuils-obligatoire",
                    "La date d'entrée en vigueur d'un jeu de seuils est obligatoire.");
        }
        if (auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.protocole.auteur-jeu-seuils-obligatoire-tracabilite-exige",
                    "L'auteur d'un jeu de seuils est obligatoire — la traçabilité l'exige.");
        }
        seuils = seuils == null || seuils.isEmpty()
                ? Map.of()
                : Map.copyOf(new EnumMap<>(seuils));
    }

    /** Seuil applicable à un paramètre, s'il en existe un. Jamais {@code null}. */
    public Optional<Seuil> pour(Parametre parametre) {
        return Optional.ofNullable(seuils.get(parametre));
    }

    /**
     * Produit la version suivante à partir de celle-ci. La version courante demeure intacte et
     * reste consultable — c'est l'essence du régime versionné.
     */
    public JeuDeSeuils avecSeuil(Parametre parametre, Seuil nouveauSeuil, Instant maintenant,
                                 String auteurModification, String motifModification) {
        Map<Parametre, Seuil> copie = new EnumMap<>(Parametre.class);
        copie.putAll(seuils);
        copie.put(parametre, nouveauSeuil);
        return new JeuDeSeuils(usager, numeroVersion + 1, maintenant, auteurModification,
                motifModification, copie);
    }

    public static JeuDeSeuils initial(IdentifiantUsager usager, Instant maintenant, String auteur,
                                      Map<Parametre, Seuil> seuils) {
        return new JeuDeSeuils(usager, 1, maintenant, auteur, "Seuils initiaux du protocole", seuils);
    }
}
