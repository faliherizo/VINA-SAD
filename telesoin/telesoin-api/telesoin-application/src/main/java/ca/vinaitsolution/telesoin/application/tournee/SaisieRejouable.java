package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.tournee.NatureDOperation;
import ca.vinaitsolution.telesoin.domain.tournee.OperationDeTerrain;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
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

    private SaisieRejouable() {
    }

    /** La forme rejouable de la saisie. */
    public static String encoder(CommandeDeSaisie saisie) {
        Map<String, Object> champs = new LinkedHashMap<>();
        if (saisie.confirmation() != null) {
            SaisieDeConfirmation confirmation = saisie.confirmation();
            champs.put("statut", confirmation.statut());
            champs.put("debut", confirmation.debut());
            champs.put("fin", confirmation.fin());
            champs.put("dureeMinutes", confirmation.dureeMinutes());
            champs.put("motif", confirmation.motif());
            champs.put("precision", confirmation.precision());
        } else {
            SaisieDeNote note = saisie.note();
            champs.put("type", note.type());
            champs.put("resume", note.resume());
            champs.put("dureeMinutes", note.dureeMinutes());
            champs.put("realiseeA", note.realiseeA());
        }
        return champs.entrySet().stream().filter(champ -> champ.getValue() != null)
                .map(champ -> champ.getKey() + "=" + URLEncoder.encode(champ.getValue().toString(),
                        StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
    }

    /**
     * La saisie, relue de sa forme rejouable.
     *
     * @throws RegleMetierViolee si la forme est illisible : la saisie ne peut alors qu'être écartée
     */
    public static CommandeDeSaisie decoder(OperationDeTerrain operation, String forme) {
        try {
            Map<String, String> champs = champs(forme);
            if (operation.nature() == NatureDOperation.CONFIRMATION_DE_SERVICE) {
                return new CommandeDeSaisie(operation, new SaisieDeConfirmation(lu(champs, "statut", UUID::fromString),
                        lu(champs, "debut", LocalDateTime::parse), lu(champs, "fin", LocalDateTime::parse),
                        lu(champs, "dureeMinutes", Integer::valueOf), lu(champs, "motif", UUID::fromString),
                        champs.get("precision")), null);
            }
            return new CommandeDeSaisie(operation, null, new SaisieDeNote(lu(champs, "type", UUID::fromString),
                    champs.get("resume"), Integer.parseInt(champs.get("dureeMinutes")),
                    lu(champs, "realiseeA", Instant::parse)));
        } catch (RuntimeException illisible) {
            throw new RegleMetierViolee("La saisie conservée ne se relit pas : elle ne peut qu'être écartée.");
        }
    }

    private static Map<String, String> champs(String forme) {
        Map<String, String> champs = new LinkedHashMap<>();
        for (String champ : forme.split("&")) {
            int egal = champ.indexOf('=');
            champs.put(champ.substring(0, egal), URLDecoder.decode(champ.substring(egal + 1), StandardCharsets.UTF_8));
        }
        return champs;
    }

    private static <T> T lu(Map<String, String> champs, String nom, Function<String, T> lecture) {
        String valeur = champs.get(nom);
        return valeur == null ? null : lecture.apply(valeur);
    }
}
