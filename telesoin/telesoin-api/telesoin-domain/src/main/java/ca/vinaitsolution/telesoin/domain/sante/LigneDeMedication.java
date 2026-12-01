package ca.vinaitsolution.telesoin.domain.sante;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Une ligne du profil médicamenteux : un produit, une posologie, une période.
 *
 * <p>Elle cite le produit du répertoire <strong>et</strong> conserve la dénomination telle qu'elle a
 * été saisie (règle M1). Ce doublon est délibéré : un produit retiré du répertoire — ou jamais
 * répertorié, comme une préparation magistrale — ne doit pas faire disparaître du dossier un
 * médicament que la personne prend encore.
 *
 * <p>L'arrêt exige un motif. « Pourquoi a-t-elle cessé son diurétique ? » est la question qui suit
 * toute décompensation, et un dossier qui n'y répond pas oblige à la reposer à la personne, qui ne
 * s'en souvient pas.
 */
public final class LigneDeMedication {

    /**
     * Référentiel des voies d'administration (ex-énumération, FONC-T03) : une valeur de
     * l'établissement, référencée par son identifiant; le code ne lit jamais son code (ADR-0004).
     */
    public static final String REFERENTIEL_DE_LA_VOIE = "voie-d-administration";

    /**
     * Référentiel des sources de l'information (ex-énumération {@code SourceDeLaMedication},
     * FONC-T03). La source porte le <strong>degré de confiance</strong> : tenir pour prescrit ce que
     * la personne a déclaré de mémoire ferait conclure à une non-observance là où il n'y a qu'un
     * souvenir approximatif.
     */
    public static final String REFERENTIEL_DE_LA_SOURCE = "source-de-la-medication";

    /**
     * Attribut booléen d'une source : le prescripteur est exigé, et <strong>refusé autrement</strong> —
     * un prescripteur inscrit sur une ligne déclarée par l'usager lui donnerait l'apparence d'une
     * ordonnance. Le code lit cet attribut, jamais le code de la source (ADR-0004).
     */
    public static final String EXIGE_UN_PRESCRIPTEUR = "exigeUnPrescripteur";

    public static final int LONGUEUR_MAXIMALE_DE_LA_DENOMINATION = 240;
    public static final int LONGUEUR_MAXIMALE_DE_LA_POSOLOGIE = 240;

    private final UUID identifiant;
    private final IdentifiantUsager usager;
    private final IdentifiantEtablissement etablissement;
    private final String codeProduit;
    private final String denominationSaisie;
    private final String posologie;
    private final IdentifiantValeur voie;
    private final IdentifiantValeur source;
    private final String prescripteur;
    private final Instant debutA;
    private final Instant consigneeA;
    private final String consigneePar;
    private final String derogationAllergie;

    private Instant finA;
    private String motifDArret;
    private String arreteePar;

    private LigneDeMedication(UUID identifiant, Prescription prescription, Consignation consignation) {
        this.identifiant = Objects.requireNonNull(identifiant, "L'identifiant est obligatoire.");
        if (prescription.usager() == null || prescription.etablissement() == null) {
            throw new RegleMetierViolee(
                    "refus.domaine.sante.ligne-medication-porte-toujours-son-usager-son", "Une ligne de médication porte toujours son usager et son établissement.");
        }
        if (prescription.denominationSaisie() == null || prescription.denominationSaisie().isBlank()) {
            throw new RegleMetierViolee("refus.domaine.sante.medicament-doit-etre-nomme",
                    "Le médicament doit être nommé.");
        }
        if (prescription.denominationSaisie().length() > LONGUEUR_MAXIMALE_DE_LA_DENOMINATION) {
            throw new RegleMetierViolee("refus.domaine.sante.denomination-depasse-caracteres",
                    "La dénomination ne dépasse pas {{longueurMaximaleDeLaDenomination}} caractères.",
                    ParametreDeRefus.texte("longueurMaximaleDeLaDenomination", String.valueOf(LONGUEUR_MAXIMALE_DE_LA_DENOMINATION)));
        }
        if (prescription.posologie() == null || prescription.posologie().isBlank()) {
            throw new RegleMetierViolee(
                    "refus.domaine.sante.posologie-obligatoire-medicament-sans-dose", "La posologie est obligatoire : un médicament sans dose ne se vérifie pas.");
        }
        if (prescription.posologie().length() > LONGUEUR_MAXIMALE_DE_LA_POSOLOGIE) {
            throw new RegleMetierViolee("refus.domaine.sante.posologie-depasse-caracteres",
                    "La posologie ne dépasse pas {{longueurMaximaleDeLaPosologie}} caractères.",
                    ParametreDeRefus.texte("longueurMaximaleDeLaPosologie", String.valueOf(LONGUEUR_MAXIMALE_DE_LA_POSOLOGIE)));
        }
        if (prescription.voie() == null || prescription.source() == null) {
            throw new RegleMetierViolee("refus.domaine.sante.voie-administration-source-obligatoires",
                    "La voie d'administration et la source sont obligatoires.");
        }
        if (prescription.debutA() == null) {
            throw new RegleMetierViolee("refus.domaine.sante.date-debut-obligatoire",
                    "La date de début est obligatoire.");
        }
        if (consignation.consigneePar() == null || consignation.consigneePar().isBlank()) {
            throw new RegleMetierViolee("refus.domaine.sante.consignation-medicament-toujours-imputable",
                    "La consignation d'un médicament est toujours imputable.");
        }
        if (consignation.consigneeA() == null) {
            throw new RegleMetierViolee("refus.domaine.sante.horodatage-consignation-obligatoire",
                    "L'horodatage de la consignation est obligatoire.");
        }

        this.usager = prescription.usager();
        this.etablissement = prescription.etablissement();
        this.codeProduit = prescription.codeProduit() == null || prescription.codeProduit().isBlank()
                ? null : prescription.codeProduit().strip();
        this.denominationSaisie = prescription.denominationSaisie().strip();
        this.posologie = prescription.posologie().strip();
        this.voie = prescription.voie();
        this.source = prescription.source();
        this.prescripteur = estFourni(prescription.prescripteur()) ? prescription.prescripteur().strip() : null;
        this.debutA = prescription.debutA();
        this.consigneeA = consignation.consigneeA();
        this.consigneePar = consignation.consigneePar().strip();
        this.derogationAllergie = consignation.derogationAllergie() == null
                || consignation.derogationAllergie().isBlank()
                ? null : consignation.derogationAllergie().strip();
    }

