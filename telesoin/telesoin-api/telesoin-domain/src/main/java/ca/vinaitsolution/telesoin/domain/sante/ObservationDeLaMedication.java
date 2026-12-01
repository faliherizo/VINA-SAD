package ca.vinaitsolution.telesoin.domain.sante;

import static ca.vinaitsolution.telesoin.domain.referentiel.SemenceDeValeur.de;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.TypeDeReferentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Le suivi infirmier de la médication d'un usager, consigné au dossier (addenda 1, Q40; critères 4.1 et 3.2;
 * ADR-0176) : l'adhésion observée à la prise, les effets secondaires, les réactions ou allergies observées, et
 * l'intervention et les suites qui en découlent — une allergie versée au volet allergique, une tâche de la prise en
 * charge.
 *
 * <p>En ajout seul : une observation erronée se corrige par un {@link AddendumDeCorrection}, et reste lisible.
 *
 * @param addendum la correction qu'elle apporte à une observation antérieure, s'il y a lieu
 */
public record ObservationDeLaMedication(UUID identifiant, Sujet sujet, Constat constat, Suites suites,
                                        Consignation consignation, Optional<AddendumDeCorrection> addendum) {

    /** Référentiel de l'adhésion observée à la prise : une liste de l'établissement (ADR-0004). */
    public static final String REFERENTIEL_DE_L_ADHESION = "adhesion-a-la-medication";

    /**
     * Attribut booléen d'une adhésion : vrai si elle est un écart — prise partielle, oubliée, refusée —, qui appelle une
     * intervention. Le code lit cet attribut, jamais le code de la valeur (ADR-0004). Par défaut vrai : une valeur
     * ajoutée sans se prononcer n'exempte pas l'intervenant de dire ce qu'il a fait.
     */
    public static final String EST_UN_ECART = "estUnEcart";

    static final int TEXTE_MAXIMAL = 1_000;
    static final int AUTEUR_MAXIMAL = 128;

    /**
     * L'usager, et le médicament du profil observé, s'il y en a un : une observation peut porter sur la médication
     * entière — « elle ne prend plus rien depuis sa sortie ».
     */
    public record Sujet(IdentifiantUsager usager, IdentifiantEtablissement etablissement, Optional<UUID> medicament) {

        public Sujet {
            if (usager == null || etablissement == null) {
                throw new RegleMetierViolee("refus.domaine.sante.suivi-medication-nomme-son-usager",
                        "Un suivi de la médication nomme son usager et son établissement.");
            }
            medicament = medicament == null ? Optional.empty() : medicament;
        }
    }

    /**
     * Ce que l'intervenant a observé, et ce qu'il a fait.
     *
     * @param adhesion          l'adhésion observée à la prise (référentiel {@code adhesion-a-la-medication})
     * @param effetsSecondaires les effets secondaires observés, en clair
     * @param reaction          la réaction ou l'allergie observée, en clair
     * @param intervention      l'intervention qui en découle, en clair
     */
    public record Constat(Instant observeeA, IdentifiantValeur adhesion, Optional<String> effetsSecondaires,
                          Optional<String> reaction, Optional<String> intervention) {

        public Constat {
            if (observeeA == null || adhesion == null) {
                throw new RegleMetierViolee("refus.domaine.sante.suivi-medication-dit-quand-et-l-adhesion",
                        "Un suivi de la médication dit quand il a été observé et quelle adhésion à la prise.");
            }
            effetsSecondaires = Textes.nettoye(effetsSecondaires);
            reaction = Textes.nettoye(reaction);
            intervention = Textes.nettoye(intervention);
            boolean tropLong = java.util.stream.Stream.of(effetsSecondaires, reaction, intervention)
                    .flatMap(Optional::stream).anyMatch(texte -> texte.length() > TEXTE_MAXIMAL);
            if (tropLong) {
                throw new RegleMetierViolee("refus.domaine.sante.suivi-medication-textes-trop-longs",
                        "Les effets, la réaction et l'intervention tiennent chacun en 1 000 caractères.");
            }
        }

        /** Vrai si un effet secondaire ou une réaction est observé. */
        public boolean signaleUnEffet() {
            return effetsSecondaires.isPresent() || reaction.isPresent();
        }
    }

    /**
     * Ce qui découle du suivi, dans les autres volets du dossier.
     *
     * @param allergie l'allergie du volet allergique où la réaction a été versée — créée, ou déjà connue
     * @param tache    la tâche de la prise en charge ouverte pour assurer la suite
     */
    public record Suites(Optional<UUID> allergie, Optional<UUID> tache) {

        public static final Suites AUCUNE = new Suites(Optional.empty(), Optional.empty());

        public Suites {
            allergie = allergie == null ? Optional.empty() : allergie;
            tache = tache == null ? Optional.empty() : tache;
        }
    }

    /** Qui a consigné le suivi, et quand. */
    public record Consignation(String par, Instant le) {

        public Consignation {
            if (par == null || par.isBlank() || par.length() > AUTEUR_MAXIMAL || le == null) {
                throw new RegleMetierViolee("refus.domaine.sante.suivi-medication-imputable",
                        "Un suivi de la médication nomme qui le consigne, et quand.");
            }
        }
    }

    public ObservationDeLaMedication {
        if (identifiant == null || sujet == null || constat == null || consignation == null) {
            throw new RegleMetierViolee("refus.domaine.sante.suivi-medication-nomme-son-usager",
                    "Un suivi de la médication nomme son usager et son établissement.");
        }
        suites = suites == null ? Suites.AUCUNE : suites;
        addendum = addendum == null ? Optional.empty() : addendum;
        if (constat.observeeA().isAfter(consignation.le())) {
            throw new RegleMetierViolee("refus.domaine.sante.suivi-medication-pas-dans-le-futur",
                    "On ne consigne pas une observation avant de l'avoir faite.");
        }
        if (suites.allergie().isPresent() && constat.reaction().isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.sante.allergie-versee-depuis-une-reaction",
                    "Seule une réaction observée se verse au volet allergique : décrivez-la.");
        }
        if (addendum.map(AddendumDeCorrection::corrige).filter(identifiant::equals).isPresent()) {
            throw new RegleMetierViolee("refus.domaine.sante.suivi-medication-ne-se-corrige-pas-lui-meme",
                    "Un suivi de la médication ne se corrige pas lui-même.");
        }
    }

    /**
     * Vérifie, à la saisie, qu'un écart appelle une intervention : une adhésion que l'établissement tient pour un écart
     * ({@link #EST_UN_ECART}), un effet secondaire ou une réaction observés. Une observation relue n'est pas rejugée.
     *
     * @param adhesion l'adhésion lue au référentiel, celle que le constat référence
     * @throws RegleMetierViolee si l'écart est consigné sans dire ce qui a été fait
     */
    public ObservationDeLaMedication exigerUneInterventionSiEcart(ValeurDeReferentiel adhesion) {
        boolean ecart = ValeurLue.exiger(adhesion, constat.adhesion()).attributVrai(EST_UN_ECART)
                || constat.signaleUnEffet();
        if (ecart && constat.intervention().isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.sante.ecart-de-medication-appelle-une-intervention",
                    "Un écart d'adhésion, un effet ou une réaction observés appellent une intervention : dites ce "
                            + "qui a été fait.");
        }
        return this;
    }

    /**
     * La réaction observée, à verser au volet allergique.
     *
     * @throws RegleMetierViolee si aucune réaction n'est décrite
     */
    public String reactionAVerser() {
        return constat.reaction().orElseThrow(() -> new RegleMetierViolee(
                "refus.domaine.sante.allergie-versee-depuis-une-reaction",
                "Seule une réaction observée se verse au volet allergique : décrivez-la."));
    }

    /** La même observation, avec ce qui en a découlé dans les autres volets. */
    public ObservationDeLaMedication avecLesSuites(Suites suitesDonnees) {
        return new ObservationDeLaMedication(identifiant, sujet, constat, suitesDonnees, consignation, addendum);
    }

    /**
     * Les adhésions de départ (ADR-0176) : prise conforme, partielle, non prise, refusée, non évaluée. L'établissement
     * les renomme, les complète ou les désactive sans livraison, et décide de chacune si elle est un écart. Déclarées au
     * domaine, pour que les scénarios essaient les valeurs mêmes que l'application sème.
     */
    public static TypeDeReferentiel adhesions() {
        return TypeDeReferentiel.declarer(REFERENTIEL_DE_L_ADHESION, "dossier-sante")
                .attribut(ChampDeConfiguration.booleen(EST_UN_ECART, true))
                .valeurs(
                        de("PRISE_CONFORME", "Prise conforme").enAnglais("Taken as prescribed")
                                .avec(EST_UN_ECART, "false"),
                        de("PRISE_PARTIELLE", "Prise partielle ou irrégulière")
                                .enAnglais("Partially or irregularly taken").avec(EST_UN_ECART, "true"),
                        de("NON_PRISE", "Médicament non pris").enAnglais("Not taken").avec(EST_UN_ECART, "true"),
                        de("REFUS", "Refus de la personne").enAnglais("Refused by the person")
                                .avec(EST_UN_ECART, "true"),
                        de("NON_EVALUEE", "Adhésion non évaluée").enAnglais("Adherence not assessed")
                                .avec(EST_UN_ECART, "false"));
    }
}
