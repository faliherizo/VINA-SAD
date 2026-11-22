package ca.vinaitsolution.telesoin.domain.piecejointe;

import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.SemenceDeValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.TypeDeReferentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.util.EnumSet;
import java.util.Set;

/**
 * Une catégorie de pièce jointe, administrée par l'établissement dans le référentiel {@link #REFERENTIEL} (critère
 * 3.7, ADR-0061) : les familles de formats qu'elle accepte et la taille maximale d'un fichier. Le code ne lit jamais
 * le code de la valeur (ADR-0004), seulement ses attributs.
 */
public record CategorieDePieceJointe(IdentifiantValeur id, String libelle, boolean estActive,
                                     Set<FormatDeFichier.Famille> familles, long tailleMaximale) {

    public static final String REFERENTIEL = "categorie-de-piece-jointe";
    /** Attribut « choix » : DOCUMENTS, PHOTOS, MEDIAS ou TOUS. */
    public static final String ATTRIBUT_FORMATS = "formats";
    /** Attribut « entier » : taille maximale d'un fichier, en mégaoctets. */
    public static final String ATTRIBUT_TAILLE = "tailleMaximaleMo";
    public static final String TOUS = "TOUS";
    public static final long TAILLE_PAR_DEFAUT_MO = 8;
    /**
     * Sous le plafond des téléversements de la plateforme (9 Mo, nginx compris) : relever celui-ci pour de longues
     * vidéos est une décision d'exploitation (ADR-0061), non un réglage de catégorie.
     */
    public static final long TAILLE_PLAFOND_MO = 8;
    private static final long MEGAOCTET = 1024L * 1024L;

    public CategorieDePieceJointe {
        familles = familles == null || familles.isEmpty() ? EnumSet.allOf(FormatDeFichier.Famille.class)
                : EnumSet.copyOf(familles);
    }

    /** Les choix de l'attribut {@link #ATTRIBUT_FORMATS}, défaut en tête. */
    public static String[] choixDeFormats() {
        return new String[] {TOUS, FormatDeFichier.Famille.DOCUMENTS.name(), FormatDeFichier.Famille.PHOTOS.name(),
                FormatDeFichier.Famille.MEDIAS.name()};
    }

    /**
     * Le référentiel et ses semences génériques, à valider avec l'organisme : les attributs que le code lit, et des
     * catégories courantes en soutien à domicile. Une seule déclaration, pour la production comme pour les essais.
     */
    public static TypeDeReferentiel declaration() {
        return TypeDeReferentiel.declarer(REFERENTIEL, "dossier-sante")
                .attribut(ChampDeConfiguration.choix(ATTRIBUT_FORMATS, TOUS, choixDeFormats()))
                .attribut(ChampDeConfiguration.entier(ATTRIBUT_TAILLE, 1, TAILLE_PLAFOND_MO, TAILLE_PAR_DEFAUT_MO))
                .valeurs(SemenceDeValeur.de("DOCUMENT_CLINIQUE", "Document clinique").enAnglais("Clinical document")
                                .avec(ATTRIBUT_FORMATS, FormatDeFichier.Famille.DOCUMENTS.name()),
                        SemenceDeValeur.de("PHOTO_CLINIQUE", "Photo clinique (plaie, lésion)")
                                .enAnglais("Clinical photo (wound, lesion)")
                                .avec(ATTRIBUT_FORMATS, FormatDeFichier.Famille.PHOTOS.name()),
                        SemenceDeValeur.de("FORMULAIRE_SIGNE", "Formulaire signé").enAnglais("Signed form")
                                .avec(ATTRIBUT_FORMATS, TOUS),
                        SemenceDeValeur.de("ENREGISTREMENT", "Enregistrement audio ou vidéo")
                                .enAnglais("Audio or video recording")
                                .avec(ATTRIBUT_FORMATS, FormatDeFichier.Famille.MEDIAS.name())
                                .avec(ATTRIBUT_TAILLE, String.valueOf(TAILLE_PLAFOND_MO)));
    }

    /** Lecture d'une valeur du référentiel {@link #REFERENTIEL}, libellé français. */
    public static CategorieDePieceJointe depuis(ValeurDeReferentiel valeur) {
        Set<FormatDeFichier.Famille> familles = valeur.attribut(ATTRIBUT_FORMATS).filter(choix -> !TOUS.equals(choix))
                .map(choix -> (Set<FormatDeFichier.Famille>) EnumSet.of(FormatDeFichier.Famille.valueOf(choix)))
                .orElse(EnumSet.allOf(FormatDeFichier.Famille.class));
        long megaoctets = valeur.attribut(ATTRIBUT_TAILLE).map(Long::parseLong).orElse(TAILLE_PAR_DEFAUT_MO);
        return new CategorieDePieceJointe(valeur.id(), valeur.libelles().francais(), valeur.active(), familles,
                Math.min(megaoctets, TAILLE_PLAFOND_MO) * MEGAOCTET);
    }

    /** Vrai si la catégorie accepte ce format. */
    public boolean accepte(FormatDeFichier format) {
        return familles.contains(format.famille());
    }
}
