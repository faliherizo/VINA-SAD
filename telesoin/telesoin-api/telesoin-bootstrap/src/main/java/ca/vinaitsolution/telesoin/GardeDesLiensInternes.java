package ca.vinaitsolution.telesoin;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;

/**
 * Refuse de démarrer une application qui joindrait en clair un service interne de la pile — l'antivirus, le courtier
 * temps réel — quand TLS est exigé (profil {@code prod}; Devis 16.9, ADR-0131).
 *
 * <p>Même principe que la garde du transport vers la base (ADR-0116) : un lien laissé en clair par une variable
 * oubliée ne se découvre pas en production, il empêche le démarrage. Un service non utilisé (hôte vide) n'est pas un
 * lien : il n'est pas examiné.
 */
public class GardeDesLiensInternes implements ApplicationRunner, Ordered {

    /** Un lien vers un service interne : son nom, s'il est utilisé, et s'il est chiffré. */
    public record LienInterne(String service, boolean estUtilise, boolean estChiffre) {

        public LienInterne {
            Objects.requireNonNull(service, "service");
        }

        boolean estEnClair() {
            return estUtilise && !estChiffre;
        }
    }

    private final boolean exige;
    private final List<LienInterne> liens;

    public GardeDesLiensInternes(boolean exige, List<LienInterne> liens) {
        this.exige = exige;
        this.liens = List.copyOf(liens);
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        if (!exige) {
            return;
        }
        String enClair = liens.stream().filter(LienInterne::estEnClair).map(LienInterne::service)
                .collect(Collectors.joining(", "));
        if (!enClair.isEmpty()) {
            throw new IllegalStateException("Lien interne en clair : " + enClair + ". Donnez l'autorité des liens "
                    + "internes (« autorite ») pour le joindre en TLS 1.2 ou plus, certificat et nom vérifiés : "
                    + "l'application refuse de démarrer (Devis 16.9, ADR-0131).");
        }
    }
}
