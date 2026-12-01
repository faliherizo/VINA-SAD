package ca.vinaitsolution.telesoin.domain.billetterie;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Un fait de l'historique d'une demande de soutien, en ajout seul (ADR-0105).
 *
 * @param interne  vrai pour une note que seul le soutien lit; le demandeur ne voit que les faits publics
 * @param texte    le commentaire, la solution appliquée ou le motif; vide pour les faits qui n'en portent pas
 * @param priorite le niveau attribué, pour une qualification seulement
 */
public record EvenementDuBillet(UUID identifiant, NatureDeLEvenement nature, String auteur, Instant survenuA,
                                String texte, boolean interne, Optional<PrioriteDeSoutien> priorite) {

    public static final int LONGUEUR_DU_TEXTE = 4000;

    private static final Set<NatureDeLEvenement> AVEC_TEXTE = EnumSet.of(NatureDeLEvenement.COMMENTAIRE,
            NatureDeLEvenement.RESOLUTION, NatureDeLEvenement.REOUVERTURE);

    public EvenementDuBillet {
        if (identifiant == null || nature == null || auteur == null || auteur.isBlank() || survenuA == null
                || priorite == null) {
            throw new RegleMetierViolee("refus.domaine.billetterie.fait-demande-porte-nature-auteur-instant",
                    "Un fait de la demande porte sa nature, son auteur et son instant.");
        }
        texte = texte == null ? "" : texte.strip();
        if (texte.length() > LONGUEUR_DU_TEXTE || AVEC_TEXTE.contains(nature) && texte.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.billetterie.fait-demande-exige-texte-plus-caracteres",
                    "Ce fait de la demande exige un texte d'au plus {{longueurDuTexte}} caractères.",
                    ParametreDeRefus.texte("longueurDuTexte", String.valueOf(LONGUEUR_DU_TEXTE)));
        }
        if ((nature == NatureDeLEvenement.QUALIFICATION) != priorite.isPresent()) {
            throw new RegleMetierViolee("refus.domaine.billetterie.seule-qualification-porte-niveau-priorite",
                    "Seule une qualification porte un niveau de priorité.");
        }
        if (interne && nature != NatureDeLEvenement.COMMENTAIRE) {
            throw new RegleMetierViolee("refus.domaine.billetterie.seul-commentaire-peut-etre-note-interne-soutien",
                    "Seul un commentaire peut être une note interne du soutien.");
        }
    }

    /** Un fait public, sans texte ni priorité. */
    static EvenementDuBillet simple(UUID identifiant, NatureDeLEvenement nature, String auteur, Instant survenuA) {
        return new EvenementDuBillet(identifiant, nature, auteur, survenuA, "", false, Optional.empty());
    }

    /** Un fait public qui porte un texte. */
    static EvenementDuBillet ecrit(UUID identifiant, NatureDeLEvenement nature, String auteur, Instant survenuA,
                                   String texte) {
        return new EvenementDuBillet(identifiant, nature, auteur, survenuA, texte, false, Optional.empty());
    }
}