    /** Ce que la ligne énonce. Le code du produit est facultatif : la saisie libre reste possible. */
    public record Prescription(IdentifiantUsager usager, IdentifiantEtablissement etablissement,
                               String codeProduit, String denominationSaisie, String posologie,
                               IdentifiantValeur voie, IdentifiantValeur source,
                               String prescripteur, Instant debutA) {
    }

    /** Qui l'a consignée, quand, et sous quelle dérogation le cas échéant. */
    public record Consignation(String consigneePar, Instant consigneeA, String derogationAllergie) {
    }

    /**
     * Consigne une ligne nouvelle.
     *
     * <p>La source <em>lue</em> accompagne la prescription : c'est son attribut
     * {@link #EXIGE_UN_PRESCRIPTEUR} qui décide, à la saisie seulement. Une ligne relue n'est pas
     * rejugée : si l'établissement change plus tard l'attribut d'une source, les lignes passées
     * restent lisibles telles qu'elles ont été consignées.
     */
    public static LigneDeMedication consigner(Prescription prescription, ValeurDeReferentiel source,
                                              Consignation consignation) {
        Objects.requireNonNull(prescription, "La prescription est obligatoire.");
        Objects.requireNonNull(consignation, "La consignation est obligatoire.");
        Instant maintenant = consignation.consigneeA();
        if (maintenant == null) {
            throw new RegleMetierViolee("refus.domaine.sante.horodatage-consignation-obligatoire",
                    "L'horodatage de la consignation est obligatoire.");
        }
        if (prescription.debutA() != null && prescription.debutA().isAfter(maintenant)) {
            throw new RegleMetierViolee("refus.domaine.sante.date-debut-peut-etre-futur",
                    "La date de début ne peut pas être dans le futur.");
        }
        LigneDeMedication ligne = new LigneDeMedication(UUID.randomUUID(), prescription, consignation);
        exigerLePrescripteurSelonLaSource(ValeurLue.exiger(source, ligne.source),
                ligne.prescripteur != null);
        return ligne;
    }

    private static void exigerLePrescripteurSelonLaSource(ValeurDeReferentiel source,
                                                          boolean prescripteurFourni) {
        boolean exige = source.attributVrai(EXIGE_UN_PRESCRIPTEUR);
        String libelle = source.libelles().francais().toLowerCase(java.util.Locale.FRENCH);
        if (exige && !prescripteurFourni) {
            throw new RegleMetierViolee("refus.domaine.sante.ligne-nomme-prescripteur",
                    "Une ligne « {{libelle}} » nomme son prescripteur.",
                    ParametreDeRefus.texte("libelle", String.valueOf(libelle)));
        }
        if (!exige && prescripteurFourni) {
            throw new RegleMetierViolee("refus.domaine.sante.prescripteur-ligne-lui-donnerait-apparence-ordonnance",
                    "Un prescripteur sur une ligne « {{libelle}} » lui donnerait l'apparence d'une ordonnance.",
                    ParametreDeRefus.texte("libelle", String.valueOf(libelle)));
        }
    }

