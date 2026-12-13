package ca.vinaitsolution.telesoin.domain.communication.sonnerie;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Ce que la poussée dit à l'appareil (US-634, ADR-0251) : un appel sonne ou ne sonne plus, en vidéo ou non, jusqu'à
 * quand. <strong>Aucun contenu clinique</strong> : ni nom, ni nature de l'appel, ni dossier — la charge utile transite
 * par Apple ou Google, et l'écran verrouillé l'afficherait. L'application relit l'appel auprès du serveur, sous la
 * session de la personne, avant d'en montrer quoi que ce soit.
 */
public record SignalDeSonnerie(UUID appel, Geste geste, boolean avecVideo, Instant expireA) {

    /** Sonner, ou cesser de sonner. */
    public enum Geste { SONNER, TAIRE }

    public SignalDeSonnerie {
        if (appel == null || geste == null || expireA == null) {
            throw new RegleMetierViolee("refus.domaine.communication.signal-de-sonnerie-incomplet",
                    "Un signal de sonnerie nomme son appel, son geste et son échéance.");
        }
    }

    /** La charge utile, identique sur toutes les voies, dans un ordre stable. */
    public Map<String, String> chargeUtile() {
        Map<String, String> charge = new LinkedHashMap<>();
        charge.put("type", "appel");
        charge.put("appel", appel.toString());
        charge.put("geste", geste.name());
        charge.put("video", avecVideo ? "oui" : "non");
        charge.put("expireA", expireA.toString());
        return charge;
    }

    /** Le temps qui reste avant l'échéance, jamais négatif : une poussée périmée ne doit plus sonner. */
    public Duration resteA(Instant maintenant) {
        Duration reste = Duration.between(maintenant, expireA);
        return reste.isNegative() ? Duration.ZERO : reste;
    }

    public boolean sonne() {
        return geste == Geste.SONNER;
    }
}
