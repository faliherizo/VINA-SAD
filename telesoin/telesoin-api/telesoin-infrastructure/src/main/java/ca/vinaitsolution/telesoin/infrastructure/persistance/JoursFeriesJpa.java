package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.JoursFeries;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotJoursFeries;
import ca.vinaitsolution.telesoin.domain.plateforme.JourFerie;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.transaction.annotation.Transactional;

/**
 * Jours fériés du contrat (Liquibase 244; ADR-0192, ADR-0229), communs à la plateforme : ni établissement, ni
 * cloisonnement.
 *
 * <p>Le même adaptateur sert l'administration de la liste et sa lecture par les calendriers du soutien et des travaux.
 * Ceux-ci la consultent jour par jour en comptant un délai : la liste est donc relevée en mémoire et relue au plus tard
 * après {@code validite}. Une inscription ou un retrait la fait relire aussitôt sur l'instance qui l'a reçu; les autres
 * instances la relisent à l'échéance (ADR-0191 : la base est le seul état partagé).
 */
public class JoursFeriesJpa implements DepotJoursFeries, JoursFeries {

    private final JoursFeriesRepository jours;
    private final Clock horloge;
    private final Duration validite;
    private volatile Releve releve;

    private record Releve(Set<LocalDate> dates, Instant valableJusquA) {
    }

    public JoursFeriesJpa(JoursFeriesRepository jours, Clock horloge, Duration validite) {
        this.jours = jours;
        this.horloge = horloge;
        this.validite = validite;
    }

    @Override
    public Set<LocalDate> dates() {
        Releve courant = releve;
        Instant maintenant = horloge.instant();
        if (courant == null || !maintenant.isBefore(courant.valableJusquA())) {
            courant = new Releve(Set.copyOf(jours.jours()), maintenant.plus(validite));
            releve = courant;
        }
        return courant.dates();
    }

    @Override
    @Transactional(readOnly = true)
    public List<JourFerie> tous() {
        return jours.findAllByOrderByJourAsc().stream().map(JourFerieJpa::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<JourFerie> le(LocalDate jour) {
        return jours.findById(jour).map(JourFerieJpa::versDomaine);
    }

    /** Un jour déjà inscrit est refusé par la clé primaire, à l'écriture même. */
    @Override
    @Transactional
    public void inscrire(JourFerie jourFerie) {
        jours.saveAndFlush(JourFerieJpa.de(jourFerie));
        releve = null;
    }

    /** Retirer un jour absent ne change rien. */
    @Override
    @Transactional
    public void retirer(LocalDate jour) {
        jours.deleteById(jour);
        releve = null;
    }
}
