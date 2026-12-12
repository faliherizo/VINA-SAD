package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.tournee.OperationDeTerrain;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * La saisie d'un conflit, sous la forme que la réconciliation rejoue (critère 6.9 du Devis, ADR-0084).
 *
 * <p>Le contenu « en clair » se lit, il ne se rejoue pas. Celle-ci garde chaque champ de la saisie, nommé, au
 * format d'un formulaire encodé ({@code cle=valeur&...}) : stable, lisible à l'œil, sans bibliothèque. Un champ
 * absent de la saisie est absent de la forme.
 */
public final class SaisieRejouable {

    private static final String SIGNATAIRE = "signataire";
    private static final String SIGNEE_A = "signeeA";
    private static final String EMPREINTE = "empreinte";
    private static final String POSITION = "position";
    private static final String RELEVEE = "RELEVEE";
    private static final String REPONSE = "reponse.";
    private static final String DOSSIER = "dossier.";
    private static final String DOSSIER_LU_A = "dossierLuA.";
    private static final String SERVICE = "service";
    private static final String LIEU = "lieu";
    private static final String TACHES = "taches";
    private static final String MODE_DE_REALISATION = "modeDeRealisation";

    private SaisieRejouable() {
    }

    /** La forme rejouable de la saisie. */
    public static String encoder(CommandeDeSaisie saisie) {
        Map<String, Object> champs = switch (saisie.operation().nature()) {
            case CONFIRMATION_DE_SERVICE -> champs(saisie.confirmation());
            case NOTE_D_INTERVENTION -> champs(saisie.note());
            case FORMULAIRE -> champs(saisie.formulaire());
        };
        return champs.entrySet().stream().filter(champ -> champ.getValue() != null)
                .map(champ -> URLEncoder.encode(champ.getKey(), StandardCharsets.UTF_8) + "="
                        + URLEncoder.encode(champ.getValue().toString(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
    }

    private static Map<String, Object> champs(SaisieDeConfirmation confirmation) {
        Map<String, Object> champs = new LinkedHashMap<>();
        champs.put("statut", confirmation.statut());
        champs.put("debut", confirmation.debut());
        champs.put("fin", confirmation.fin());
        champs.put("dureeMinutes", confirmation.dureeMinutes());
        champs.put("motif", confirmation.motif());
        champs.put("precision", confirmation.precision());
        champs.put(SERVICE, confirmation.service());
        champs.put(LIEU, confirmation.lieu());
        champs.put(TACHES, confirmation.taches().isEmpty() ? null
                : confirmation.taches().stream().map(UUID::toString).collect(Collectors.joining(",")));
        champs.put(MODE_DE_REALISATION, confirmation.modeDeRealisation());
        PreuveDeTerrain preuve = confirmation.preuve();
        if (preuve != null && preuve.signature() != null) {
            champs.put(SIGNATAIRE, preuve.signature().signataire());
            champs.put("qualite", preuve.signature().qualite());
            champs.put("trace", preuve.signature().trace());
        } else if (preuve != null) {
            // Jamais les coordonnées (ADR-0103) : seulement qu'une position a été relevée, ou pourquoi non.
            champs.put(POSITION, preuve.position().indisponible() == null ? RELEVEE
                    : preuve.position().indisponible());
        }
        return champs;
    }

    private static Map<String, Object> champs(SaisieDeNote note) {
        Map<String, Object> champs = new LinkedHashMap<>();
        champs.put("type", note.type());
        champs.put("resume", note.resume());
        champs.put("dureeMinutes", note.dureeMinutes());
        champs.put("realiseeA", note.realiseeA());
        // ADR-0171 : la signature reste avec la note en conflit, pour que la réconciliation la lise.
        if (note.signature() != null) {
            champs.put(SIGNATAIRE, note.signature().signataire());
            champs.put(SIGNEE_A, note.signature().signeeA());
            champs.put(EMPREINTE, note.signature().empreinte());
        }
        return champs;
    }

    private static Map<String, Object> champs(SaisieDeFormulaire formulaire) {
        Map<String, Object> champs = new LinkedHashMap<>();
        champs.put("code", formulaire.code());
        champs.put("numeroVersion", formulaire.numeroVersion());
        new TreeMap<>(formulaire.reponses()).forEach((question, reponse) -> champs.put(REPONSE + question, reponse));
        new TreeMap<>(formulaire.preremplissages()).forEach((question, emportee) -> {
            champs.put(DOSSIER + question, emportee.valeur());
            champs.put(DOSSIER_LU_A + question, emportee.lueA());
        });
        return champs;
    }

    /**
     * La saisie, relue de sa forme rejouable.
     *
     * @throws RegleMetierViolee si la forme est illisible : la saisie ne peut alors qu'être écartée
     */
    public static CommandeDeSaisie decoder(OperationDeTerrain operation, String forme) {
        try {
            Map<String, String> champs = champs(forme);
            return switch (operation.nature()) {
                case CONFIRMATION_DE_SERVICE -> new CommandeDeSaisie(operation, confirmation(champs), null);
                case NOTE_D_INTERVENTION -> new CommandeDeSaisie(operation, null, note(champs));
                case FORMULAIRE -> new CommandeDeSaisie(operation, null, null, formulaire(champs));
            };
        } catch (RuntimeException illisible) {
            throw new RegleMetierViolee("refus.application.tournee.saisie-conservee-relit-peut-etre-ecartee",
                    "La saisie conservée ne se relit pas : elle ne peut qu'être écartée.");
        }
    }

    private static SaisieDeNote note(Map<String, String> champs) {
        SignatureDeTerrain signature = champs.containsKey(EMPREINTE) ? new SignatureDeTerrain(champs.get(SIGNATAIRE),
                lu(champs, SIGNEE_A, Instant::parse), champs.get(EMPREINTE)) : null;
        return new SaisieDeNote(lu(champs, "type", UUID::fromString), champs.get("resume"),
                Integer.parseInt(champs.get("dureeMinutes")), lu(champs, "realiseeA", Instant::parse), signature);
    }

    private static SaisieDeConfirmation confirmation(Map<String, String> champs) {
        return new SaisieDeConfirmation(lu(champs, "statut", UUID::fromString), lu(champs, "debut", LocalDateTime::parse),
                lu(champs, "fin", LocalDateTime::parse), lu(champs, "dureeMinutes", Integer::valueOf),
                lu(champs, "motif", UUID::fromString), champs.get("precision"), preuve(champs),
                lu(champs, SERVICE, UUID::fromString), champs.get(LIEU), taches(champs.get(TACHES)),
                lu(champs, MODE_DE_REALISATION, UUID::fromString));
    }

    private static List<UUID> taches(String taches) {
        return taches == null ? List.of() : Arrays.stream(taches.split(",")).map(UUID::fromString).toList();
    }

    private static PreuveDeTerrain preuve(Map<String, String> champs) {
        if (champs.containsKey(SIGNATAIRE)) {
            return new PreuveDeTerrain(new PreuveDeTerrain.Signature(champs.get(SIGNATAIRE), champs.get("qualite"),
                    champs.get("trace")), null);
        }
        String position = champs.get(POSITION);
        return position == null ? null : new PreuveDeTerrain(null, new PreuveDeTerrain.Position(null, null, null,
                RELEVEE.equals(position) ? null : position));
    }

    private static SaisieDeFormulaire formulaire(Map<String, String> champs) {
        Map<String, String> reponses = new LinkedHashMap<>();
        Map<String, SaisieDeFormulaire.ValeurEmportee> emportees = new LinkedHashMap<>();
        champs.forEach((cle, valeur) -> {
            if (cle.startsWith(REPONSE)) {
                reponses.put(cle.substring(REPONSE.length()), valeur);
            } else if (cle.startsWith(DOSSIER)) {
                String question = cle.substring(DOSSIER.length());
                emportees.put(question, new SaisieDeFormulaire.ValeurEmportee(valeur,
                        lu(champs, DOSSIER_LU_A + question, Instant::parse)));
            }
        });
        return new SaisieDeFormulaire(champs.get("code"), Integer.parseInt(champs.get("numeroVersion")), reponses,
                emportees);
    }

    private static Map<String, String> champs(String forme) {
        Map<String, String> champs = new LinkedHashMap<>();
        for (String champ : forme.split("&")) {
            int egal = champ.indexOf('=');
            champs.put(URLDecoder.decode(champ.substring(0, egal), StandardCharsets.UTF_8),
                    URLDecoder.decode(champ.substring(egal + 1), StandardCharsets.UTF_8));
        }
        return champs;
    }

    private static <T> T lu(Map<String, String> champs, String nom, Function<String, T> lecture) {
        String valeur = champs.get(nom);
        return valeur == null ? null : lecture.apply(valeur);
    }
}
