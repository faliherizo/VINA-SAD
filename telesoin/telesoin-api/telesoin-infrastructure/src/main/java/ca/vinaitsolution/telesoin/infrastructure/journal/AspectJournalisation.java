package ca.vinaitsolution.telesoin.infrastructure.journal;

import ca.vinaitsolution.telesoin.application.journal.EtablissementVise;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.journal.PrecisionAuJournal;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.lang.annotation.Annotation;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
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
 *
 * <p>Un acte de l'exploitation qui désigne un établissement par {@link EtablissementVise} est versé
 * aussi au journal de cet établissement (DYN-SA-09).
 *
 * <p>Un acte réussi dont le résultat est une {@link PrecisionAuJournal} en reçoit la précision (ADR-0083); un acte
 * refusé dont l'exception en est une aussi (ADR-0094 : le verdict de l'antivirus qui a refusé un fichier).
 *
 * <p>Précédence juste au-dessus de la plus basse : la garde de lecture seule des dossiers archivés (ADR-0092)
 * s'exerce sous cet aspect, et son refus est consigné comme tout autre.
 */
@Aspect
@Component
@Order(Ordered.LOWEST_PRECEDENCE - 1)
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
        Object resultat = null;
        try {
            resultat = point.proceed();
            reussi = true;
            return resultat;
        } catch (Throwable echec) {
            resultat = echec;
            throw echec;
        } finally {
            consigner(point, annotation, debut, reussi, resultat);
        }
    }

    private void consigner(ProceedingJoinPoint point, Journalise annotation, Instant debut,
                           boolean reussi, Object resultat) {
        try {
            Optional<ContexteAutorisation> contexte = premierArgumentDeType(point,
                    ContexteAutorisation.class);
            if (contexte.isEmpty()) {
                // Sans contexte d'autorisation, l'acte n'est rattachable ni à un auteur ni à un
                // établissement : le journaliser produirait une ligne ininterprétable.
                return;
            }

            Instant fin = horloge.instant();
            EntreeJournal entree = EntreeJournal.de(
                    contexte.get().etablissement(),
                    contexte.get().identifiantUtilisateur(),
                    contexte.get().roles(),
                    annotation.value(),
                    premierArgumentDeType(point, IdentifiantUsager.class).orElse(null),
                    debut,
                    java.time.Duration.between(debut, fin).toMillis(),
                    reussi);
            if (resultat instanceof PrecisionAuJournal precision) {
                entree = entree.precisee(precision.precisionAuJournal());
            }
            depotJournal.consigner(entree);
            if (reussi) {
                verserALEtablissementVise(point, entree);
            }
        } catch (RuntimeException echecDeJournalisation) {
            JOURNAL_TECHNIQUE.error("Journalisation d'usage impossible pour l'acte {} — l'acte "
                    + "lui-même n'est pas affecté.", annotation.value(), echecDeJournalisation);
        }
    }

    /*
     * DYN-SA-09 — l'acte de l'exploitation est aussi versé au journal de l'établissement visé. Seul
     * un acte réussi l'est : il a alors prouvé que l'établissement existe, et une tentative refusée
     * ne doit pas pouvoir semer des traces sous n'importe quel code saisi. Elle reste au journal de
     * son auteur.
     */
    private void verserALEtablissementVise(ProceedingJoinPoint point, EntreeJournal entree) {
        Optional<IdentifiantEtablissement> vise = etablissementVise(point);
        if (vise.isPresent() && !vise.get().equals(entree.etablissement())) {
            depotJournal.consigner(entree.reproduitePour(vise.get(), UUID.randomUUID()));
        }
    }

    private Optional<IdentifiantEtablissement> etablissementVise(ProceedingJoinPoint point) {
        Annotation[][] annotations = ((MethodSignature) point.getSignature()).getMethod()
                .getParameterAnnotations();
        for (int indice = 0; indice < annotations.length; indice++) {
            if (Arrays.stream(annotations[indice]).anyMatch(EtablissementVise.class::isInstance)
                    && point.getArgs()[indice] instanceof String code) {
                return Optional.of(new IdentifiantEtablissement(code));
            }
        }
        return Optional.empty();
    }

    private Journalise annotationDe(ProceedingJoinPoint point) {
        return ((MethodSignature) point.getSignature())
                .getMethod().getAnnotation(Journalise.class);
    }

    private <T> Optional<T> premierArgumentDeType(ProceedingJoinPoint point, Class<T> type) {
        return Arrays.stream(point.getArgs())
                .filter(type::isInstance)
                .map(type::cast)
                .findFirst();
    }
}
