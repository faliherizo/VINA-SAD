package ca.vinaitsolution.telesoin.domain.intervention;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.questionnaire.RetraitDeVersion;
import ca.vinaitsolution.telesoin.domain.questionnaire.SituationDeSaisie;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Gabarit de note d'intervention (critère 4.9 du Devis, ADR-0057) : un texte de départ, et le type de
 * note qu'il amorce, que l'établissement propose selon la profession, le rôle, le service, le programme,
 * le territoire et le contexte d'intervention — la même règle d'applicabilité que les formulaires
 * (ADR-0032), avec les mêmes dimensions et la même lecture de la situation.
 *
 * <p>Le gabarit est une <strong>configuration versionnée en ajout seul</strong> : chaque définition est une
 * version nouvelle, la plus récente fait foi, et un gabarit qui ne doit plus être proposé se retire par une
 * version inactive. Un brouillon ouvert depuis un gabarit garde le code de ce gabarit, et le texte qu'il en
 * a reçu lui appartient : changer le gabarit ne réécrit aucun brouillon ni aucune note.
 *
 * <p>Le gabarit suit le <strong>cycle des formulaires</strong> (critère 4.10, US-615, ADR-0219) : une version
 * s'essaie avant d'être publiée (la version que la publication produirait, évaluée sur une situation
 * d'exemple, sans rien écrire), se publie, puis se retire par un {@link RetraitDeVersion} daté et motivé —
 * le même que celui des formulaires, consigné en ajout seul. Le brouillon cite la version exacte
 * ({@link GabaritUtilise}) dont il est parti.
 *
 * <p>Comme pour les formulaires, l'applicabilité est une règle de <strong>pertinence</strong> : le droit
 * d'écrire une note reste la permission de consigner et la règle de consignation du type (ADR-0039).
 *
 * @param type le type de note amorcé, facultatif — l'intervenante le choisit sinon
 */
public record GabaritDeNote(UUID identifiant, IdentifiantEtablissement etablissement, String code, int version,
                            String libelle, IdentifiantValeur type, String texte, Applicabilite applicabilite,
                            boolean actif, String definiPar, Instant definiA) {

    private static final Pattern CODE = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private static final int LIBELLE_MAXIMAL = 120;

    /** Ce qu'une définition fixe; le reste — version, auteur, instant — vient de la définition elle-même. */
    public record Definition(String libelle, IdentifiantValeur type, String texte, Applicabilite applicabilite,
                             boolean actif) {
    }

    public GabaritDeNote {
        if (identifiant == null || etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.intervention.gabarit-porte-son-identifiant-son-etablissement",
                    "Un gabarit porte son identifiant et son établissement.");
        }
        if (code == null || !CODE.matcher(code).matches()) {
            throw new RegleMetierViolee("refus.domaine.intervention.code-gabarit-tient-1-64-lettres-chiffres",
                    "Le code d'un gabarit tient en 1 à 64 lettres, chiffres, « - » ou « _ ».");
        }
        if (version < 1) {
            throw new RegleMetierViolee("refus.domaine.intervention.versions-gabarit-comptent-partir-1",
                    "Les versions d'un gabarit se comptent à partir de 1.");
        }
        libelle = exigerTexte(libelle, LIBELLE_MAXIMAL, "Le libellé");
        texte = exigerTexte(texte, BrouillonDeNote.TEXTE_MAXIMAL, "Le texte du gabarit");
        applicabilite = applicabilite == null ? Applicabilite.UNIVERSELLE : applicabilite;
        if (definiPar == null || definiPar.isBlank() || definiA == null) {
            throw new RegleMetierViolee("refus.domaine.intervention.definition-gabarit-imputable-son-auteur-son",
                    "Une définition de gabarit est imputable à son auteur, à son instant.");
        }
    }

    /**
     * Définit un gabarit : la première version si aucun n'existe sous ce code, la suivante sinon. La
     * définition précédente reste, inchangée.
     */
    public static GabaritDeNote definir(UUID identifiant, IdentifiantEtablissement etablissement, String code,
                                        Definition definition, Optional<GabaritDeNote> precedent, String auteur,
                                        Instant maintenant) {
        precedent.filter(anterieur -> !anterieur.etablissement().equals(etablissement)
                        || !anterieur.code().equals(code))
                .ifPresent(autre -> {
                    throw new RegleMetierViolee("refus.domaine.intervention.version-precedente-doit-etre-celle-meme-gabarit",
                            "La version précédente doit être celle du même gabarit.");
                });
        return new GabaritDeNote(identifiant, etablissement, code,
                precedent.map(anterieur -> anterieur.version() + 1).orElse(1), definition.libelle(),
                definition.type(), definition.texte(), definition.applicabilite(), definition.actif(), auteur,
                maintenant);
    }

    /** Le gabarit est-il proposé dans cette situation, aucun retrait n'étant consigné — ce que l'essai lit ? */
    public boolean estProposeA(SituationDeSaisie situation) {
        return motifsDeNonProposition(situation).isEmpty();
    }

    /** Pourquoi il ne l'est pas — ce que l'écran explique à qui l'aurait demandé par son code. */
    public List<String> motifsDeNonProposition(SituationDeSaisie situation) {
        return motifsDeNonProposition(situation, List.of(), definiA);
    }

    /** Le gabarit est-il proposé dans cette situation, à cet instant, compte tenu des retraits consignés ? */
    public boolean estProposeA(SituationDeSaisie situation, Collection<RetraitDeVersion> retraits, Instant instant) {
        return motifsDeNonProposition(situation, retraits, instant).isEmpty();
    }

    /**
     * Pourquoi il ne l'est pas, à cet instant : une version inactive ou dont le retrait a pris effet ne se
     * propose plus — un retrait daté à l'avenir laisse la version proposée jusqu'à son effet.
     */
    public List<String> motifsDeNonProposition(SituationDeSaisie situation, Collection<RetraitDeVersion> retraits,
                                               Instant instant) {
        List<String> motifs = new ArrayList<>();
        if (!actif || retraitParmi(retraits).filter(retrait -> retrait.estEffectifA(instant)).isPresent()) {
            motifs.add("gabarit retiré");
        }
        motifs.addAll(applicabilite.motifsDeNonApplicabilite(situation));
        return List.copyOf(motifs);
    }

    /** Le retrait de cette version, parmi ceux de l'établissement, s'il y en a un. */
    public Optional<RetraitDeVersion> retraitParmi(Collection<RetraitDeVersion> retraits) {
        return retraits.stream()
                .filter(retrait -> retrait.etablissement().equals(etablissement) && retrait.vise(code, version))
                .findFirst();
    }

    /**
     * Décide le retrait daté et motivé de cette version (critère 4.10) : jamais dans le passé, motif
     * obligatoire — la règle des formulaires. Les brouillons et les notes déjà partis d'elle n'en changent pas.
     */
    public RetraitDeVersion retirer(Instant effectifA, String auteur, String motif, Instant maintenant) {
        return RetraitDeVersion.decider(new RetraitDeVersion.VersionRetiree(code, version, etablissement), effectifA,
                auteur, motif, maintenant);
    }

    /** La version que cite un brouillon ouvert depuis ce gabarit. */
    public GabaritUtilise utilise() {
        return new GabaritUtilise(code, version);
    }

    /** Le contenu dont un brouillon ouvert depuis ce gabarit part : son type et son texte. */
    public BrouillonDeNote.Contenu amorce() {
        return new BrouillonDeNote.Contenu(type, texte, null, null);
    }

    private static String exigerTexte(String valeur, int maximum, String nom) {
        if (valeur == null || valeur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.intervention.obligatoire",
                    "{{nom}} est obligatoire.",
                    ParametreDeRefus.texte("nom", String.valueOf(nom)));
        }
        String retenue = valeur.strip();
        if (retenue.length() > maximum) {
            throw new RegleMetierViolee("refus.domaine.intervention.tient-caracteres",
                    "{{nom}} tient en {{maximum}} caractères.",
                    ParametreDeRefus.texte("nom", String.valueOf(nom)),
                    ParametreDeRefus.texte("maximum", String.valueOf(maximum)));
        }
        return retenue;
    }
}
