package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Saisie progressive d'un formulaire de l'intervenant (critère 4.5 du Devis, ADR-0032) : un
 * brouillon enregistré au fil de la saisie, repris plus tard, puis finalisé en fiche.
 *
 * <p>Le brouillon n'est <strong>pas une fiche</strong> : il n'est soumis à aucune obligation, ses
 * réponses peuvent être incomplètes ou provisoirement incohérentes, et il n'entre pas au dossier.
 * Seule la finalisation le valide entièrement — au serveur — et produit la fiche, en ajout seul. Il
 * reste attaché à la version ouverte : la republier ou la retirer ensuite ne change pas ce que
 * l'intervenante est en train de remplir.
 *
 * <p>Il appartient à son auteur : une saisie en cours est un travail inachevé, que personne d'autre
 * ne reprend ni ne finalise à sa place.
 */
public final class SaisieEnCours {

    /** Borne du nombre de réponses d'un brouillon, groupes répétables compris. */
    public static final int REPONSES_MAXIMUM = 500;
    /** Borne de la longueur d'une réponse, celle de la colonne des fiches. */
    public static final int LONGUEUR_MAXIMALE = 1024;

    private final UUID identifiant;
    private final IdentifiantEtablissement etablissement;
    private final IdentifiantUsager usager;
    private final String codeFormulaire;
    private final int numeroVersion;
    private final String auteur;
    private final String contexte;
    private final Instant ouverteA;
    private Instant modifieeA;
    private Map<String, String> reponses;
    private Map<String, OrigineDuPreremplissage> origines;
    private StatutDeSaisie statut;
    private UUID fiche;
    private Instant closeA;

    /** Tout l'état d'une saisie, tel que la persistance le conserve. */
    public record Etat(UUID identifiant, IdentifiantEtablissement etablissement, IdentifiantUsager usager,
                       String codeFormulaire, int numeroVersion, String auteur, String contexte, Instant ouverteA,
                       Instant modifieeA, Map<String, String> reponses,
                       Map<String, OrigineDuPreremplissage> origines, StatutDeSaisie statut, UUID fiche,
                       Instant closeA) {
    }

    /** Ce que l'ouverture d'une saisie demande. */
    public record Ouverture(UUID identifiant, IdentifiantEtablissement etablissement, IdentifiantUsager usager,
                            String auteur, String contexte, Instant maintenant) {
    }

