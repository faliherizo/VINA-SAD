package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/**
 * Ce qu'une épuration propose de détruire, et sur quel fondement.
 *
 * <p>Le dossier d'un usager nomme l'usager et le jour où il est devenu échu. Le journal n'en nomme
 * aucun : son échéance est le seuil — les entrées antérieures à ce jour s'épurent — et son volume le
 * nombre d'entrées visées. Les pièces jointes d'une catégorie (ADR-0091) nomment l'usager et la catégorie
 * documentaire : leur échéance est aussi un seuil — les pièces déposées avant ce jour s'effacent — et leur
 * volume le nombre de pièces visées; le reste du dossier n'est pas touché.
 *
 * <p>Le dossier d'un usager peut être <strong>archivé</strong> plutôt que détruit (ADR-0092) : l'élément le dit
 * par {@link #aLEcheance()}, et seule une approbation d'un élément « détruire » ouvre la destruction.
 *
 * @param categorieDePiece catégorie de pièce jointe visée, pour les pièces jointes seulement
 * @param fondement        les règles du calendrier appliquées, version comprise, telles qu'au rapport
 * @param aLEcheance       détruire, ou archiver le dossier de l'usager
 */
public record ElementDEpuration(ObjetConserve objet, Optional<UUID> usager, LocalDate echeance, long volume,
                                String fondement, Optional<IdentifiantValeur> categorieDePiece,
                                ActionALEcheance aLEcheance) {

    public ElementDEpuration {
        if (objet == null || usager == null || echeance == null || fondement == null || fondement.isBlank()
                || categorieDePiece == null || aLEcheance == null) {
            throw new RegleMetierViolee("refus.domaine.conservation.element-epuration-dit-vise-echeance-fondement",
                    "Un élément d'épuration dit ce qu'il vise, son échéance et son fondement.");
        }
        if (aLEcheance == ActionALEcheance.ARCHIVER && objet != ObjetConserve.DOSSIER_DE_L_USAGER) {
            throw new RegleMetierViolee("refus.domaine.conservation.seul-dossier-usager-archive-adr-0092",
                    "Seul le dossier d'un usager s'archive (ADR-0092).");
        }
        if ((objet == ObjetConserve.JOURNAL_D_UTILISATION) == usager.isPresent()) {
            throw new RegleMetierViolee("refus.domaine.conservation.dossier-usager-pieces-jointes-nomment-leur-usager",
                    "Le dossier d'un usager et ses pièces jointes nomment leur usager; le journal "
                    + "n'en nomme aucun.");
        }
        if ((objet == ObjetConserve.PIECES_JOINTES) != categorieDePiece.isPresent()) {
            throw new RegleMetierViolee("refus.domaine.conservation.seules-pieces-jointes-nomment-leur-categorie-documentaire",
                    "Seules les pièces jointes nomment leur catégorie documentaire.");
        }
        if (volume < 0) {
            throw new RegleMetierViolee("refus.domaine.conservation.volume-element-epuration-jamais-negatif",
                    "Le volume d'un élément d'épuration n'est jamais négatif.");
        }
    }

    /** Un élément à détruire. */
    public ElementDEpuration(ObjetConserve objet, Optional<UUID> usager, LocalDate echeance, long volume,
                             String fondement, Optional<IdentifiantValeur> categorieDePiece) {
        this(objet, usager, echeance, volume, fondement, categorieDePiece, ActionALEcheance.DETRUIRE);
    }

    /** Un élément à détruire sans catégorie de pièce jointe : le dossier ou le journal. */
    public ElementDEpuration(ObjetConserve objet, Optional<UUID> usager, LocalDate echeance, long volume,
                             String fondement) {
        this(objet, usager, echeance, volume, fondement, Optional.empty());
    }

    public static ElementDEpuration dossier(UUID usager, LocalDate echeance, String fondement) {
        return new ElementDEpuration(ObjetConserve.DOSSIER_DE_L_USAGER, Optional.of(usager), echeance, 1, fondement);
    }

    /** Le dossier de cet usager, à archiver plutôt qu'à détruire (ADR-0092). */
    public static ElementDEpuration archivage(UUID usager, LocalDate echeance, String fondement) {
        return new ElementDEpuration(ObjetConserve.DOSSIER_DE_L_USAGER, Optional.of(usager), echeance, 1, fondement,
                Optional.empty(), ActionALEcheance.ARCHIVER);
    }

    /** Vrai si l'élément vise le dossier de cet usager, pour en faire ceci à l'échéance. */
    public boolean viseLeDossier(UUID vise, ActionALEcheance action) {
        return objet == ObjetConserve.DOSSIER_DE_L_USAGER && aLEcheance == action
                && usager.filter(vise::equals).isPresent();
    }

    public static ElementDEpuration journal(LocalDate seuil, long entrees, String fondement) {
        return new ElementDEpuration(ObjetConserve.JOURNAL_D_UTILISATION, Optional.empty(), seuil, entrees, fondement);
    }

    /** Les pièces de cette catégorie au dossier de cet usager, déposées avant le seuil. */
    public static ElementDEpuration pieces(UUID usager, IdentifiantValeur categorie, LocalDate seuil, long pieces,
                                           String fondement) {
        return new ElementDEpuration(ObjetConserve.PIECES_JOINTES, Optional.ofNullable(usager), seuil, pieces,
                fondement, Optional.ofNullable(categorie));
    }

    /** Vrai si l'élément vise les pièces de cette catégorie au dossier de cet usager. */
    public boolean viseLesPieces(UUID vise, IdentifiantValeur categorie) {
        return objet == ObjetConserve.PIECES_JOINTES && usager.filter(vise::equals).isPresent()
                && categorieDePiece.filter(categorie::equals).isPresent();
    }
}
