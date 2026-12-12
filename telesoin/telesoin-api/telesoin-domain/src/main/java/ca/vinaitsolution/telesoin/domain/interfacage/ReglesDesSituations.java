package ca.vinaitsolution.telesoin.domain.interfacage;

import java.time.Instant;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Comment un message ADT dit un changement de situation (critère 5.4, ADR-0063) : les codes qui distinguent un
 * hébergement d'une hospitalisation (PV1-18, type de patient), et ce que dit une sortie (PV1-36, disposition : décès,
 * hébergement, domicile). Ces codes sont propres à chaque système source; ce sont des paramètres de l'établissement,
 * avec pour défaut la table HL7 0112 (20 : décédé; 01 et 06 : domicile).
 *
 * <p>Un transfert (A02) se lit comme une admission, sur le type et la classe du lieu où le patient est transféré; un
 * départ en congé temporaire (A21) et le retour de congé (A22) se disent toujours (critère 19.9, ADR-0232).
 *
 * @param typesDHebergement    types de patient (PV1-18) d'une admission en hébergement
 * @param departsParDeces      dispositions (PV1-36) d'une sortie par décès
 * @param departsADomicile     dispositions (PV1-36) d'un retour à domicile
 * @param departsEnHebergement dispositions (PV1-36) d'une sortie vers un hébergement
 */
