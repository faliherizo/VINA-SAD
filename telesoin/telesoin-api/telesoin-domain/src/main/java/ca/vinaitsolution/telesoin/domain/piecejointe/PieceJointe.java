package ca.vinaitsolution.telesoin.domain.piecejointe;

import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Un document, une photo ou un autre média joint au dossier d'un usager (critère 3.7, ADR-0061). Son contenu,
 * chiffré par la clé de l'établissement, vit à l'entrepôt de documents; ici, ce qui le décrit et le prouve : sa
 * catégorie, son format reconnu, sa taille, son empreinte SHA-256, qui l'a déposé, quand, et ce qu'en a dit
 * l'analyse antivirus à la réception (ADR-0094) — une menace n'entre jamais au dossier.
 *
 * <p>Une pièce ne se modifie pas : elle se retire, avec un motif, et reste conservée comme le dossier — jusqu'à sa
 * destruction avec lui.
 */
public record PieceJointe(UUID identifiant, IdentifiantEtablissement etablissement, IdentifiantUsager usager,
                          Description description, Fichier fichier, Depot depot, Optional<Retrait> retrait) {

    static final int TITRE_MAXIMAL = 200;
    static final int NOM_MAXIMAL = 255;

    /** La catégorie et le titre en clair. */
    public record Description(IdentifiantValeur categorie, String titre) {

        public Description {
            Objects.requireNonNull(categorie, "categorie");
            titre = texte(titre, "Le titre", TITRE_MAXIMAL);
        }
    }

    /** Le fichier tel qu'il a été reçu : nom d'origine, format reconnu, taille et empreinte du contenu en clair. */
    public record Fichier(String nom, FormatDeFichier format, long taille, String empreinte) {

        public Fichier {
            nom = texte(nom, "Le nom du fichier", NOM_MAXIMAL).replaceAll("[\\\\/\\p{Cntrl}]", "_");
            Objects.requireNonNull(format, "format");
            if (taille <= 0) {
                throw new RegleMetierViolee("refus.domaine.piecejointe.fichier-vide", "Le fichier est vide.");
            }
            if (empreinte == null || !empreinte.matches("[0-9a-f]{64}")) {
                throw new RegleMetierViolee("refus.domaine.piecejointe.piece-jointe-porte-empreinte-sha-256-contenu",
                        "Une pièce jointe porte l'empreinte SHA-256 de son contenu.");
            }
        }
    }

    /** Qui a déposé la pièce, quand, et le verdict de l'analyse antivirus faite à sa réception (ADR-0094). */
    public record Depot(String par, Instant le, Analyse analyse) {

        public Depot {
            if (par == null || par.isBlank() || le == null) {
                throw new RegleMetierViolee("refus.domaine.piecejointe.piece-jointe-nomme-qui-deposee-quand",
                        "Une pièce jointe nomme qui l'a déposée, et quand.");
            }
            Objects.requireNonNull(analyse, "analyse");
        }
    }

    /** Qui a retiré la pièce du dossier, quand et pourquoi. */
    public record Retrait(String par, Instant le, String motif) {

        public Retrait {
            if (par == null || par.isBlank() || le == null) {
                throw new RegleMetierViolee("refus.domaine.piecejointe.retrait-nomme-qui-fait-quand",
                        "Un retrait nomme qui l'a fait, et quand.");
            }
            motif = texte(motif, "Le motif du retrait", 500);
        }
    }

    public PieceJointe {
        if (identifiant == null || etablissement == null || usager == null) {
            throw new RegleMetierViolee("refus.domaine.piecejointe.piece-jointe-nomme-etablissement-usager",
                    "Une pièce jointe nomme son établissement et son usager.");
        }
        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(fichier, "fichier");
        Objects.requireNonNull(depot, "depot");
        retrait = retrait == null ? Optional.empty() : retrait;
    }

    /**
     * Dépose une pièce : le format reconnu doit être accepté par la catégorie, active, et la taille ne pas dépasser
     * la sienne. Une menace détectée par l'antivirus n'entre jamais au dossier.
     */
    public static PieceJointe deposer(UUID identifiant, IdentifiantEtablissement etablissement,
                                      IdentifiantUsager usager, CategorieDePieceJointe categorie, String titre,
                                      Fichier fichier, Depot depot) {
        if (depot.analyse().estUneMenace()) {
            throw new RegleMetierViolee("refus.domaine.piecejointe.analyse-antivirus-detecte-menace-fichier-entre-dossier",
                    "L'analyse antivirus a détecté une menace : ce fichier n'entre pas au dossier.");
        }
        if (!categorie.estActive()) {
            throw new RegleMetierViolee("refus.domaine.piecejointe.plus-categorie-active",
                    "« {{categorie}} » n'est plus une catégorie active.",
                    ParametreDeRefus.texte("categorie", String.valueOf(categorie.libelle())));
        }
        if (!categorie.accepte(fichier.format())) {
            throw new RegleMetierViolee("refus.domaine.piecejointe.accepte-format-fichier",
                    "« {{categorie}} » n'accepte pas ce format de fichier ({{fichier}}).",
                    ParametreDeRefus.texte("categorie", String.valueOf(categorie.libelle())),
                    ParametreDeRefus.texte("fichier", String.valueOf(fichier.format().typeDuContenu())));
        }
        if (fichier.taille() > categorie.tailleMaximale()) {
            throw new RegleMetierViolee("refus.domaine.piecejointe.fichier-depasse-taille-permise-mo",
                    "Le fichier dépasse la taille permise pour « {{categorie}} » ({{categorie2}} Mo).",
                    ParametreDeRefus.texte("categorie", String.valueOf(categorie.libelle())),
                    ParametreDeRefus.texte("categorie2", String.valueOf(categorie.tailleMaximale() / (1024 * 1024))));
        }
        return new PieceJointe(identifiant, etablissement, usager, new Description(categorie.id(), titre), fichier,
                depot, Optional.empty());
    }

    /** La même pièce, retirée du dossier avec ce motif; une pièce ne se retire qu'une fois. */
    public PieceJointe retirer(Retrait leRetrait) {
        if (retrait.isPresent()) {
            throw new RegleMetierViolee("refus.domaine.piecejointe.piece-jointe-deja-ete-retiree-dossier",
                    "Cette pièce jointe a déjà été retirée du dossier.");
        }
        return new PieceJointe(identifiant, etablissement, usager, description, fichier, depot,
                Optional.of(leRetrait));
    }

    public boolean estRetiree() {
        return retrait.isPresent();
    }

    private static String texte(String valeur, String nom, int maximum) {
        if (valeur == null || valeur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.piecejointe.obligatoire",
                    "{{nom}} est obligatoire.",
                    ParametreDeRefus.texte("nom", String.valueOf(nom)));
        }
        String nettoye = valeur.strip();
        if (nettoye.length() > maximum) {
            throw new RegleMetierViolee("refus.domaine.piecejointe.depasse-caracteres",
                    "{{nom}} dépasse {{maximum}} caractères.",
                    ParametreDeRefus.texte("nom", String.valueOf(nom)),
                    ParametreDeRefus.texte("maximum", String.valueOf(maximum)));
        }
        return nettoye;
    }
}
