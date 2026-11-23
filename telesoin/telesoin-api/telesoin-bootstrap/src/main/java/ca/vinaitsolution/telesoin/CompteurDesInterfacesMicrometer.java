package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.domain.interfacage.CompteurDesInterfaces;
import ca.vinaitsolution.telesoin.domain.interfacage.StatutDeMessage;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.Arrays;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Les traitements des interfaces comptés pour la supervision (critère 19.6, ADR-0063) : {@code
 * telesoin_interfaces_messages_total} par flux et statut, et {@code telesoin_interfaces_indisponibilites_total} par
 * flux, {@code telesoin_interfaces_pannes_total} par flux. Les règles d'alerte (outils/supervision) alertent sur une
 * erreur, un rejet, une panne ou une indisponibilité. Le journal technique décrit une panne par sa nature et le lieu
 * du code où elle est née — jamais par son message, qui peut nommer un usager.
 */
public class CompteurDesInterfacesMicrometer implements CompteurDesInterfaces {

    private static final Logger JOURNAL = LoggerFactory.getLogger(CompteurDesInterfacesMicrometer.class);

    private final MeterRegistry registre;

    public CompteurDesInterfacesMicrometer(MeterRegistry registre) {
        this.registre = registre;
    }

    @Override
    public void compter(String flux, StatutDeMessage statut) {
        registre.counter("telesoin.interfaces.messages", "flux", flux, "statut", statut.name()).increment();
    }

    @Override
    public void indisponible(String flux, RuntimeException cause) {
        registre.counter("telesoin.interfaces.indisponibilites", "flux", flux).increment();
        JOURNAL.error("Flux HL7 « {} » : réception impossible ({}), l'émetteur réémettra.", flux, lieu(cause));
    }

    @Override
    public void panne(String flux, RuntimeException panne) {
        registre.counter("telesoin.interfaces.pannes", "flux", flux).increment();
        JOURNAL.error("Flux HL7 « {} » : traitement en panne ({}), message conservé en erreur.", flux, lieu(panne));
    }

    /** La nature de la panne et les premiers lieux du code où elle est née, sans son message. */
    static String lieu(Throwable panne) {
        Throwable cause = panne;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        return cause.getClass().getName() + " à " + Arrays.stream(cause.getStackTrace()).limit(3)
                .map(StackTraceElement::toString).reduce((premier, suivant) -> premier + " < " + suivant).orElse("?");
    }
}
