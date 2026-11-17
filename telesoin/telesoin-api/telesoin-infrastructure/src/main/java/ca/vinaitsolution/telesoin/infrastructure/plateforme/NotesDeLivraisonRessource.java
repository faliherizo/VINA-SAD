package ca.vinaitsolution.telesoin.infrastructure.plateforme;

import ca.vinaitsolution.telesoin.domain.plateforme.DepotNotesDeLivraison;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeLivraison;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.StreamSupport;

/**
 * FONC-S12 — notes de livraison tenues dans le dépôt ({@code livraison/notes-de-livraison.json}).
 *
 * <p>Le fichier est la source : chaque note y nomme le commit qui l'a livrée, et
 * {@code NotesDeLivraisonFidelesALHistoriqueTest} confronte chaque note à l'historique git — une
 * note dont le commit n'existe pas, ou dont le titre diffère du message du commit, fait échouer la
 * construction. Rien n'y est donc écrit qui ne se vérifie.
 *
 * <p>Lu une fois, au démarrage; un fichier illisible ou une note mal formée empêche le démarrage,
 * comme le mode d'emploi : un écran « Nouveautés » vide passerait pour « rien de neuf ».
 */
public class NotesDeLivraisonRessource implements DepotNotesDeLivraison {

    public static final String CHEMIN = "/livraison/notes-de-livraison.json";

    private final List<NoteDeLivraison> notes;

    /** @throws IOException fichier présent mais illisible : le démarrage doit échouer. */
    public NotesDeLivraisonRessource(ObjectMapper lecteur, String chemin) throws IOException {
        this.notes = List.copyOf(lire(lecteur, chemin));
    }

    @Override
    public List<NoteDeLivraison> toutes() {
        return notes;
    }

    private static List<NoteDeLivraison> lire(ObjectMapper lecteur, String chemin) throws IOException {
        try (InputStream flux = NotesDeLivraisonRessource.class.getResourceAsStream(chemin)) {
            if (flux == null) {
                throw new IllegalStateException("Notes de livraison introuvables : " + chemin);
            }
            List<NoteDeLivraison> lues = new ArrayList<>();
            for (JsonNode note : lecteur.readTree(flux).path("notes")) {
                lues.add(new NoteDeLivraison(LocalDate.parse(note.path("date").asText()),
                        note.path("commit").asText(), note.path("titre").asText(),
                        StreamSupport.stream(note.path("references").spliterator(), false)
                                .map(JsonNode::asText).toList()));
            }
            if (lues.isEmpty()) {
                throw new IllegalStateException("Notes de livraison vides : " + chemin);
            }
            return lues;
        }
    }
}
