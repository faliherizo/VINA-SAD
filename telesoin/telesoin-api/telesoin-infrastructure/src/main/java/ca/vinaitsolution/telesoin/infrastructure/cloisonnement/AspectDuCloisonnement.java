package ca.vinaitsolution.telesoin.infrastructure.cloisonnement;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.springframework.aop.support.AopUtils;
import org.springframework.aop.support.StaticMethodMatcherPointcutAdvisor;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.AnnotatedElementUtils;

/**
 * Pose la portée de la base autour des cas d'utilisation et des adaptateurs (critère 13.9, ADR-0090).
 *
 * <ul>
 *   <li>une méthode publique de la couche application ou d'un adaptateur dont le premier paramètre est un
 *       {@link ContexteAutorisation} ou un {@link IdentifiantEtablissement} s'exécute restreinte à cet
 *       établissement — sauf pour le contexte de la super-administration, qui traverse les établissements;</li>
 *   <li>une méthode annotée {@link HorsCloisonnement}, où qu'elle soit, s'exécute hors cloisonnement, pour son
 *       motif.</li>
 * </ul>
 *
 * <p>Sont exclus : les contrôleurs, servis sous la portée de leur utilisateur; le contexte {@code plateforme} de la
 * couche application, comme de la garde des modules, qui sert l'exploitation sous la portée de la requête; et les
 * classes finales, qu'aucun mandataire ne peut envelopper.
 *
 * <p>Précédence la plus haute : la portée enveloppe la transaction, dont la connexion est empruntée sous elle, et la
 * garde des modules, qui lit déjà des tables cloisonnées.
 */
public class AspectDuCloisonnement extends StaticMethodMatcherPointcutAdvisor implements MethodInterceptor {

    private static final String APPLICATION = "ca.vinaitsolution.telesoin.application.";
    private static final String PLATEFORME = "ca.vinaitsolution.telesoin.application.plateforme.";
    private static final String INFRASTRUCTURE = "ca.vinaitsolution.telesoin.infrastructure.";
    private static final String WEB = "ca.vinaitsolution.telesoin.infrastructure.web.";
    private static final String CLOISONNEMENT = "ca.vinaitsolution.telesoin.infrastructure.cloisonnement.";

    private final transient CloisonnementDeLaBase cloisonnement;

    public AspectDuCloisonnement(CloisonnementDeLaBase cloisonnement) {
        this.cloisonnement = cloisonnement;
        setAdvice(this);
        setOrder(Ordered.HIGHEST_PRECEDENCE);
        setClassFilter(classe -> !Modifier.isFinal(classe.getModifiers()));
    }

    @Override
    public boolean matches(Method methode, Class<?> classe) {
        if (!Modifier.isPublic(methode.getModifiers()) || Modifier.isStatic(methode.getModifiers())) {
            return false;
        }
        return motif(AopUtils.getMostSpecificMethod(methode, classe)) != null
                || restreignable(classe) && premierParametre(methode) != null;
    }

    @Override
    public Object invoke(MethodInvocation appel) throws Throwable {
        Method methode = AopUtils.getMostSpecificMethod(appel.getMethod(), AopUtils.getTargetClass(appel.getThis()));
        HorsCloisonnement motif = motif(methode);
        if (motif != null) {
            return sous(() -> cloisonnement.contourner(motif.value(), () -> poursuivre(appel)));
        }
        IdentifiantEtablissement etablissement = etablissementDe(appel.getArguments());
        if (etablissement == null) {
            return appel.proceed();
        }
        return sous(() -> cloisonnement.restreindreA(etablissement, () -> poursuivre(appel)));
    }

    private static HorsCloisonnement motif(Method methode) {
        return AnnotatedElementUtils.findMergedAnnotation(methode, HorsCloisonnement.class);
    }

    private static boolean restreignable(Class<?> classe) {
        String nom = classe.getName();
        boolean application = nom.startsWith(APPLICATION) && !nom.startsWith(PLATEFORME);
        boolean adaptateur = nom.startsWith(INFRASTRUCTURE) && !nom.startsWith(WEB) && !nom.startsWith(CLOISONNEMENT);
        return application || adaptateur;
    }

    private static Class<?> premierParametre(Method methode) {
        if (methode.getParameterCount() == 0) {
            return null;
        }
        Class<?> type = methode.getParameterTypes()[0];
        return type == ContexteAutorisation.class || type == IdentifiantEtablissement.class ? type : null;
    }

    /* La super-administration traverse les établissements : son contexte ne restreint rien. */
    private static IdentifiantEtablissement etablissementDe(Object[] arguments) {
        Object premier = arguments.length == 0 ? null : arguments[0];
        if (premier instanceof ContexteAutorisation contexte) {
            return contexte.roles().contains(Role.ROLE_TS_SUPER_ADMIN) ? null : contexte.etablissement();
        }
        return premier instanceof IdentifiantEtablissement etablissement ? etablissement : null;
    }

    private static Object sous(java.util.function.Supplier<Object> enveloppe) throws Throwable {
        try {
            return enveloppe.get();
        } catch (ExceptionVerifiee verifiee) {
            throw verifiee.getCause();
        }
    }

    /* Le traitement lève ce qu'il lève : l'exception traverse l'enveloppe sans être convertie. */
    private static Object poursuivre(MethodInvocation appel) {
        try {
            return appel.proceed();
        } catch (RuntimeException | Error echec) {
            throw echec;
        } catch (Throwable verifiee) {
            throw new ExceptionVerifiee(verifiee);
        }
    }

    /** Transporte une exception vérifiée à travers un {@code Supplier}, puis la rend telle quelle. */
    static final class ExceptionVerifiee extends RuntimeException {
        private static final long serialVersionUID = 1L;

        ExceptionVerifiee(Throwable cause) {
            super(cause);
        }
    }
}
