package ca.vinaitsolution.telesoin.domain.chronologie;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Une pièce jointe telle que l'export du dossier la porte (critères 3.7 et 3.8, ADR-0130) : ce qui la décrit et la
 * prouve — catégorie, titre, fichier, empreinte SHA-256 du contenu en clair, dépôt, verdict de l'antivirus — et son
 * retrait, s'il y a lieu.
 *
 * <p>Un type propre à l'export, non la pièce du module des pièces jointes : la chronologie ne dépend d'aucun autre
 * module (ADR-0042); la source des pièces la traduit.
 *
 * <p><strong>Une pièce retirée est décrite, jamais livrée</strong>. Un retrait dit qu'elle n'appartient plus au
 * dossier — souvent parce qu'elle était celle d'un autre usager : son contenu dans l'archive de celui-ci serait une
 * fuite. Sa description et le motif du retrait restent, comme le dossier garde la trace de tout ce qui l'a touché.
 */
public record PieceDuDossier(UUID identifiant, Description description, Fichier fichier, Depot depot,
                             Optional<Retrait> retrait) {

    private static final Pattern SHA_256 = Pattern.compile("[0-9a-f]{64}");

    /** La catégorie de l'établissement (libellé) et le titre donné au dépôt. */
    public record Description(String categorie, String titre) {

        public Description {
            if (vide(categorie) || vide(titre)) {
                throw new RegleMetierViolee("refus.domaine.chronologie.piece-decrite",
                        "Une pièce jointe exportée porte sa catégorie et son titre.");
            }
        }
    }

    /** Le fichier reçu : nom d'origine, type du contenu, taille et empreinte SHA-256 du contenu en clair. */
    public record Fichier(String nom, String typeDuContenu, long taille, String empreinte) {

        public Fichier {
            if (vide(nom) || nom.contains("/") || nom.contains("\\") || vide(typeDuContenu) || taille <= 0
                    || empreinte == null || !SHA_256.matcher(empreinte).matches()) {
                throw new RegleMetierViolee("refus.domaine.chronologie.piece-fichier",
                        "Une pièce jointe exportée porte un nom de fichier simple, son type, sa taille et "
                                + "l'empreinte SHA-256 de son contenu.");
            }
        }
    }

    /** Qui l'a déposée, quand, et le verdict de l'antivirus à sa réception ({@code SAIN} ou {@code NON_ANALYSE}). */
    public record Depot(String par, Instant le, String analyse) {

        public Depot {
            if (vide(par) || le == null || vide(analyse)) {
                throw new RegleMetierViolee("refus.domaine.chronologie.piece-depot",
                        "Une pièce jointe exportée nomme qui l'a déposée, quand, et le verdict de l'antivirus.");
            }
        }
    }

    /** Qui l'a retirée du dossier, quand et pourquoi. */
    public record Retrait(String par, Instant le, String motif) {

        public Retrait {
            if (vide(par) || le == null || vide(motif)) {
                throw new RegleMetierViolee("refus.domaine.chronologie.piece-retrait",
                        "Le retrait d'une pièce jointe exportée nomme qui l'a fait, quand et pourquoi.");
            }
        }
    }

    public PieceDuDossier {
        if (identifiant == null || description == null || fichier == null || depot == null) {
            throw new RegleMetierViolee("refus.domaine.chronologie.piece-complete",
                    "Une pièce jointe exportée porte son identifiant, sa description, son fichier et son dépôt.");
        }
        retrait = retrait == null ? Optional.empty() : retrait;
    }

    public boolean estRetiree() {
        return retrait.isPresent();
    }

    /** Vrai si l'archive en porte le contenu : toute pièce qui n'a pas été retirée du dossier. */
    public boolean contenuExporte() {
        return !estRetiree();
    }

    /**
     * Le chemin du contenu dans l'archive du dossier : {@code pieces-jointes/<identifiant>-<nom d'origine>}.
     * L'identifiant en tête rend le chemin unique, deux pièces pouvant porter le même nom.
     */
    public String cheminDansLArchive() {
        return "pieces-jointes/" + identifiant + "-" + fichier.nom();
    }

    private static boolean vide(String texte) {
        return texte == null || texte.isBlank();
    }
}
