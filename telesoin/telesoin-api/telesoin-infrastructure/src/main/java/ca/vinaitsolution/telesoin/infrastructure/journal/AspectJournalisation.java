package ca.vinaitsolution.telesoin.infrastructure.journal;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.Optional;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Consigne chaque cas d'utilisation portant {@link Journalise}.
 *
 * <p>Deux garanties tiennent cet aspect :
 *
 * <ul>
 *   <li><strong>Il ne fait jamais échouer l'acte qu'il observe.</strong> Une écriture de journal en
 *       défaut est consignée en erreur technique et s'arrête là. Perdre une ligne de statistique est
 *       regrettable ; empêcher un intervenant de prendre en charge une alerte critique parce que la
 *       table de journal est saturée serait inacceptable ;</li>
 *   <li><strong>Il consigne aussi les échecs.</strong> Un refus d'accès ou une règle métier violée
 *       produit une entrée avec {@code reussi = false} : ces tentatives font partie de la traçabilité
 *       des accès attendue à la section 15 de l'avis.</li>
 * </ul>
 */
@Aspect
@Component
public class AspectJournalisation {

    private static final Logger JOURNAL_TECHNIQUE = LoggerFactory.getLogger(AspectJournalisation.class);

    private final DepotJournal depotJournal;
    private final Clock horloge;

    public AspectJournalisation(DepotJournal depotJournal, Clock horloge) {
        this.depotJournal = depotJournal;
        this.horloge = horloge;
    }

    @Around("@annotation(ca.vinaitsolution.telesoin.application.journal.Journalise)")
    public Object journaliser(ProceedingJoinPoint point) throws Throwable {
        Journalise annotation = annotationDe(point);
        Instant debut = horloge.instant();
        boolean reussi = false;
        try {
            Object resultat = point.proceed();
            reussi = true;
            return resultat;
        } finally {
            consigner(point, annotation, debut, reussi);
        }
    }

    private void consigner(ProceedingJoinPoint point, Journalise annotation, Instant debut,
                           boolean reussi) {
        try {
            Optional<ContexteAutorisation> contexte = premierArgumentDeType(point,
                    ContexteAutorisation.class);
            if (contexte.isEmpty()) {
                // Sans contexte d'autorisation, l'acte n'est rattachable ni à un auteur ni à un
                // établissement : le journaliser produirait une ligne ininterprétable.
                return;
            }

            Instant fin = horloge.instant();
            depotJournal.consigner(EntreeJournal.de(
                    contexte.get().etablissement(),
                    contexte.get().identifiantUtilisateur(),
                    contexte.get().roles(),
                    annotation.value(),
                    premierArgumentDeType(point, IdentifiantUsager.class).orElse(null),
                    debut,
                    java.time.Duration.between(debut, fin).toMillis(),
                    reussi));
        } catch (RuntimeException echecDeJournalisation) {
            JOURNAL_TECHNIQUE.error("Journalisation d'usage impossible pour l'acte {} — l'acte "
                    + "lui-même n'est pas affecté.", annotation.value(), echecDeJournalisation);
        }
    }

    private Journalise annotationDe(ProceedingJoinPoint point) {
        return ((org.aspectj.lang.reflect.MethodSignature) point.getSignature())
                .getMethod().getAnnotation(Journalise.class);
    }

    private <T> Optional<T> premierArgumentDeType(ProceedingJoinPoint point, Class<T> type) {
        return Arrays.stream(point.getArgs())
                .filter(type::isInstance)
                .map(type::cast)
                .findFirst();
    }
}
