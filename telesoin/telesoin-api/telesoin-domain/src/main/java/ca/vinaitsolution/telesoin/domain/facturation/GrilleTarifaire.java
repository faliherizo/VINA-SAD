package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.UUID;

/**
 * Une version de la grille tarifaire d'un prestataire, mise en vigueur d'un geste (critère 9.1, US-469) : son
 * numéro, l'empreinte du fichier, le nombre de tarifs, le motif, qui et quand. En ajout seul : une grille corrigée est
 * une version de plus, dont les tarifs l'emportent sur les plus anciens pour les jours qu'ils couvrent.
 */
public record GrilleTarifaire(UUID identifiant, IdentifiantEtablissement etablissement, UUID partenaire, int numero,
                              String empreinte, int tarifs, String motif, String par, Instant le) {

    public static final int MOTIF_MAXIMUM = 300;

    public GrilleTarifaire {
        motif = motif == null ? "" : motif.strip();
        if (identifiant == null || etablissement == null || partenaire == null || numero < 1 || empreinte == null
                || tarifs < 1 || par == null || par.isBlank() || le == null) {
            throw new RegleMetierViolee("refus.domaine.facturation.grille-son-prestataire-son-numero-son-empreinte",
                    "Une grille a son prestataire, son numéro, son empreinte, ses tarifs et son "
                    + "auteur.");
        }
        if (motif.isEmpty() || motif.length() > MOTIF_MAXIMUM) {
            throw new RegleMetierViolee("refus.domaine.facturation.mettre-grille-vigueur-exige-motif-300-caracteres",
                    "Mettre une grille en vigueur exige un motif de 300 caractères au plus.");
        }
    }
}
