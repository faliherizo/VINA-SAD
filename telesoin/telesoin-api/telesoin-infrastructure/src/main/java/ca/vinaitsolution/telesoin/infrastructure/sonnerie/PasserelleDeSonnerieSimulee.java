package ca.vinaitsolution.telesoin.infrastructure.sonnerie;

import ca.vinaitsolution.telesoin.domain.communication.sonnerie.IssueDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.JetonDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.PasserelleDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.SignalDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.VoieDeSonnerie;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Bac à sable d'une voie de sonnerie (US-634, ADR-0251) : en développement, en démonstration et dans les essais, la
 * poussée est consignée en mémoire au lieu de partir chez Apple ou Google — aucun service externe n'est appelé, aucun
 * compte n'est exigé. Bornée : les plus anciennes poussées s'effacent au-delà de {@link #CAPACITE}.
 *
 * <p>Un jeton dont la valeur commence par {@link #PREFIXE_PERIME} est répondu périmé, comme le ferait la voie réelle
 * pour un appareil désinstallé : les essais de bout en bout éprouvent ainsi le retrait sans compte réel.
 */
public class PasserelleDeSonnerieSimulee implements PasserelleDeSonnerie {

    public static final int CAPACITE = 200;
    public static final String PREFIXE_PERIME = "perime";

    /** Une poussée consignée. */
    public record Poussee(JetonDeSonnerie jeton, SignalDeSonnerie signal) {
    }

    private final VoieDeSonnerie voie;
    private final Deque<Poussee> poussees = new ArrayDeque<>();

    public PasserelleDeSonnerieSimulee(VoieDeSonnerie voie) {
        this.voie = voie;
    }

    @Override
    public VoieDeSonnerie voie() {
        return voie;
    }

    @Override
    public synchronized IssueDeSonnerie pousser(JetonDeSonnerie jeton, SignalDeSonnerie signal) {
        if (jeton.valeur().startsWith(PREFIXE_PERIME)) {
            return new IssueDeSonnerie.JetonPerime("Bac à sable : appareil désinscrit.");
        }
        if (poussees.size() == CAPACITE) {
            poussees.removeFirst();
        }
        poussees.addLast(new Poussee(jeton, signal));
        return new IssueDeSonnerie.Remise();
    }

    /** Les poussées consignées, de la plus ancienne à la plus récente. */
    public synchronized List<Poussee> poussees() {
        return List.copyOf(poussees);
    }
}
