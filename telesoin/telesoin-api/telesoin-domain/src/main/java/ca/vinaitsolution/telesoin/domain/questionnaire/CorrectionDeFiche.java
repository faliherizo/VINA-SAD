package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.exercice.MotifDeCorrection;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.UUID;

/**
 * Correction d'une fiche de formulaire par ajout (Devis 4.6, 4.7; ADR-0039).
 *
 * <p>Une fiche remplie est un fait clinique en écriture seule : on ne la réécrit pas. La corriger, c'est
 * remplir une nouvelle fiche du même formulaire, dans la même version — pour qu'elle se lise avec les
 * mêmes questions —, et inscrire le lien qui dit laquelle elle corrige, par qui, quand et pourquoi.
 * L'originale reste lisible, marquée corrigée.
 *
 * @param motif motif admis par la règle du formulaire; {@code null} s'il était facultatif et non saisi
 */
public record CorrectionDeFiche(UUID identifiant, IdentifiantEtablissement etablissement,
                                IdentifiantUsager usager, UUID ficheCorrigee, UUID ficheCorrective,
                                String motif, String auteur, Instant consigneeA) {

    public CorrectionDeFiche {
        if (identifiant == null || etablissement == null || usager == null || ficheCorrigee == null
                || ficheCorrective == null || auteur == null || auteur.isBlank() || consigneeA == null) {
            throw new RegleMetierViolee(
                    "refus.domaine.questionnaire.correction-fiche-designe-ses-deux-fiches-son", "Une correction de fiche désigne ses deux fiches, son usager, son auteur et son instant.");
        }
        if (ficheCorrigee.equals(ficheCorrective)) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.fiche-corrige-meme",
                    "Une fiche ne se corrige pas elle-même.");
        }
    }

    /**
     * Lie la fiche corrective à l'originale, après avoir vérifié qu'elle la corrige vraiment : même
     * usager, même formulaire, même version, plus récente, et différente.
     */
    public static CorrectionDeFiche corriger(ReponseQuestionnaire originale, ReponseQuestionnaire corrective,
                                             MotifDeCorrection motif) {
        if (motif == null) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.correction-passe-regle-son-formulaire-dit-si",
                    "Une correction passe par la règle de son formulaire, qui dit si le motif "
                    + "est requis.");
        }
        if (!originale.usager().equals(corrective.usager())
                || !originale.etablissement().equals(corrective.etablissement())
                || !originale.codeQuestionnaire().equals(corrective.codeQuestionnaire())
                || originale.numeroVersion() != corrective.numeroVersion()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.correction-remplit-meme-formulaire-meme-version",
                    "Une correction se remplit sur le même formulaire, dans la même version, "
                    + "pour le même usager.");
        }
        if (corrective.repondueA().isBefore(originale.repondueA())) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.correction-suit-fiche-corrige",
                    "Une correction suit la fiche qu'elle corrige.");
        }
        if (originale.reponses().equals(corrective.reponses())) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.correction-change-aucune-reponse-rien-corriger",
                    "Cette correction ne change aucune réponse : il n'y a rien à corriger.");
        }
        return new CorrectionDeFiche(UUID.randomUUID(), corrective.etablissement(), corrective.usager(),
                originale.identifiant(), corrective.identifiant(), motif.texte().orElse(null), corrective.auteur(),
                corrective.repondueA());
    }
}
