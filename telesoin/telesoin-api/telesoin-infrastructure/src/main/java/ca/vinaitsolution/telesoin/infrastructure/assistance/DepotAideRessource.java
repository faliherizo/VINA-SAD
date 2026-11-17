package ca.vinaitsolution.telesoin.infrastructure.assistance;

import ca.vinaitsolution.telesoin.domain.assistance.DepotAide;
import ca.vinaitsolution.telesoin.domain.assistance.SectionDAide;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.StreamSupport;

/**
 * Mode d'emploi lu depuis une ressource, au démarrage.
 *
 * <p>Le corpus est une donnée, non du code : il se relit, se corrige et se traduit sans
 * recompilation, et une équipe clinique peut en proposer une correction sans ouvrir un fichier
 * Java. Il vivait auparavant dans le composant qui l'affiche — ce qui allait tant que rien d'autre
 * ne le lisait.
 *
 * <p>Chargé une fois : le fichier ne change pas en cours d'exécution, et le relire à chaque question
 * ferait payer une lecture disque pour rien.
 *
 * <p><strong>Un corpus illisible fait échouer le démarrage.</strong> Le repli sur un mode d'emploi
 * vide serait pire : l'écran d'aide s'ouvrirait sur rien, et le guide répondrait « je ne trouve pas »
 * à tout — deux symptômes que l'on mettrait des jours à rattacher à leur cause.
 */
public class DepotAideRessource implements DepotAide {

    private static final String CHEMIN = "/aide/corpus.json";

    private final List<SectionDAide> sections;

    public DepotAideRessource(ObjectMapper lecteur) {
        this.sections = List.copyOf(lire(lecteur));
    }

    @Override
    public List<SectionDAide> sections() {
        return sections;
    }

    private static List<SectionDAide> lire(ObjectMapper lecteur) {
        try (InputStream flux = DepotAideRessource.class.getResourceAsStream(CHEMIN)) {
            if (flux == null) {
                throw new IllegalStateException("Mode d'emploi introuvable : " + CHEMIN);
            }
            JsonNode corpus = lecteur.readTree(flux);
            List<SectionDAide> lues = new ArrayList<>();

            for (JsonNode guide : corpus.path("guides")) {
                /*
                 * Une section par guide, non une par étape.
                 *
                 * Découper à l'étape produirait des fragments qui ne se comprennent pas seuls —
                 * « Ouvrir son épisode de suivi » ne veut rien dire sans ce qui précède — et un
                 * guide automatisé citerait alors une étape sans son contexte, ce qui est la
                 * manière la plus discrète de faire dire au mode d'emploi le contraire de ce qu'il
                 * dit.
                 */
                StringBuilder contenu = new StringBuilder();
                for (JsonNode etape : guide.path("etapes")) {
                    contenu.append(etape.path("titre").asText())
                            .append(" — ")
                            .append(etape.path("texte").asText())
                            .append('\n');
                }
                lues.add(new SectionDAide(
                        guide.path("titre").asText(),
                        guide.path("pourQui").asText(""),
                        roles(guide.path("roles")),
                        contenu.toString().strip()));
            }

            for (JsonNode question : corpus.path("questions")) {
                // Les questions courantes ne portent aucun rôle : elles valent pour tout le monde.
                lues.add(new SectionDAide(question.path("question").asText(), "Tout le monde",
                        List.of(), question.path("reponse").asText()));
            }

            if (lues.isEmpty()) {
                throw new IllegalStateException("Mode d'emploi vide : " + CHEMIN);
            }
            return lues;
        } catch (IOException erreur) {
            throw new IllegalStateException("Mode d'emploi illisible : " + CHEMIN, erreur);
        }
    }

    private static List<Role> roles(JsonNode noeud) {
        return StreamSupport.stream(noeud.spliterator(), false)
                .map(valeur -> Role.valueOf(valeur.asText()))
                .toList();
    }
}