    private SaisieEnCours(Etat etat) {
        this.identifiant = Objects.requireNonNull(etat.identifiant());
        if (etat.etablissement() == null || etat.usager() == null) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.saisie-porte-son-etablissement-son-usager",
                    "Une saisie porte son établissement et son usager.");
        }
        if (etat.auteur() == null || etat.auteur().isBlank()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.saisie-toujours-imputable",
                    "Une saisie est toujours imputable.");
        }
        this.etablissement = etat.etablissement();
        this.usager = etat.usager();
        this.codeFormulaire = Objects.requireNonNull(etat.codeFormulaire());
        this.numeroVersion = etat.numeroVersion();
        this.auteur = etat.auteur();
        this.contexte = etat.contexte();
        this.ouverteA = Objects.requireNonNull(etat.ouverteA());
        this.modifieeA = etat.modifieeA() == null ? etat.ouverteA() : etat.modifieeA();
        this.reponses = etat.reponses() == null ? Map.of() : Map.copyOf(etat.reponses());
        this.origines = etat.origines() == null ? Map.of() : Map.copyOf(etat.origines());
        this.statut = etat.statut() == null ? StatutDeSaisie.EN_COURS : etat.statut();
        this.fiche = etat.fiche();
        this.closeA = etat.closeA();
    }

    /**
     * Ouvre une saisie sur la version en vigueur, préremplie des données lues au dossier.
     *
     * <p>Une valeur lue que la question ne recevrait pas — un texte pour un nombre — n'est pas
     * reportée : préremplir une réponse que la finalisation refuserait ferait corriger à
     * l'intervenante ce que la plateforme a écrit.
     */
    public static SaisieEnCours ouvrir(Ouverture ouverture, VersionQuestionnaire version,
                                       Map<String, OrigineDuPreremplissage> lues) {
        version.exigerDestination(Destination.INTERVENANT);
        Map<String, String> preremplies = new LinkedHashMap<>();
        Map<String, OrigineDuPreremplissage> retenues = new LinkedHashMap<>();
        (lues == null ? Map.<String, OrigineDuPreremplissage>of() : lues).forEach((code, origine) ->
                version.question(code).filter(question -> question.accepte(origine.valeurLue()))
                        .filter(question -> !origine.valeurLue().isBlank())
                        .ifPresent(question -> {
                            preremplies.put(code, origine.valeurLue());
                            retenues.put(code, origine);
                        }));
        return new SaisieEnCours(new Etat(ouverture.identifiant(), ouverture.etablissement(), ouverture.usager(),
                version.code(), version.numeroVersion(), ouverture.auteur(), ouverture.contexte(),
                ouverture.maintenant(), ouverture.maintenant(), preremplies, retenues, StatutDeSaisie.EN_COURS,
                null, null));
    }

    /** Reconstitution depuis la persistance — réservée aux adaptateurs. */
    public static SaisieEnCours reconstituer(Etat etat) {
        return new SaisieEnCours(etat);
    }

    /**
     * Enregistre l'état courant de la saisie — sans rien exiger d'autre que des clés du formulaire et
     * des longueurs bornées. Une provenance tombe dès que la réponse préremplie a été modifiée.
     */
    public void enregistrer(String qui, Map<String, String> nouvelles, VersionQuestionnaire version, Instant maintenant) {
        exigerModifiablePar(qui);
        Map<String, String> retenues = new LinkedHashMap<>();
        (nouvelles == null ? Map.<String, String>of() : nouvelles).forEach((cle, valeur) -> {
            exigerUneCleDuFormulaire(cle, version);
            if (valeur != null && !valeur.isBlank()) {
                if (valeur.length() > LONGUEUR_MAXIMALE) {
                    throw new RegleMetierViolee("refus.domaine.questionnaire.reponse-tient-caracteres",
                            "Une réponse tient en {{longueurMaximale}} caractères.",
                            ParametreDeRefus.texte("longueurMaximale", String.valueOf(LONGUEUR_MAXIMALE)));
                }
                retenues.put(cle, valeur.trim());
            }
        });
        if (retenues.size() > REPONSES_MAXIMUM) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.saisie-compte-plus-reponses",
                    "Une saisie compte au plus {{reponsesMaximum}} réponses.",
                    ParametreDeRefus.texte("reponsesMaximum", String.valueOf(REPONSES_MAXIMUM)));
        }
        Map<String, OrigineDuPreremplissage> conservees = new LinkedHashMap<>();
        origines.forEach((code, origine) -> {
            if (origine.valeurLue().equals(retenues.get(code))) {
                conservees.put(code, origine);
            }
        });
        this.reponses = Map.copyOf(retenues);
        this.origines = Map.copyOf(conservees);
        this.modifieeA = maintenant;
    }

    /**
     * Finalise la saisie en fiche : la version est entièrement revalidée — obligations, conditions,
     * calculs recalculés, validations croisées —, et le brouillon se ferme.
     */
    public ReponseQuestionnaire finaliser(String qui, VersionQuestionnaire version, LocalDate jour,
                                          Instant maintenant, UUID identifiantDeLaFiche) {
        exigerModifiablePar(qui);
        // Un brouillon garde ce qui a été répondu dans une branche ensuite masquée : c'est voulu, pour
        // qu'un retour en arrière ne fasse rien perdre. La fiche, elle, ne retient que ce qui est posé.
        java.util.Set<String> posees = java.util.Set.copyOf(
                EvaluateurDeFormulaire.evaluer(version, reponses, jour).posees());
        Map<String, String> retenues = new LinkedHashMap<>();
        reponses.forEach((cle, valeur) -> {
            if (posees.contains(cle)) {
                retenues.put(cle, valeur);
            }
        });
        ReponseQuestionnaire fiche = ReponseQuestionnaire.soumettre(version, new ReponseQuestionnaire.Soumission(
                usager, etablissement, maintenant, auteur, ModeCollecte.SAISIE_INTERVENANT, retenues, jour),
                identifiantDeLaFiche);
        this.statut = StatutDeSaisie.FINALISEE;
        this.fiche = fiche.identifiant();
        this.closeA = maintenant;
        this.modifieeA = maintenant;
        return fiche;
    }

    /** Abandonne la saisie : rien n'entre au dossier, et le brouillon ne se reprend plus. */
    public void abandonner(String qui, Instant maintenant) {
        exigerModifiablePar(qui);
        this.statut = StatutDeSaisie.ABANDONNEE;
        this.closeA = maintenant;
        this.modifieeA = maintenant;
    }

    private void exigerModifiablePar(String qui) {
        if (!auteur.equals(qui)) {
            throw new AccesRefuse("refus.domaine.questionnaire.saisie-cours-reprise-personne-ouverte",
                    "Une saisie en cours n'est reprise que par la personne qui l'a ouverte.");
        }
        if (statut != StatutDeSaisie.EN_COURS) {
            throw statut == StatutDeSaisie.FINALISEE
                    ? new RegleMetierViolee("refus.domaine.questionnaire.saisie-deja-finalisee",
                    "Cette saisie est déjà finalisée en fiche : elle ne se modifie plus.")
                    : new RegleMetierViolee("refus.domaine.questionnaire.saisie-abandonnee",
                    "Cette saisie a été abandonnée : elle ne se reprend plus.");
        }
    }

    private static void exigerUneCleDuFormulaire(String cle, VersionQuestionnaire version) {
        String base = cle == null ? "" : cle.replaceFirst("\\[[0-9]{1,3}]$", "");
        if (version.question(base).isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.question-inconnue-questionnaire-2",
                    "Question inconnue dans ce questionnaire : {{cle}}.",
                    ParametreDeRefus.texte("cle", String.valueOf(cle)));
        }
    }

    public boolean appartientA(String qui) {
        return auteur.equals(qui);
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

    public String codeFormulaire() {
        return codeFormulaire;
    }

    public int numeroVersion() {
        return numeroVersion;
    }

    public String auteur() {
        return auteur;
    }

    public Optional<String> contexte() {
        return Optional.ofNullable(contexte);
    }

    public Instant ouverteA() {
        return ouverteA;
    }

    public Instant modifieeA() {
        return modifieeA;
    }

    public Map<String, String> reponses() {
        return reponses;
    }

    public Map<String, OrigineDuPreremplissage> origines() {
        return origines;
    }

    public StatutDeSaisie statut() {
        return statut;
    }

    public Optional<UUID> fiche() {
        return Optional.ofNullable(fiche);
    }

    public Optional<Instant> closeA() {
        return Optional.ofNullable(closeA);
    }
}
