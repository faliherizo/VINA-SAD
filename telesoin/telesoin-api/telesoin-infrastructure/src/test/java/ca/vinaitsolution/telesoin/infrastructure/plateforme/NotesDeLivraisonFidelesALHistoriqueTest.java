package ca.vinaitsolution.telesoin.infrastructure.plateforme;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeLivraison;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * FONC-S12 — aucune note de livraison n'est inventée.
 *
 * <p>Chaque note est confrontée au commit qu'elle nomme : il doit exister, porter la même date et
 * exactement le même titre, et chaque référence de la note doit figurer dans ce titre. Une note
 * rédigée à la main pour embellir une livraison échoue ici.
 *
 * <p>L'essai ne s'exécute qu'avec git et l'historique du dépôt — c'est le cas du poste et de
 * l'intégration continue; la construction de l'image Docker, qui ne copie pas {@code .git}, saute
 * les essais.
 */
@DisplayName("Notes de livraison fidèles à l'historique git (FONC-S12)")
class NotesDeLivraisonFidelesALHistoriqueTest {

    private static String git(String... arguments) throws IOException, InterruptedException {
        List<String> commande = new ArrayList<>(List.of("git"));
        commande.addAll(List.of(arguments));
        Process processus = new ProcessBuilder(commande).redirectErrorStream(true).start();
        String sortie = new String(processus.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
        return processus.waitFor() == 0 ? sortie : null;
    }

    @Test
    @DisplayName("chaque note reprend la date, le titre et les références d'un commit réel")
    void fideles() throws Exception {
        Assumptions.assumeTrue(git("rev-parse", "--git-dir") != null, "historique git indisponible");
        List<NoteDeLivraison> notes = new NotesDeLivraisonRessource(JsonMapper.builderWithJackson2Defaults().build(), NotesDeLivraisonRessource.CHEMIN)
                .toutes();
        List<String> ecarts = new ArrayList<>();

        for (NoteDeLivraison note : notes) {
            String commit = git("log", "-1", "--format=%ad%x09%s", "--date=short", note.commit() + "^{commit}");
            String attendu = note.date() + "\t" + note.titre();
            if (!attendu.equals(commit)) {
                ecarts.add("%s : note « %s », historique « %s »".formatted(note.commit(), attendu, commit));
            }
            note.references().stream().filter(reference -> !note.titre().contains(reference))
                    .forEach(reference -> ecarts.add("%s : référence %s absente du titre".formatted(note.commit(), reference)));
        }

        assertThat(ecarts).as("notes qui ne correspondent pas à l'historique").isEmpty();
    }
}
