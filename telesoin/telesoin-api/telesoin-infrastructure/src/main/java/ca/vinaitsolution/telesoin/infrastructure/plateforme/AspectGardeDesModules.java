package ca.vinaitsolution.telesoin.infrastructure.plateforme;

import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Applique la garde des modules à tout cas d'utilisation appelé au nom d'une personne (US-104).
 *
 * <p>Point d'application : toute méthode publique de la couche application dont le premier
 * argument est un {@link ContexteAutorisation}. C'est la signature de chaque cas d'utilisation
 * déclenché par une personne; la garde n'a donc pas à être recopiée dans chacun d'eux, et un cas
 * d'utilisation ajouté demain est gardé sans qu'on y pense.
 *
 * <p>Le contexte {@code plateforme} est exclu : module socle, toujours actif — et c'est lui qui
 * porte la garde, qui se garderait elle-même sans fin.
 *
 * <p>Précédence haute : un module inactif est refusé avant tout autre travail, journalisation
 * comprise — l'appel n'a, pour l'établissement, pas d'objet.
 */
@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class AspectGardeDesModules {

    private final GardeDesModules garde;

    public AspectGardeDesModules(GardeDesModules garde) {
        this.garde = garde;
    }

    @Before("within(ca.vinaitsolution.telesoin.application..*) "
            + "&& !within(ca.vinaitsolution.telesoin.application.plateforme..*) "
            + "&& execution(public * *(..)) && args(contexte,..)")
    public void exigerLeModule(JoinPoint point, ContexteAutorisation contexte) {
        garde.exigerActif(contexte, point.getSignature().getDeclaringType());
    }
}
