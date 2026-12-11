package ca.vinaitsolution.telesoin.domain.intervention;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Brouillon d'une note d'intervention (critère 4.5 du Devis, ADR-0057) : la note se rédige
 * progressivement, s'enregistre au serveur au fil de la frappe, se reprend plus tard, puis s'inscrit au
 * dossier par un geste explicite — ou se supprime.
 *
 * <p>Le brouillon n'est <strong>pas une note</strong>. Il n'entre pas au dossier, n'est soumis à aucune
 * obligation (type, texte et durée peuvent manquer) et n'est lu que par son auteur : une note inachevée
 * n'est ni signée ni inscrite, et la laisser lire comme telle ferait prendre une hypothèse de travail pour
 * un fait clinique. L'inscription produit la note, en ajout seul comme toute note (AD-24) : à partir de là,
 * plus rien ne la modifie.
 *
 * <p>Une fois clos — inscrit ou supprimé —, le brouillon ne garde plus son texte : inscrit, ce texte vit
 * dans la note; supprimé, il n'avait pas à rester. Seule demeure la trace de ce qui est arrivé, et quand.
 *
 * <p>L'instant de réalisation, faute d'être saisi, est celui où le brouillon a été ouvert : on commence à
 * rédiger pendant ou après l'intervention, jamais avant. Une note inscrite longtemps après se signale donc
 * tardive, comme elle doit l'être (critère 4.6).
 */
public final class BrouillonDeNote {

    /** Les bornes de la note qu'il deviendra. */
    public static final int TEXTE_MAXIMAL = 4_000;
    public static final int DUREE_MAXIMALE_MINUTES = 480;

    private final UUID identifiant;
    private final IdentifiantEtablissement etablissement;
    private final IdentifiantUsager usager;
    private final String auteur;
    private final GabaritUtilise gabarit;
    private final Instant ouvertA;
    private Instant modifieA;
    private Contenu contenu;
    private StatutDeBrouillon statut;
    private UUID note;
    private Instant closA;

    /**
     * Ce que la rédaction a produit jusqu'ici; tout peut manquer.
     *
     * @param type      valeur du référentiel des types d'intervention, vérifiée à l'inscription
     * @param texte     le texte en cours, jamais {@code null} (vide s'il n'y a rien)
     * @param realiseeA l'instant de l'intervention, s'il a été précisé
     * @param service   valeur du référentiel des services offerts, facultative, vérifiée à l'inscription
     *                  (critère 3.6)
     */
    public record Contenu(IdentifiantValeur type, String texte, Integer dureeMinutes, Instant realiseeA,
                          IdentifiantValeur service) {

        public static final Contenu VIDE = new Contenu(null, "", null, null, null);

        /** Un contenu sans service. */
        public Contenu(IdentifiantValeur type, String texte, Integer dureeMinutes, Instant realiseeA) {
            this(type, texte, dureeMinutes, realiseeA, null);
        }

        public Contenu {
            texte = texte == null ? "" : texte;
            if (texte.length() > TEXTE_MAXIMAL) {
                throw new RegleMetierViolee("refus.domaine.intervention.note-tient-caracteres",
                        "Une note tient en {{texteMaximal}} caractères.",
                        ParametreDeRefus.texte("texteMaximal", String.valueOf(TEXTE_MAXIMAL)));
            }
            if (dureeMinutes != null && (dureeMinutes < 1 || dureeMinutes > DUREE_MAXIMALE_MINUTES)) {
                throw new RegleMetierViolee("refus.domaine.intervention.duree-intervention-va-1-minutes",
                        "La durée d'une intervention va de 1 à {{dureeMaximaleMinutes}} minutes.",
                        ParametreDeRefus.texte("dureeMaximaleMinutes", String.valueOf(DUREE_MAXIMALE_MINUTES)));
            }
        }

        /** Ce qui manque encore pour que la note s'inscrive — vide si rien. */
        public List<String> manques() {
            List<String> manques = new ArrayList<>();
            if (type == null) {
                manques.add("le type de note");
            }
            if (texte.isBlank()) {
                manques.add("le texte");
            }
            if (dureeMinutes == null) {
                manques.add("la durée");
            }
            return List.copyOf(manques);
        }
    }

    /** Tout l'état d'un brouillon, tel que la persistance le conserve. */
    public record Etat(UUID identifiant, IdentifiantEtablissement etablissement, IdentifiantUsager usager,
                       String auteur, GabaritUtilise gabarit, Instant ouvertA, Instant modifieA, Contenu contenu,
                       StatutDeBrouillon statut, UUID note, Instant closA) {
    }

    /** Ce que l'ouverture d'un brouillon demande; le gabarit d'origine, s'il y en a un, est la version exacte. */
    public record Ouverture(UUID identifiant, IdentifiantEtablissement etablissement, IdentifiantUsager usager,
                            String auteur, GabaritUtilise gabarit, Instant maintenant) {
    }

