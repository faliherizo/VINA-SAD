package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import java.lang.reflect.Method;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.InvocationInterceptor;
import org.junit.jupiter.api.extension.ReflectiveInvocationContext;
import org.springframework.test.context.junit.jupiter.SpringExtension;

/**
 * Le fil d'un essai prépare et vérifie ses données avec les droits du propriétaire du schéma, comme une migration
 * (critère 13.9, ADR-0090).
 *
 * <p>Un essai insère ses jeux de données et relit ses effets par SQL, crée des bases et des rôles, éprouve les
 * déclencheurs par {@code truncate} : c'est le travail d'un administrateur de la base, non de l'application. Le
 * code de production qu'il appelle, lui, reste cloisonné : tout cas d'utilisation ou adaptateur appelé pour un
 * établissement s'y restreint ({@code AspectDuCloisonnement}), et les requêtes HTTP servies par d'autres fils portent
 * la portée de leur utilisateur.
 */
public class PrepareCommeLesMigrations implements InvocationInterceptor {

    @Override
    public void interceptBeforeEachMethod(Invocation<Void> invocation,
                                          ReflectiveInvocationContext<Method> appel, ExtensionContext contexte)
            throws Throwable {
        sousMigration(invocation, contexte);
    }

    @Override
    public void interceptTestMethod(Invocation<Void> invocation, ReflectiveInvocationContext<Method> appel,
                                    ExtensionContext contexte) throws Throwable {
        sousMigration(invocation, contexte);
    }

    @Override
    public void interceptTestTemplateMethod(Invocation<Void> invocation, ReflectiveInvocationContext<Method> appel,
                                            ExtensionContext contexte) throws Throwable {
        sousMigration(invocation, contexte);
    }

    @Override
    public void interceptAfterEachMethod(Invocation<Void> invocation, ReflectiveInvocationContext<Method> appel,
                                         ExtensionContext contexte) throws Throwable {
        sousMigration(invocation, contexte);
    }

    private static void sousMigration(Invocation<Void> invocation, ExtensionContext contexte) throws Throwable {
        CloisonnementDeLaBase cloisonnement = SpringExtension.getApplicationContext(contexte)
                .getBean(CloisonnementDeLaBase.class);
        Throwable[] echec = new Throwable[1];
        cloisonnement.contourner(MotifDeContournement.MIGRATION, () -> {
            try {
                invocation.proceed();
            } catch (Throwable leve) {
                echec[0] = leve;
            }
            return null;
        });
        if (echec[0] != null) {
            throw echec[0];
        }
    }
}