public record ReglesDesSituations(Set<String> typesDHebergement, Set<String> departsParDeces,
                                  Set<String> departsADomicile, Set<String> departsEnHebergement) {

    public static final String TYPES_D_HEBERGEMENT = "typesDHebergement";
    public static final String DEPARTS_PAR_DECES = "departsParDeces";
    public static final String DEPARTS_A_DOMICILE = "departsADomicile";
    public static final String DEPARTS_EN_HEBERGEMENT = "departsEnHebergement";

    /** Les défauts : table HL7 0112 pour les sorties, CHSLD, RI et RTF pour l'hébergement. */
    public static final ReglesDesSituations PAR_DEFAUT = new ReglesDesSituations(Set.of("CHSLD", "RI", "RTF"),
            Set.of("20"), Set.of("01", "06"), Set.of("03", "04", "05"));

    /** Les messages que ces règles lisent; tout autre type est refusé par le moteur. */
    public static final Set<String> EVENEMENTS = Set.of("ADT^A01", "ADT^A02", "ADT^A03", "ADT^A04", "ADT^A08",
            "ADT^A21", "ADT^A22", "ADT^A31", "ADT^A11", "ADT^A12", "ADT^A13", "ADT^A52", "ADT^A53");

    /**
     * Les annulations, et l'événement qu'elles annulent : une admission (A11), un transfert (A12), une sortie (A13), un
     * départ en congé (A52), un retour de congé (A53).
     */
    private static final Map<String, String> ANNULATIONS = Map.of("A11", "A01", "A12", "A02", "A13", "A03",
            "A52", "A21", "A53", "A22");

    /** Les événements datés par la visite elle-même (PV1-44, PV1-45) quand l'EVN ne dit pas la survenue. */
    private static final Set<String> DATES_PAR_LA_VISITE = Set.of("A01", "A03");

    public ReglesDesSituations {
        typesDHebergement = Set.copyOf(typesDHebergement);
        departsParDeces = Set.copyOf(departsParDeces);
        departsADomicile = Set.copyOf(departsADomicile);
        departsEnHebergement = Set.copyOf(departsEnHebergement);
    }

    /** Les règles d'un établissement : chaque liste fixée remplace son défaut (codes séparés par des virgules). */
    public static ReglesDesSituations depuis(Function<String, Optional<String>> parametre) {
        return new ReglesDesSituations(
                liste(parametre.apply(TYPES_D_HEBERGEMENT), PAR_DEFAUT.typesDHebergement),
                liste(parametre.apply(DEPARTS_PAR_DECES), PAR_DEFAUT.departsParDeces),
                liste(parametre.apply(DEPARTS_A_DOMICILE), PAR_DEFAUT.departsADomicile),
                liste(parametre.apply(DEPARTS_EN_HEBERGEMENT), PAR_DEFAUT.departsEnHebergement));
    }

    private static Set<String> liste(Optional<String> fixee, Set<String> defaut) {
        return fixee.map(valeur -> Arrays.stream(valeur.split(",")).map(String::strip).filter(code -> !code.isEmpty())
                .collect(Collectors.toUnmodifiableSet())).filter(codes -> !codes.isEmpty()).orElse(defaut);
    }

    /** Un identifiant du patient au message (PID-3) : sa valeur et l'autorité qui l'a attribué (CX-4). */
    public record IdentifiantDuPatient(String valeur, String autorite) {
    }

    /** Ce que le message dit : la nature, quand c'est survenu, et qui est le patient. */
    public record SituationLue(NatureDeSituation nature, Optional<Instant> survenue,
                               List<IdentifiantDuPatient> identifiants) {
    }

    /** La situation que dit le message, ou rien s'il n'en dit aucune (visite externe, mise à jour sans décès…). */
    public Optional<SituationLue> lire(MessageHl7 message, ZoneId fuseau) {
        SegmentHl7 pid = message.exiger("PID");
        List<IdentifiantDuPatient> identifiants = identifiants(pid);
        String evenement = message.entete().evenement();
        Optional<NatureDeSituation> nature = "Y".equals(pid.champ(30)) ? Optional.of(NatureDeSituation.DECES)
                : selon(evenement, message);
        return nature.map(lue -> new SituationLue(lue, survenue(message, lue, fuseau), identifiants));
    }

    /**
     * Ce que le message annule : l'événement (A01, A02, A03, A21, A22), le séjour (PV1-19, vide s'il n'est pas dit), le
     * patient, et la situation que l'événement annulé disait, d'après le message, s'il en disait une.
     */
    public record AnnulationLue(String evenement, String sejour, Optional<NatureDeSituation> nature,
                                List<IdentifiantDuPatient> identifiants) {

        /** L'événement annulé avait-il une incidence sur les services ? */
        public boolean avecIncidence() {
            return nature.isPresent();
        }
    }

    /** L'annulation que dit le message, s'il en est une. */
    public Optional<AnnulationLue> annulation(MessageHl7 message) {
        String evenement = ANNULATIONS.get(message.entete().evenement());
        if (evenement == null) {
            return Optional.empty();
        }
        Optional<NatureDeSituation> nature = selon(evenement, message);
        return Optional.of(new AnnulationLue(evenement, sejour(message), nature,
                identifiants(message.exiger("PID"))));
    }

    /** La situation que dit cet événement : l'admission et le transfert lisent PV1, comme la sortie; le congé non. */
    private Optional<NatureDeSituation> selon(String evenement, MessageHl7 message) {
        return switch (evenement) {
            case "A01", "A02" -> admission(message.exiger("PV1"));
            case "A03" -> sortie(message.exiger("PV1"));
            case "A21" -> Optional.of(NatureDeSituation.CONGE_TEMPORAIRE);
            case "A22" -> Optional.of(NatureDeSituation.RETOUR_DE_CONGE);
            default -> Optional.empty();
        };
    }

    /** Le numéro de séjour (PV1-19, CX-1), vide s'il n'est pas dit. */
    public static String sejour(MessageHl7 message) {
        return message.premier("PV1").map(pv1 -> pv1.composantDe(pv1.champ(19), 1).strip()).orElse("");
    }

    private Optional<NatureDeSituation> admission(SegmentHl7 pv1) {
        if (typesDHebergement.contains(pv1.champ(18))) {
            return Optional.of(NatureDeSituation.HEBERGEMENT);
        }
        return "I".equals(pv1.champ(2)) ? Optional.of(NatureDeSituation.HOSPITALISATION) : Optional.empty();
    }

    private Optional<NatureDeSituation> sortie(SegmentHl7 pv1) {
        String disposition = pv1.champ(36);
        if (departsParDeces.contains(disposition)) {
            return Optional.of(NatureDeSituation.DECES);
        }
        if (departsEnHebergement.contains(disposition)) {
            return Optional.of(NatureDeSituation.HEBERGEMENT);
        }
        return departsADomicile.contains(disposition) ? Optional.of(NatureDeSituation.RETOUR_A_DOMICILE)
                : Optional.empty();
    }

    private static List<IdentifiantDuPatient> identifiants(SegmentHl7 pid) {
        List<IdentifiantDuPatient> lus = pid.repetitions(3).stream()
                .map(cx -> new IdentifiantDuPatient(pid.composantDe(cx, 1).strip(), pid.composantDe(cx, 4).strip()))
                .filter(identifiant -> !identifiant.valeur().isEmpty() && !identifiant.autorite().isEmpty()).toList();
        if (lus.isEmpty()) {
            throw RefusHl7.erreur(CodeDErreurHl7.CHAMP_REQUIS_ABSENT, "PID",
                    "PID-3 doit porter au moins un identifiant avec son autorité d'attribution (CX-4).");
        }
        return lus;
    }

    /**
     * EVN-6 (survenu), sinon le décès, ou l'admission ou la sortie que dit la visite d'un A01 ou d'un A03, sinon EVN-2,
     * sinon MSH-7. Un transfert ou un congé ne se date pas par PV1-44 : ce serait l'admission, non le geste.
     */
    private static Optional<Instant> survenue(MessageHl7 message, NatureDeSituation nature, ZoneId fuseau) {
        Optional<SegmentHl7> evn = message.premier("EVN");
        return premierLu(fuseau, evn.map(segment -> segment.champ(6)).orElse(""), propre(message, nature),
                evn.map(segment -> segment.champ(2)).orElse(""), message.entete().horodatage());
    }

    private static String propre(MessageHl7 message, NatureDeSituation nature) {
        if (nature == NatureDeSituation.DECES) {
            return message.exiger("PID").champ(29);
        }
        if (!DATES_PAR_LA_VISITE.contains(message.entete().evenement())) {
            return "";
        }
        int champ = nature == NatureDeSituation.HOSPITALISATION ? 44 : 45;
        return message.premier("PV1").map(segment -> segment.champ(champ)).orElse("");
    }

    private static Optional<Instant> premierLu(ZoneId fuseau, String... valeurs) {
        return Arrays.stream(valeurs).filter(valeur -> !valeur.isBlank()).findFirst()
                .flatMap(valeur -> HorodatageHl7.lire(valeur, fuseau, "EVN"));
    }
}
