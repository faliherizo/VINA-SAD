package ca.vinaitsolution.telesoin.domain.exercice;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.Optional;
import java.util.Set;

/**
 * Ce qu'un établissement décide pour un type d'information clinique (Devis 4.1, 4.7; ADR-0039) : quels
 * champs d'exercice peuvent le consigner, et si sa correction exige un motif.
 *
 * <p><strong>Défaut</strong>, tant que l'établissement n'a rien défini : aucun champ n'est exigé — la
 * permission de consigner continue seule de décider, comme avant le lot — et le motif de correction est
 * exigé, lecture prudente de « lorsque requis » qui reprend la règle des rectifications de notes
 * (ADR-0023). Aucune catégorie d'intervenants n'est codée : la plateforme n'invente pas un partage des
 * champs d'exercice que seul l'établissement, avec ses ordres professionnels, peut décider.
 *
 * <p>Une règle se redéfinit par une nouvelle définition, en ajout seul; la plus récente fait foi.
 *
 * @param champsAutorises champs d'exercice (valeurs du référentiel « profession ») qui ouvrent la
 *                        consignation; vide : aucun champ exigé
 * @param definition      qui l'a définie, et quand; absente pour la règle par défaut
 */
public record RegleDeConsignation(IdentifiantEtablissement etablissement, NatureDeConsignation nature,
                                  String reference, Set<IdentifiantValeur> champsAutorises,
                                  boolean motifDeCorrectionExige, Optional<SignatureDeVersion> definition) {

    /** Longueur maximale d'un motif de correction, celle de la colonne des rectifications (070). */
    public static final int MOTIF_MAXIMAL = 512;

    private static final int REFERENCE_MAXIMALE = 64;
    private static final int CHAMPS_MAXIMUM = 40;

    public RegleDeConsignation {
        if (etablissement == null || nature == null) {
            throw new RegleMetierViolee("refus.domaine.exercice.regle-consignation-porte-etablissement-nature",
                    "Une règle de consignation porte son établissement et sa nature.");
        }
        if (reference == null || reference.isBlank() || reference.strip().length() > REFERENCE_MAXIMALE) {
            throw new RegleMetierViolee("refus.domaine.exercice.regle-consignation-designe-type-information-64-caracteres",
                    "Une règle de consignation désigne son type d'information (64 caractères au plus).");
        }
        champsAutorises = champsAutorises == null ? Set.of() : Set.copyOf(champsAutorises);
        if (champsAutorises.size() > CHAMPS_MAXIMUM) {
            throw new RegleMetierViolee("refus.domaine.exercice.regle-consignation-nomme-champs-exercice-plus",
                    "Une règle de consignation nomme {{champsMaximum}} champs d'exercice au plus.",
                    ParametreDeRefus.texte("champsMaximum", String.valueOf(CHAMPS_MAXIMUM)));
        }
        reference = reference.strip();
        definition = definition == null ? Optional.empty() : definition;
    }

    /** La règle d'un type d'information pour lequel l'établissement n'a rien défini. */
    public static RegleDeConsignation parDefaut(IdentifiantEtablissement etablissement, NatureDeConsignation nature,
                                                String reference) {
        return new RegleDeConsignation(etablissement, nature, reference, Set.of(), true, Optional.empty());
    }

    public boolean estParDefaut() {
        return definition.isEmpty();
    }

    /** Ces champs d'exercice ouvrent-ils la consignation de ce type? */
    public boolean estOuverteA(ChampsDExercice champs) {
        return champsAutorises.isEmpty() || champs.rejointUnDe(champsAutorises);
    }

    /** Refuse la consignation à qui ne détient aucun des champs autorisés. */
    public void exigerOuverteA(ChampsDExercice champs) {
        if (!estOuverteA(champs)) {
            throw new ChampDExerciceNonAutorise("refus.domaine.exercice.champ-d-exercice-non-autorise",
                    "Votre champ d'exercice ne vous permet pas de {{geste}} : l'établissement le réserve à d'autres "
                    + "catégories d'intervenants.", ParametreDeRefus.texte("geste", nature.geste()));
        }
    }

    /**
     * Le motif d'une correction de ce type, vérifié : exigé s'il le faut, borné, sans espaces superflus.
     * Un motif fait de blancs n'en est pas un.
     */
    public MotifDeCorrection motif(String saisi) {
        String motif = saisi == null || saisi.isBlank() ? null : saisi.strip();
        if (motif == null && motifDeCorrectionExige) {
            throw new RegleMetierViolee("refus.domaine.exercice.correction-dit-pourquoi-corrige-motif-obligatoire",
                    "Une correction dit pourquoi elle corrige : le motif est obligatoire.");
        }
        if (motif != null && motif.length() > MOTIF_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.exercice.motif-correction-tient-caracteres",
                    "Le motif de correction tient en {{motifMaximal}} caractères.",
                    ParametreDeRefus.texte("motifMaximal", String.valueOf(MOTIF_MAXIMAL)));
        }
        return MotifDeCorrection.de(motif);
    }
}
