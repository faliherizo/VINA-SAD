package ca.vinaitsolution.telesoin.infrastructure.notification;

import ca.vinaitsolution.telesoin.domain.notification.Canal;
import ca.vinaitsolution.telesoin.domain.notification.CanalDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.DepotJetonsDAppareil;
import ca.vinaitsolution.telesoin.domain.notification.EtatDuRecu;
import ca.vinaitsolution.telesoin.domain.notification.JetonDAppareil;
import ca.vinaitsolution.telesoin.domain.notification.NotificationPoussee;
import ca.vinaitsolution.telesoin.domain.notification.PasserelleDesRecus;
import ca.vinaitsolution.telesoin.domain.notification.RecuAttendu;
import ca.vinaitsolution.telesoin.domain.notification.ResultatDeLivraison;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Le canal mobile par la passerelle Expo Push (ADR-0095), au format public de {@code POST /--/api/v2/push/send} :
 * un message par appareil enregistré du destinataire, portant le titre, le corps et l'écran à ouvrir du sujet — rien
 * d'autre. La passerelle relaie à APNs et à FCM avec les identifiants que l'organisme lui confie.
 *
 * <p>Ses réponses se traduisent ainsi : un appareil accepté suffit à livrer; {@code DeviceNotRegistered} retire le
 * jeton et ne se reprend pas; un statut 429 ou 5xx, {@code MessageRateExceeded} ou une passerelle injoignable se
 * reprennent; tout autre refus est définitif. Éprouvé contre un simulateur fidèle au contrat public.
 *
 * <p>Accepter n'est pas remettre (ADR-0109) : chaque appareil accepté rend un ticket, livré avec le résultat pour
 * être relu plus tard par {@code POST /--/api/v2/push/getReceipts} — {@code {"ids":[…]}} en entrée,
 * {@code {"data":{ticket:{"status":"ok"}|{"status":"error","details":{"error":…}}}}} en sortie, un ticket absent
 * n'étant pas encore prêt. Une passerelle injoignable ou qui refuse la requête ne rend rien.
 */
public class CanalExpoPush implements CanalDeNotification, PasserelleDesRecus {

    static final String CHEMIN = "/--/api/v2/push/send";
    static final String CHEMIN_DES_RECUS = "/--/api/v2/push/getReceipts";
    /* La passerelle relit au plus mille reçus par requête. */
    static final int RECUS_PAR_REQUETE = 1000;
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final Duration DELAI = Duration.ofSeconds(10);

    private final URI adresse;
    private final Optional<String> jetonDAcces;
    private final HttpClient client;
    private final DepotJetonsDAppareil appareils;

    /**
     * @param jetonDAcces jeton d'accès de la passerelle, si l'organisme active la sécurité renforcée des envois
     */
    public CanalExpoPush(URI adresse, Optional<String> jetonDAcces, HttpClient client, DepotJetonsDAppareil appareils) {
        this.adresse = adresse;
        this.jetonDAcces = jetonDAcces;
        this.client = client;
        this.appareils = appareils;
    }

    @Override
    public Canal canal() {
        return Canal.MOBILE;
    }

    @Override
    public ResultatDeLivraison livrer(NotificationPoussee notification) {
        List<JetonDAppareil> jetons = appareils.deLUtilisateur(notification.etablissement(),
                notification.destinataire());
        if (jetons.isEmpty()) {
            return new ResultatDeLivraison.EchecDefinitif("Aucun appareil enregistré pour ce destinataire.");
        }
        try {
            HttpResponse<String> reponse = client.send(requete(notification, jetons),
                    HttpResponse.BodyHandlers.ofString());
            return interpreter(reponse, notification, jetons);
        } catch (IOException | JacksonException echec) {
            return new ResultatDeLivraison.EchecTemporaire("Passerelle Expo injoignable.");
        } catch (InterruptedException interrompu) {
            Thread.currentThread().interrupt();
            return new ResultatDeLivraison.EchecTemporaire("Envoi interrompu.");
        }
    }

    private HttpRequest requete(NotificationPoussee notification, List<JetonDAppareil> jetons) {
        ArrayNode messages = JSON.createArrayNode();
        jetons.forEach(jeton -> messages.add(message(notification, jeton.jeton())));
        return poster(CHEMIN, messages.toString());
    }