    private BrouillonDeNote(Etat etat) {
        if (etat.identifiant() == null || etat.etablissement() == null || etat.usager() == null) {
            throw new RegleMetierViolee("refus.domaine.intervention.brouillon-porte-son-identifiant-son",
                    "Un brouillon porte son identifiant, son établissement et son usager.");
        }
        if (etat.auteur() == null || etat.auteur().isBlank()) {
            throw new RegleMetierViolee("refus.domaine.intervention.brouillon-toujours-imputable-son-auteur",
                    "Un brouillon est toujours imputable à son auteur.");
        }
        this.identifiant = etat.identifiant();
        this.etablissement = etat.etablissement();
        this.usager = etat.usager();
        this.auteur = etat.auteur();
        this.gabarit = etat.gabarit();
        this.ouvertA = Objects.requireNonNull(etat.ouvertA(), "ouvertA");
        this.modifieA = etat.modifieA() == null ? etat.ouvertA() : etat.modifieA();
        this.contenu = etat.contenu() == null ? Contenu.VIDE : etat.contenu();
        this.statut = etat.statut() == null ? StatutDeBrouillon.EN_COURS : etat.statut();
        this.note = etat.note();
        this.closA = etat.closA();
    }

    /** Ouvre un brouillon, vide ou amorcé par le texte d'un gabarit. */
    public static BrouillonDeNote ouvrir(Ouverture ouverture, Contenu amorce) {
        return new BrouillonDeNote(new Etat(ouverture.identifiant(), ouverture.etablissement(), ouverture.usager(),
                ouverture.auteur(), ouverture.gabarit(), ouverture.maintenant(), ouverture.maintenant(), amorce,
                StatutDeBrouillon.EN_COURS, null, null));
    }

    /** Reconstitution depuis la persistance — réservée aux adaptateurs. */
    public static BrouillonDeNote reconstituer(Etat etat) {
        return new BrouillonDeNote(etat);
    }

    /** Enregistre l'état courant — sauvegarde automatique comprise —, sans rien exiger d'autre que les bornes. */
    public void enregistrer(String qui, Contenu nouveau, Instant maintenant) {
        exigerModifiablePar(qui);
        this.contenu = nouveau == null ? Contenu.VIDE : nouveau;
        this.modifieA = maintenant;
    }

    /**
     * Le contenu à inscrire, complet : type, texte et durée. Refuse en nommant ce qui manque, sans rien
     * changer au brouillon — l'intervenante complète, puis réessaie.
     */
    public Contenu aInscrire(String qui) {
        exigerModifiablePar(qui);
        List<String> manques = contenu.manques();
        if (!manques.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.intervention.inscrire-note-manque",
                    "Pour inscrire la note, il manque : {{manques}}.",
                    ParametreDeRefus.texte("manques", String.valueOf(String.join(", ", manques))));
        }
        return contenu;
    }

    /** L'instant de réalisation retenu : celui précisé, sinon l'ouverture du brouillon. */
    public Instant realisation() {
        return contenu.realiseeA() == null ? ouvertA : contenu.realiseeA();
    }

    /** Ferme le brouillon sur la note qu'il est devenu : la note porte désormais le texte. */
    public void marquerInscrit(String qui, NoteIntervention inscrite, Instant maintenant) {
        exigerModifiablePar(qui);
        if (!inscrite.usager().equals(usager) || !inscrite.auteur().equals(auteur)) {
            throw new RegleMetierViolee("refus.domaine.intervention.brouillon-inscrit-note-son-usager-sous-nom-son",
                    "Un brouillon s'inscrit en note de son usager, sous le nom de son auteur.");
        }
        fermer(StatutDeBrouillon.INSCRIT, maintenant);
        this.note = inscrite.identifiant();
    }

    /** Supprime le brouillon : rien n'entre au dossier, et son texte est effacé. */
    public void supprimer(String qui, Instant maintenant) {
        exigerModifiablePar(qui);
        fermer(StatutDeBrouillon.SUPPRIME, maintenant);
    }

    private void fermer(StatutDeBrouillon nouveau, Instant maintenant) {
        this.statut = nouveau;
        this.contenu = Contenu.VIDE;
        this.closA = maintenant;
        this.modifieA = maintenant;
    }

    private void exigerModifiablePar(String qui) {
        if (!appartientA(qui)) {
            throw new AccesRefuse("refus.domaine.intervention.brouillon-note-repris-personne-ouvert",
                    "Un brouillon de note n'est repris que par la personne qui l'a ouvert.");
        }
        if (statut != StatutDeBrouillon.EN_COURS) {
            throw statut == StatutDeBrouillon.INSCRIT
                    ? new RegleMetierViolee("refus.domaine.intervention.brouillon-deja-inscrit-en-note",
                    "Ce brouillon est déjà inscrit en note : il ne se modifie plus.")
                    : new RegleMetierViolee("refus.domaine.intervention.brouillon-supprime",
                    "Ce brouillon a été supprimé : il ne se reprend plus.");
        }
    }

    public boolean appartientA(String qui) {
        return auteur.equals(qui);
    }

    public boolean estEnCours() {
        return statut == StatutDeBrouillon.EN_COURS;
    }

    public UUID identifiant() {
        return identifiant;
    }

    public IdentifiantEtablissement etablissement() {
        return etablissement;
    }

    public IdentifiantUsager usager() {
        return usager;
    }

    public String auteur() {
        return auteur;
    }

    public Optional<GabaritUtilise> gabarit() {
        return Optional.ofNullable(gabarit);
    }

    public Instant ouvertA() {
        return ouvertA;
    }

    public Instant modifieA() {
        return modifieA;
    }

    public Contenu contenu() {
        return contenu;
    }

    public StatutDeBrouillon statut() {
        return statut;
    }

    public Optional<UUID> note() {
        return Optional.ofNullable(note);
    }

    public Optional<Instant> closA() {
        return Optional.ofNullable(closA);
    }
}