    private static boolean estFourni(String texte) {
        return texte != null && !texte.isBlank();
    }

    /** État persisté, réservé aux adaptateurs d'infrastructure. */
    public record EtatPersiste(Instant finA, String motifDArret, String arreteePar) {
    }

    public static LigneDeMedication reconstituer(UUID identifiant, Prescription prescription,
                                                 Consignation consignation, EtatPersiste persiste) {
        LigneDeMedication ligne = new LigneDeMedication(identifiant, prescription, consignation);
        ligne.finA = persiste.finA();
        ligne.motifDArret = persiste.motifDArret();
        ligne.arreteePar = persiste.arreteePar();
        return ligne;
    }

    /**
     * Arrête le traitement.
     *
     * <p>Irréversible : reprendre le médicament crée une nouvelle ligne, de sorte que le dossier
     * porte les deux périodes. Réactiver la ligne effacerait la fenêtre d'arrêt, qui est souvent
     * l'explication de ce qui a suivi.
     */
    public void arreter(Instant finDuTraitement, String motif, String auteur, Instant maintenant) {
        if (finA != null) {
            throw new RegleMetierViolee(
                    "refus.domaine.sante.traitement-deja-arrete-reprendre-consigne-comme", "Ce traitement est déjà arrêté. Le reprendre se consigne comme une nouvelle ligne.");
        }
        if (finDuTraitement == null) {
            throw new RegleMetierViolee("refus.domaine.sante.date-arret-obligatoire",
                    "La date d'arrêt est obligatoire.");
        }
        if (finDuTraitement.isBefore(debutA)) {
            throw new RegleMetierViolee("refus.domaine.sante.traitement-arrete-avant-avoir-commence",
                    "Un traitement ne s'arrête pas avant d'avoir commencé.");
        }
        if (finDuTraitement.isAfter(maintenant)) {
            throw new RegleMetierViolee("refus.domaine.sante.date-arret-peut-etre-futur",
                    "La date d'arrêt ne peut pas être dans le futur.");
        }
        if (motif == null || motif.isBlank()) {
            throw new RegleMetierViolee(
                    "refus.domaine.sante.arreter-traitement-demande-dire-pourquoi-c", "Arrêter un traitement demande de dire pourquoi : c'est la question qui suit "
                            + "toute décompensation.");
        }
        if (auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.sante.arret-traitement-toujours-imputable",
                    "L'arrêt d'un traitement est toujours imputable.");
        }
        this.finA = finDuTraitement;
        this.motifDArret = motif.strip();
        this.arreteePar = auteur.strip();
    }

    public boolean estActive() {
        return finA == null;
    }

    /**
     * Clé de doublon : le code du produit, à défaut la dénomination normalisée.
     *
     * <p>Contrairement aux problèmes de santé, la dénomination <em>fait</em> identité ici : deux
     * lignes actives de « Metoprolol 50 mg » sont une duplication de dose, quel que soit le code.
     */
    public String cleDeDoublon() {
        if (codeProduit != null) {
            return "code:" + codeProduit;
        }
        return "nom:" + java.text.Normalizer
                .normalize(denominationSaisie.toLowerCase(java.util.Locale.FRENCH),
                        java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
    }

    public boolean estDerogee() {
        return derogationAllergie != null;
    }

    public UUID identifiant() {
        return identifiant;
    }

    public IdentifiantUsager usager() {
        return usager;
    }

    public IdentifiantEtablissement etablissement() {
        return etablissement;
    }

    public Optional<String> codeProduit() {
        return Optional.ofNullable(codeProduit);
    }

    public String denominationSaisie() {
        return denominationSaisie;
    }

    public String posologie() {
        return posologie;
    }

    public IdentifiantValeur voie() {
        return voie;
    }

    public IdentifiantValeur source() {
        return source;
    }

    public Optional<String> prescripteur() {
        return Optional.ofNullable(prescripteur);
    }

    public Instant debutA() {
        return debutA;
    }

    public Optional<Instant> finA() {
        return Optional.ofNullable(finA);
    }

    public Optional<String> motifDArret() {
        return Optional.ofNullable(motifDArret);
    }

    public Optional<String> arreteePar() {
        return Optional.ofNullable(arreteePar);
    }

    public Instant consigneeA() {
        return consigneeA;
    }

    public String consigneePar() {
        return consigneePar;
    }

    public Optional<String> derogationAllergie() {
        return Optional.ofNullable(derogationAllergie);
    }
}