    private HttpRequest poster(String chemin, String corps) {
        HttpRequest.Builder requete = HttpRequest.newBuilder(adresse.resolve(chemin)).timeout(DELAI)
                .header("Accept", "application/json").header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(corps));
        jetonDAcces.ifPresent(jeton -> requete.header("Authorization", "Bearer " + jeton));
        return requete.build();
    }

    @Override
    public Optional<Map<String, EtatDuRecu>> relire(List<String> tickets) {
        if (tickets.isEmpty()) {
            return Optional.of(Map.of());
        }
        if (tickets.size() > RECUS_PAR_REQUETE) {
            return Optional.empty();
        }
        ObjectNode corps = JSON.createObjectNode();
        tickets.forEach(corps.putArray("ids")::add);
        try {
            HttpResponse<String> reponse = client.send(poster(CHEMIN_DES_RECUS, corps.toString()),
                    HttpResponse.BodyHandlers.ofString());
            return reponse.statusCode() == 200 ? Optional.of(etats(JSON.readTree(reponse.body()).path("data")))
                    : Optional.empty();
        } catch (IOException | JacksonException echec) {
            return Optional.empty();
        } catch (InterruptedException interrompu) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        }
    }

    /** L'état de chaque reçu rendu; une entrée sans statut reconnu n'est pas encore un reçu. */
    private static Map<String, EtatDuRecu> etats(JsonNode recus) {
        Map<String, EtatDuRecu> etats = new HashMap<>();
        recus.properties().forEach(entree -> {
            String statut = entree.getValue().path("status").asString();
            if ("ok".equals(statut)) {
                etats.put(entree.getKey(), new EtatDuRecu.Remis());
            } else if ("error".equals(statut)) {
                etats.put(entree.getKey(), new EtatDuRecu.Refuse(entree.getValue().path("details").path("error")
                        .asString()));
            }
        });
        return etats;
    }

    /** Le message d'un appareil : le texte du sujet et l'écran à ouvrir, sans nom ni renseignement de santé. */
    static ObjectNode message(NotificationPoussee notification, String jeton) {
        ObjectNode message = JSON.createObjectNode().put("to", jeton).put("title", notification.titre())
                .put("body", notification.corps()).put("sound", "default").put("priority", "high");
        message.putObject("data").put("sujet", notification.sujet().name()).put("lien", notification.lien());
        return message;
    }

    private ResultatDeLivraison interpreter(HttpResponse<String> reponse, NotificationPoussee notification,
                                            List<JetonDAppareil> jetons) throws IOException {
        int statut = reponse.statusCode();
        if (statut == 429 || statut >= 500) {
            return new ResultatDeLivraison.EchecTemporaire("Passerelle Expo : statut " + statut + ".");
        }
        if (statut != 200) {
            return new ResultatDeLivraison.EchecDefinitif("Passerelle Expo : requête refusée, statut " + statut + ".");
        }
        JsonNode recus = JSON.readTree(reponse.body()).path("data");
        Bilan bilan = new Bilan();
        for (int rang = 0; rang < jetons.size(); rang++) {
            String jeton = jetons.get(rang).jeton();
            if (bilan.compter(recus.path(rang), jeton)) {
                appareils.retirer(notification.etablissement(), jeton);
            }
        }
        return bilan.resultat();
    }

    /** Le décompte des réponses de la passerelle, un appareil à la fois. */
    private static final class Bilan {

        private static final String PERIME = "DeviceNotRegistered";
        private static final String SATURE = "MessageRateExceeded";

        private final List<RecuAttendu> recus = new ArrayList<>();
        private int acceptes;
        private int retires;
        private int aReprendre;
        private String refus = "";

        /** Compte la réponse d'un appareil; vrai si son jeton est périmé et doit être retiré. */
        boolean compter(JsonNode recu, String jeton) {
            if ("ok".equals(recu.path("status").asString())) {
                acceptes++;
                String ticket = recu.path("id").asString();
                if (!ticket.isBlank() && ticket.length() <= 100) {
                    recus.add(new RecuAttendu(ticket, jeton));
                }
                return false;
            }
            String erreur = recu.path("details").path("error").asString(recu.isMissingNode() ? "ReponseAbsente" : "");
            if (PERIME.equals(erreur)) {
                retires++;
                return true;
            }
            if (SATURE.equals(erreur) || recu.isMissingNode()) {
                aReprendre++;
            }
            refus = erreur;
            return false;
        }

        ResultatDeLivraison resultat() {
            String detail = "Passerelle Expo : %d accepté(s), %d jeton(s) périmé(s) retiré(s)%s.".formatted(acceptes,
                    retires, refus.isEmpty() ? "" : ", refus " + refus);
            if (acceptes > 0) {
                return new ResultatDeLivraison.Livree(detail, recus);
            }
            return aReprendre > 0 ? new ResultatDeLivraison.EchecTemporaire(detail)
                    : new ResultatDeLivraison.EchecDefinitif(detail);
        }
    }
}
