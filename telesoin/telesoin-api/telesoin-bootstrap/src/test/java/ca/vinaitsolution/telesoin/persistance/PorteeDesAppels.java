package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Enveloppe d'un dépôt pour les suites de contrat (ADR-0229) : chaque appel s'exécute restreint à l'établissement
 * qu'il vise, comme sous le cas d'utilisation qui l'appelle en service ({@code AspectDuCloisonnement}).
 *
 * <p>L'établissement visé est lu dans les arguments : un {@link ContexteAutorisation}, un
 * {@link IdentifiantEtablissement}, ou un objet du domaine qui le porte — directement ({@code etablissement()}) ou
 * par une de ses parties ({@code fiche().etablissement()}). Un appel qui ne vise aucun établissement est refusé :
 * l'essai doit dire sous quelle portée il travaille, plutôt que d'hériter de celle du fil de migration.
 */
final class PorteeDesAppels {

    private PorteeDesAppels() {
    }

    static <P> P envelopper(Class<P> port, P depot, CloisonnementDeLaBase cloisonnement) {
        Object mandataire = Proxy.newProxyInstance(port.getClassLoader(), new Class<?>[] {port},
                (moi, methode, arguments) -> cloisonnement.restreindreA(vise(methode, arguments),
                        () -> appeler(depot, methode, arguments)));
        return port.cast(mandataire);
    }

    /** Les messages d'une exception et de ses causes, mis bout à bout. */
    static String causes(Throwable echec) {
        return Stream.iterate(echec, cause -> cause != null, Throwable::getCause).map(String::valueOf)
                .collect(Collectors.joining(" | "));
    }

    private static IdentifiantEtablissement vise(Method methode, Object[] arguments) {
        return Arrays.stream(arguments == null ? new Object[0] : arguments)
                .map(argument -> etablissementDe(argument, 2)).flatMap(Optional::stream).findFirst()
                .orElseThrow(() -> new IllegalStateException("Aucun établissement visé par " + methode.getName()));
    }

    private static Optional<IdentifiantEtablissement> etablissementDe(Object argument, int profondeur) {
        if (argument instanceof IdentifiantEtablissement etablissement) {
            return Optional.of(etablissement);
        }
        if (argument instanceof ContexteAutorisation contexte) {
            return Optional.of(contexte.etablissement());
        }
        if (argument == null || profondeur == 0 || !argument.getClass().getPackageName().contains(".domain.")) {
            return Optional.empty();
        }
        return Arrays.stream(argument.getClass().getMethods())
                .filter(acces -> acces.getParameterCount() == 0 && !Modifier.isStatic(acces.getModifiers())
                        && acces.getDeclaringClass() != Object.class)
                .map(acces -> etablissementDe(lire(argument, acces), profondeur - 1)).flatMap(Optional::stream)
                .findFirst();
    }

    private static Object lire(Object argument, Method acces) {
        try {
            return acces.invoke(argument);
        } catch (IllegalAccessException | InvocationTargetException illisible) {
            return null;
        }
    }

    private static Object appeler(Object depot, Method methode, Object[] arguments) {
        try {
            return methode.invoke(depot, arguments);
        } catch (InvocationTargetException echec) {
            throw echec.getCause() instanceof RuntimeException leve ? leve : new IllegalStateException(echec);
        } catch (IllegalAccessException inaccessible) {
            throw new IllegalStateException(inaccessible);
        }
    }
}
