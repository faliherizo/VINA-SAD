package ca.vinaitsolution.telesoin.infrastructure.conservation;

import ca.vinaitsolution.telesoin.application.conservation.GardeDesDossiersArchives;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Applique la lecture seule des dossiers archivés (Devis 16.19, ADR-0092) à tout cas d'utilisation qui désigne un
 * usager.
 *
 * <p>Point d'application : toute méthode de la couche application qui porte {@link Journalise} — c'est-à-dire
 * qui déclare son acte (ADR-0031) — et reçoit un {@link ContexteAutorisation} et un {@link IdentifiantUsager}.
 * L'acte dit s'il écrit; le contexte, l'établissement; l'identifiant, le dossier. La garde n'a donc à être
 * recopiée dans aucun cas d'utilisation, et un cas ajouté demain est gardé sans qu'on y pense :
 * {@code LectureSeuleDesArchivesArchitectureTest} vérifie que tout cas d'utilisation qui désigne un usager
 * déclare son acte.
 *
 * <p>Précédence la plus basse : la garde s'exerce au plus près du cas d'utilisation, sous la journalisation —
 * une écriture refusée sur un dossier archivé laisse sa trace au journal, comme tout refus.
 */
@Aspect
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
public class AspectLectureSeuleDesArchives {

    private final GardeDesDossiersArchives garde;

    public AspectLectureSeuleDesArchives(GardeDesDossiersArchives garde) {
        this.garde = garde;
    }

    @Before("within(ca.vinaitsolution.telesoin.application..*) && @annotation(journalise)")
    public void exigerModifiable(JoinPoint point, Journalise journalise) {
        ContexteAutorisation contexte = null;
        IdentifiantUsager usager = null;
        for (Object argument : point.getArgs()) {
            if (argument instanceof ContexteAutorisation recu && contexte == null) {
                contexte = recu;
            } else if (argument instanceof IdentifiantUsager recu && usager == null) {
                usager = recu;
            }
        }
        if (contexte != null && usager != null) {
            garde.exigerModifiable(journalise.value(), contexte.etablissement(), usager);
        }
    }
}
