package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Une pièce qu'un partenaire dépose depuis son portail, sur un mandat en cours (critère 8.4, ADR-0089). Elle arrive
 * <strong>en quarantaine</strong> et n'entre jamais seule au dossier : l'équipe qui suit le mandat la télécharge,
 * puis l'accepte — elle est alors versée au dossier comme une pièce jointe (ADR-0061) — ou la refuse avec un motif,
 * une seule fois. Rien n'en est réécrit.
 *
 * <p>Le fichier est contrôlé à la réception : taille bornée, formats admis en liste blanche, reconnus à leurs premiers
 * octets et conformes au type déclaré (le type déclaré ne suffit pas), nom assaini, empreinte SHA-256.
 */
public record PieceDeposeeParLePartenaire(UUID identifiant, IdentifiantEtablissement etablissement, UUID mandat,
                                          UUID partenaire, IdentifiantUsager usager, Fichier fichier,
                                          Analyse analyse, Trace depot, Optional<Decision> decision) {

    /** Le plafond des pièces jointes du dossier (8 Mo), sous celui des téléversements de la plateforme. */
    public static final long TAILLE_MAXIMALE = 8L * 1024L * 1024L;
    static final int TITRE_MAXIMAL = 200;
    static final int NOM_MAXIMAL = 255;
    static final int TEXTE_MAXIMAL = 500;
    /** Celui des pièces jointes du dossier (ADR-0061). */
    static final String ALGORITHME = "SHA-256";

    /** Le fichier reçu : titre, nom assaini, format reconnu, taille et empreinte du contenu. */
    public record Fichier(String titre, String nom, FormatDePieceDeposee format, long taille, String empreinte) {

        public Fichier {
            titre = Coordonnees.nettoyer(titre, TITRE_MAXIMAL, "Le titre de la pièce");
            nom = assainir(nom);
            if (titre == null || format == null) {
                throw new RegleMetierViolee("refus.domaine.partenaire.piece-deposee-porte-titre-format-reconnu",
                        "Une pièce déposée porte un titre et un format reconnu.");
            }
            if (taille <= 0 || taille > TAILLE_MAXIMALE) {
                throw new RegleMetierViolee("refus.domaine.partenaire.fichier-depose-vide-depasse-8-mo",
                        "Un fichier déposé n'est pas vide et ne dépasse pas 8 Mo.");
            }
            if (empreinte == null || !empreinte.matches("[0-9a-f]{64}")) {
                throw new RegleMetierViolee("refus.domaine.partenaire.piece-deposee-porte-empreinte-sha-256-son",
                        "Une pièce déposée porte l'empreinte SHA-256 de son contenu.");
            }
        }

        /**
         * Le fichier tel que le partenaire l'envoie : le contenu décide du format, et le type déclaré doit lui
         * correspondre.
         */
        public static Fichier recu(String titre, String nomDeclare, String typeDeclare, byte[] contenu) {
            if (contenu == null || contenu.length == 0 || contenu.length > TAILLE_MAXIMALE) {
                throw new RegleMetierViolee("refus.domaine.partenaire.fichier-depose-vide-depasse-8-mo",
                        "Un fichier déposé n'est pas vide et ne dépasse pas 8 Mo.");
            }
            FormatDePieceDeposee format = FormatDePieceDeposee.reconnaitre(contenu).orElseThrow(() ->
                    new RegleMetierViolee("refus.domaine.partenaire.seuls-fichiers-pdf-jpeg-png-deposent-contenu",
                            "Seuls les fichiers PDF, JPEG et PNG se déposent : le contenu reçu n'en est "
                            + "pas un."));
            String declare = typeDeclare == null ? "" : typeDeclare.split(";")[0].strip().toLowerCase(Locale.ROOT);
            if (!format.typeDuContenu().equals(declare)) {
                throw new RegleMetierViolee("refus.domaine.partenaire.contenu-fichier-correspond-type-declare",
                        "Le contenu du fichier ({{format}}) ne correspond pas au type déclaré.",
                        ParametreDeRefus.texte("format", String.valueOf(format.typeDuContenu())));
            }
            return new Fichier(titre, nomDeclare, format, contenu.length,
                    PieceDeposeeParLePartenaire.empreinte(ALGORITHME, contenu));
        }

        /**
         * Le seul dernier segment du nom, sans chemin, sans caractère de contrôle ni de commande, sans point en tête;
         * tronqué par le début pour garder l'extension.
         */
        static String assainir(String nom) {
            String dernier = nom == null ? "" : nom.replace('\\', '/');
            String propre = dernier.substring(dernier.lastIndexOf('/') + 1)
                    .replaceAll("[^\\p{L}\\p{N} ._()-]", "_").strip().replaceFirst("^\\.+", "");
            if (propre.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.partenaire.nom-fichier-obligatoire",
                        "Le nom du fichier est obligatoire.");
            }
            return propre.length() > NOM_MAXIMAL ? propre.substring(propre.length() - NOM_MAXIMAL) : propre;
        }
    }

    /** Qui a déposé, et quand. */
    public record Trace(String par, Instant le) {

        public Trace {
            if (par == null || par.isBlank() || le == null) {
                throw new RegleMetierViolee("refus.domaine.partenaire.piece-deposee-nomme-deposee-quand",
                        "Une pièce déposée nomme qui l'a déposée, et quand.");
            }
        }
    }

    /**
     * La décision de l'équipe : acceptée — versée au dossier sous {@code piece}, dans {@code categorie} — ou refusée
     * avec un motif; qui et quand.
     */
    public record Decision(boolean acceptee, String motif, UUID categorie, UUID piece, String par, Instant le) {

        public Decision {
            motif = Coordonnees.nettoyer(motif, TEXTE_MAXIMAL, "Le motif");
            if (par == null || par.isBlank() || le == null) {
                throw new RegleMetierViolee("refus.domaine.partenaire.decision-piece-deposee-imputable-datee",
                        "Une décision sur une pièce déposée est imputable et datée.");
            }
            if (acceptee && (categorie == null || piece == null)) {
                throw new RegleMetierViolee("refus.domaine.partenaire.accepter-piece-verse-dossier-categorie",
                        "Accepter une pièce la verse au dossier, dans une catégorie.");
            }
            if (!acceptee && motif == null) {
                throw new RegleMetierViolee("refus.domaine.partenaire.refuser-piece-deposee-exige-motif",
                        "Refuser une pièce déposée exige un motif.");
            }
        }
    }

    public PieceDeposeeParLePartenaire {
        if (identifiant == null || etablissement == null || mandat == null || partenaire == null || usager == null) {
            throw new RegleMetierViolee("refus.domaine.partenaire.piece-deposee-nomme-son-mandat-son-partenaire",
                    "Une pièce déposée nomme son mandat, son partenaire et l'usager.");
        }
        Objects.requireNonNull(fichier, "fichier");
        Objects.requireNonNull(analyse, "analyse");
        Objects.requireNonNull(depot, "depot");
        decision = decision == null ? Optional.empty() : decision;
    }

    /** Reçoit une pièce sur un mandat en cours, en quarantaine. */
    public static PieceDeposeeParLePartenaire deposer(UUID identifiant, Mandat mandat, Fichier fichier,
                                                      Analyse analyse, Trace trace) {
        mandat.exigerEnCours();
        return new PieceDeposeeParLePartenaire(identifiant, mandat.etablissement(), mandat.identifiant(),
                mandat.partenaire(), mandat.usager(), fichier, analyse, trace, Optional.empty());
    }

    /** Vrai tant que l'équipe n'a ni accepté ni refusé la pièce. */
    public boolean estEnQuarantaine() {
        return decision.isEmpty();
    }

    /**
     * Accepte la pièce, une fois : elle sera versée au dossier sous ce nouvel identifiant. Une menace détectée
     * l'interdit; une pièce non analysée s'accepte, et l'acceptation le consigne.
     */
    public PieceDeposeeParLePartenaire accepter(UUID piece, UUID categorie, String par, Instant le) {
        exigerEnQuarantaine();
        if (analyse.estUneMenace()) {
            throw new RegleMetierViolee("refus.domaine.partenaire.analyse-antivirus-detecte-menace-piece-accepte",
                    "L'analyse antivirus a détecté une menace : cette pièce ne s'accepte pas.");
        }
        return decidee(new Decision(true, null, categorie, piece, par, le));
    }

    /** Refuse la pièce, une fois, avec un motif que le partenaire lira. */
    public PieceDeposeeParLePartenaire refuser(String motif, String par, Instant le) {
        exigerEnQuarantaine();
        return decidee(new Decision(false, motif, null, null, par, le));
    }

    /** Vérifie que le contenu lu est bien celui qui a été reçu; une pièce altérée ne sort pas. */
    public void exigerIntact(byte[] contenu) {
        if (!empreinte(ALGORITHME, contenu).equals(fichier.empreinte())) {
            throw new IllegalStateException("Le contenu de la pièce déposée " + identifiant
                    + " ne correspond plus à son empreinte.");
        }
    }

    private void exigerEnQuarantaine() {
        if (!estEnQuarantaine()) {
            throw new RegleMetierViolee("refus.domaine.partenaire.piece-deposee-deja-ete-acceptee-refusee",
                    "Cette pièce déposée a déjà été acceptée ou refusée.");
        }
    }

    private PieceDeposeeParLePartenaire decidee(Decision laDecision) {
        return new PieceDeposeeParLePartenaire(identifiant, etablissement, mandat, partenaire, usager, fichier, analyse,
                depot, Optional.of(laDecision));
    }

    /**
     * Condensat hexadécimal par l'algorithme nommé; l'algorithme est un paramètre pour que le rattrapage, imposé par
     * {@code MessageDigest.getInstance}, soit atteint par un essai (comme {@code EmpreinteDuContenu}).
     */
    static String empreinte(String algorithme, byte[] contenu) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance(algorithme).digest(contenu));
        } catch (NoSuchAlgorithmException absent) {
            throw new IllegalStateException("L'algorithme « %s » devrait être disponible.".formatted(algorithme),
                    absent);
        }
    }
}
